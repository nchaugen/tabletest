/*
 * Copyright 2025-present Nils Christian Haugen
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.tabletest.junit;

import io.github.nchaugen.tabletest.junit.FactorySources;
import org.jspecify.annotations.NonNull;
import org.junit.platform.commons.support.conversion.ConversionException;
import org.junit.platform.commons.support.conversion.ConversionSupport;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.tabletest.junit.TableTestException.*;

/**
 * Responsible for finding and invoking a type converter method to convert a parsed value to the target
 * parameter type, falling back to JUnit conversion if no type converter is found.
 */
public class TypeConversion {

    /**
     * Converts a parsed value to the target parameter type using a type converter if available,
     * otherwise falls back to JUnit conversion. A value for the type Object needs no conversion, so
     * without a type converter it stays as it is.
     * <p>
     * Type converters will be looked for in the following order:
     * <ol>
     *     <li>Test class</li>
     *     <li>Any enclosing classes (in inside-out order)</li>
     *     <li>Kotlin top-level, static functions</li>
     *     <li>Any classes listed in @TypeConverterSources annotation for test class (in listed order)</li>
     *     <li>Any classes listed in @TypeConverterSources for enclosing classes (in inside-out order)</li>
     * </ol>
     *
     * @param value                  The parsed value to convert
     * @param targetType             The target type of the conversion
     * @param testClass              The test class to search for type converters
     * @param convertingTargets      Target types whose converter input is currently being resolved,
     *                               used to detect converter cycles
     * @param convertedValueSupplier A function that supplies the parsed value converted to match
     *                               the type converter's parameter type, given the extended set of
     *                               in-progress target types
     * @return the converted value
     * @throws TableTestException if the conversion fails or a converter cycle is detected
     */
    public static Object convert(
        Object value,
        ParameterType targetType,
        Class<?> testClass,
        Set<Class<?>> convertingTargets,
        BiFunction<Parameter, Set<Class<?>>, Object> convertedValueSupplier
    ) {
        if (convertingTargets.contains(targetType.toClass())) {
            throw new TableTestException(typeConverterCycle(value, targetType));
        }
        Optional<Method> found = findTypeConverter(targetType, typeConverterSearchPath(testClass));
        if (found.isPresent()) {
            Method converter = found.get();
            warnIfMissingAnnotation(converter);
            Object converterInput = convertedValueSupplier.apply(
                converter.getParameters()[0],
                including(convertingTargets, targetType.toClass())
            );
            return invokeTypeConverter(converter, converterInput, targetType);
        }
        return targetType.isAnyType() ? value : fallbackToJUnitConversion(value, targetType, testClass);
    }

    /**
     * Returns a new unmodifiable set extending the given set with the given target type.
     */
    private static Set<Class<?>> including(Set<Class<?>> convertingTargets, Class<?> target) {
        Set<Class<?>> extended = new HashSet<>(convertingTargets);
        extended.add(target);
        return Collections.unmodifiableSet(extended);
    }

    /**
     * Searches the provided search path for a type converter for mapping a parsed value to the parameter type.
     * <p>
     * The type converter must be static and public and must take a single parameter.
     * The return type of the type converter must be the target type.
     *
     * @param targetType              The target type of the conversion
     * @param typeConverterSearchPath The ordered stream of classes to search for an applicable type converter
     * @return An Optional with the type converter if found, otherwise an empty Optional
     */
    private static Optional<Method> findTypeConverter(
        ParameterType targetType,
        Stream<Class<?>> typeConverterSearchPath
    ) {
        return typeConverterSearchPath
            .map(it -> findMatchingConverterInClass(it, targetType))
            .filter(Optional::isPresent)
            .flatMap(opt -> opt.map(Stream::of).orElse(Stream.empty()))
            .findFirst();
    }

    /**
     * Creates an ordered stream of classes to search for type converters.
     * <p>
     * The stream will contain the following classes in this order:
     * 1. Test class
     * 2. Any enclosing classes (in inside-out order)
     * 3. Kotlin top-level, static functions
     * 4. Any classes listed in @TypeConverterSources annotation for test class (in listed order)
     * 5. Any classes listed in @TypeConverterSources for enclosing classes (in inside-out order)
     *
     * @param testClass The current test class
     * @return A stream of classes to search for an applicable type converter
     */
    private static Stream<Class<?>> typeConverterSearchPath(Class<?> testClass) {
        return Stream.concat(
                Stream.concat(
                    testClasses(testClass),
                    kotlinTestFile(testClass)
                ),
                converterSources(testClass)
            )
            .filter(Objects::nonNull);
    }

    /**
     * Recursive method to create a stream of the test class and any enclosing classes
     * of a nested test class
     *
     * @param testClass the test class
     * @return stream of test class and enclosing classes
     */
    private static Stream<Class<?>> testClasses(Class<?> testClass) {
        if (testClass == null) return Stream.empty();
        return Stream.concat(
            Stream.of(testClass),
            testClasses(testClass.getEnclosingClass())
        );
    }

    /**
     * Helper method to load the Kotlin file class holding top-level, static functions
     *
     * @param testClass the current test class
     * @return Stream of the Kotlin file class, or empty Stream if not found
     */
    private static Stream<Class<?>> kotlinTestFile(Class<?> testClass) {
        try {
            return Stream.of(
                testClass.getClassLoader()
                    .loadClass(findOuterClass(testClass).getTypeName() + "Kt")
            );
        } catch (ClassNotFoundException e) {
            return Stream.empty();
        }
    }

    /**
     * Recursive method to find the outermost class of a nested class
     *
     * @param testClass possibly nested testClass
     * @return outermost class, or the given class if not nested
     */
    private static Class<?> findOuterClass(Class<?> testClass) {
        if (testClass == null) return null;
        return testClass.getEnclosingClass() == null
            ? testClass
            : findOuterClass(testClass.getEnclosingClass());
    }

    /**
     * Recursive method to create a stream of classes listed in TypeConverterSources annotation
     * for test class and any enclosing classes of a nested test class
     *
     * @param testClass the test class with possible TypeConverterSources annotation
     * @return stream of classes listed in found annotations
     */
    private static Stream<Class<?>> converterSources(Class<?> testClass) {
        if (testClass == null) return Stream.empty();

        return Stream.concat(
            declaredConverterSources(testClass),
            converterSources(testClass.getEnclosingClass())
        );
    }

    private static @NonNull Stream<Class<?>> declaredConverterSources(Class<?> testClass) {
        return Stream.concat(
            testClass.isAnnotationPresent(TypeConverterSources.class)
                ? Arrays.stream(testClass.getAnnotation(TypeConverterSources.class).value())
                : Stream.empty(),
            testClass.isAnnotationPresent(FactorySources.class)
                ? Arrays.stream(testClass.getAnnotation(FactorySources.class).value())
                : Stream.empty()
        );
    }

    /**
     * Finds the applicable type converter in a class, if any.
     * <p>
     * When several candidate methods return the target type, the one annotated with
     * {@link TypeConverter} is selected, so annotated converters are not blocked by
     * plain helper methods that happen to qualify as candidates.
     *
     * @throws TableTestException if the candidates cannot be narrowed down to one
     */
    private static Optional<Method> findMatchingConverterInClass(
        Class<?> converterClass,
        ParameterType targetType
    ) {
        List<Method> matchingMethods = Arrays.stream(converterClass.getMethods())
            .filter(TypeConversion::isTypeConverter)
            .filter(it -> returnsTargetType(it, targetType))
            .collect(Collectors.toList());

        if (matchingMethods.size() > 1) {
            return Optional.of(soleAnnotatedConverter(matchingMethods)
                .orElseThrow(() ->
                    new TableTestException(multipleTypeConvertersFound(converterClass, targetType))
                ));
        }

        return matchingMethods.stream().findFirst();
    }

    /**
     * Decides if a method converts to the target type. Every type is assignable to Object, so a
     * converter to Object must return exactly that type, and must be annotated.
     */
    private static boolean returnsTargetType(Method method, ParameterType targetType) {
        return targetType.isAnyType()
            ? method.getReturnType() == Object.class && method.isAnnotationPresent(TypeConverter.class)
            : targetType.isAssignableFrom(method.getReturnType());
    }

    /**
     * Returns the single {@link TypeConverter}-annotated method among the candidates,
     * or empty if none or several are annotated.
     */
    private static Optional<Method> soleAnnotatedConverter(List<Method> candidates) {
        List<Method> annotated = candidates.stream()
            .filter(it -> it.isAnnotationPresent(TypeConverter.class))
            .collect(Collectors.toList());
        return annotated.size() == 1 ? Optional.of(annotated.get(0)) : Optional.empty();
    }

    /**
     * Decides if a method can be used for type conversion.
     * <p>
     * A method qualifies as a type converter if it is public, static, and takes a single parameter.
     * Methods should be annotated with {@link TypeConverter} to indicate they are type converters.
     * Non-annotated methods are still accepted for backwards compatibility but generate a warning
     * when selected.
     *
     * @return true if public, static, and takes a single parameter; false otherwise
     */
    private static boolean isTypeConverter(Method method) {
        return reasonsToIgnore(method).isEmpty();
    }

    /**
     * Each requirement for a type converter that the method does not meet, in the words of an error message.
     */
    private static List<String> reasonsToIgnore(Method method) {
        List<String> reasons = new ArrayList<>();
        if (!Modifier.isPublic(method.getDeclaringClass().getModifiers())) reasons.add("the class is not public");
        if (!Modifier.isPublic(method.getModifiers())) reasons.add("the method is not public");
        if (!Modifier.isStatic(method.getModifiers())) reasons.add("the method is not static");
        if (method.getParameterCount() != 1) reasons.add("the method does not have exactly one parameter");
        return reasons;
    }

    /**
     * Finds the first method that is annotated as a type converter to the target type, but that
     * {@link #isTypeConverter} does not accept, and describes it for an error message.
     */
    private static Optional<String> ignoredTypeConverter(ParameterType targetType, Class<?> testClass) {
        return typeConverterSearchPath(testClass)
            .flatMap(TypeConversion::declaredMethodsOfClassAndSuperclasses)
            .filter(it -> it.isAnnotationPresent(TypeConverter.class))
            .filter(it -> returnsTargetType(it, targetType))
            .filter(it -> !isTypeConverter(it))
            .findFirst()
            .map(it -> TableTestException.ignoredTypeConverter(it, reasonsToIgnore(it)));
    }

    private static Stream<Method> declaredMethodsOfClassAndSuperclasses(Class<?> type) {
        if (type == null) return Stream.empty();
        return Stream.concat(
            Arrays.stream(type.getDeclaredMethods()),
            declaredMethodsOfClassAndSuperclasses(type.getSuperclass())
        );
    }

    private static final Set<Method> WARNED_CONVERTERS = ConcurrentHashMap.newKeySet();

    /**
     * Warns, once per method, when a selected type converter lacks the {@link TypeConverter}
     * annotation. Non-annotated converters are deprecated and will not be supported in a
     * future version.
     */
    private static void warnIfMissingAnnotation(Method converter) {
        if (!converter.isAnnotationPresent(TypeConverter.class) && WARNED_CONVERTERS.add(converter)) {
            System.err.printf(
                "[TableTest] Warning: Method %s.%s() is used as a type converter but is not annotated with @TypeConverter. " +
                    "Please add @TypeConverter annotation. Non-annotated converters will not be supported in a future version.%n",
                converter.getDeclaringClass().getName(),
                converter.getName()
            );
        }
    }

    /**
     * Invokes a type converter to convert a parsed value to the parameter type.
     *
     * @param converter  The type converter method to invoke
     * @param value      The value to convert
     * @param targetType The target type of the conversion
     * @return The converted value
     */
    private static Object invokeTypeConverter(
        Method converter,
        Object value,
        ParameterType targetType
    ) {
        try {
            Object converted = converter.invoke(null, value);
            if (converted == null && targetType.isPrimitive()) {
                throw new TableTestException(typeConverterReturnedNull(converter, value, targetType));
            }
            return converted;
        } catch (IllegalAccessException | InvocationTargetException cause) {
            throw new TableTestException(typeConverterFailed(converter, value, targetType), cause);
        }
    }

    private static Object fallbackToJUnitConversion(Object value, ParameterType targetType, Class<?> testClass) {
        try {
            return ConversionSupport.convert(
                value.toString(),
                targetType.toClass(),
                testClass.getClassLoader()
            );
        } catch (ConversionException cause) {
            throw new TableTestException(
                fallbackJUnitConversionFailed(
                    value,
                    targetType,
                    ignoredTypeConverter(targetType, testClass),
                    typeConverterSearchPath(testClass)
                ),
                cause
            );
        }
    }
}
