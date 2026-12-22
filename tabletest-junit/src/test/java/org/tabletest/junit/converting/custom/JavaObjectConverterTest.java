package org.tabletest.junit.converting.custom;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.provider.Arguments;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.junit.TableTestException;
import org.tabletest.junit.TypeConverter;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.tabletest.junit.TableTestArgumentsProvider.provideArgumentsForInput;

@DisplayName("Values of type Object")
@Description("""
        A value that a test declares as `Object` is text, unless a type converter returns `Object`.
        The converter of these tests reads `<null>` as null, `<today>` as a date, and a whole number
        as an Integer. It leaves other text as it is.
        """)
public class JavaObjectConverterTest {

    @TypeConverter
    public static Object toObject(String value) {
        return switch (value) {
            case "<null>" -> null;
            case "<today>" -> LocalDate.of(2025, 6, 7);
            default -> value.matches("\\d+") ? Integer.valueOf(value) : value;
        };
    }

    @DisplayName("Converts each value of a collection to Object")
    @Description("The last column shows the values that the test receives, each with its Java type.")
    @TableTest("""
        Scenario            | Input                          | Received?
        Blank cell          |                                | "null"
        Empty map           | [:]                            | "{}"
        Text in a map       | [name: Ada]                    | "{name=String Ada}"
        Several types       | [born: <today>, visits: 3]     | "{born=LocalDate 2025-06-07, visits=Integer 3}"
        Null in a map       | [name: <null>]                 | "{name=null}"
        Null in a list      | [visits: [1, <null>]]          | "{visits=[Integer 1, null]}"
        Null in a set       | [visits: {1, <null>}]          | "{visits=[Integer 1, null]}"
        Map in a map        | [owner: [name: <null>]]        | "{owner={name=null}}"
        """)
    void convertsEachValueOfACollection(Map<String, Object> input, String received) {
        assertEquals(received, describe(input));
    }

    @TableTest("""
        Object  | List         | List Of Unknown | Array
        <today> | [1, <today>] | [1, <today>]    | [1, <null>]
        """)
    void convertsEveryPlaceThatHoldsAnObject(Object object, List<Object> list, List<?> listOfUnknown, Object[] array) {
        assertEquals(LocalDate.of(2025, 6, 7), object);
        assertEquals(List.of(1, LocalDate.of(2025, 6, 7)), list);
        assertEquals(List.of(1, LocalDate.of(2025, 6, 7)), listOfUnknown);
        assertArrayEquals(new Object[]{1, null}, array);
    }

    @TableTest("""
        Text | Number | Date       | Dates
        12   | 12     | 2024-02-29 | [first: 2024-02-29]
        """)
    void leavesOtherTypesToTheirOwnConversion(String text, long number, LocalDate date, Map<String, LocalDate> dates) {
        assertEquals("12", text);
        assertEquals(12L, number);
        assertEquals(LocalDate.of(2024, 2, 29), date);
        assertEquals(Map.of("first", LocalDate.of(2024, 2, 29)), dates);
    }

    @Test
    void ignoresAConverterThatReturnsAnotherType() {
        assertArrayEquals(new Object[]{"2024-02-29"}, convert(OnlyADateConverter.class, "2024-02-29"));
    }

    @Test
    void ignoresAMethodWithoutTheAnnotation() {
        assertArrayEquals(new Object[]{"text"}, convert(NoAnnotation.class, "text"));
    }

    @Test
    void refusesTwoConvertersInOneClass() {
        TableTestException error = assertThrows(TableTestException.class, () -> convert(TwoConverters.class, "text"));

        assertEquals(
            "Multiple type converters found for type java.lang.Object in class " + TwoConverters.class.getTypeName(),
            error.getMessage()
        );
    }

    @Test
    void refusesAConverterThatTakesAnObject() {
        TableTestException error = assertThrows(TableTestException.class, () -> convert(TakesAnObject.class, "text"));

        assertTrue(error.getMessage().startsWith("Type converter cycle detected"), error.getMessage());
    }

    private static Object[] convert(Class<?> testClass, String cell) {
        Method method = Arrays.stream(testClass.getDeclaredMethods())
            .filter(it -> it.getName().equals("test"))
            .findFirst()
            .orElseThrow();
        return provideArgumentsForInput(method, "Value\n" + cell).map(Arguments::get).findFirst().orElseThrow();
    }

    private static String describe(Object value) {
        if (value instanceof Map<?, ?> map) {
            return map.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + describe(entry.getValue()))
                .collect(Collectors.joining(", ", "{", "}"));
        }
        if (value instanceof Collection<?> values) {
            return values.stream().map(JavaObjectConverterTest::describe).collect(Collectors.joining(", ", "[", "]"));
        }
        return value == null ? "null" : value.getClass().getSimpleName() + " " + value;
    }

    @SuppressWarnings("unused")
    public static class OnlyADateConverter {
        void test(Object value) {
        }

        @TypeConverter
        public static LocalDate toDate(String value) {
            return LocalDate.parse(value);
        }
    }

    @SuppressWarnings("unused")
    public static class NoAnnotation {
        void test(Object value) {
        }

        public static Object helper(String value) {
            throw new IllegalStateException("should not be called");
        }
    }

    @SuppressWarnings("unused")
    public static class TwoConverters {
        void test(Object value) {
        }

        @TypeConverter
        public static Object first(String value) {
            return value;
        }

        @TypeConverter
        public static Object second(String value) {
            return value;
        }
    }

    @SuppressWarnings("unused")
    public static class TakesAnObject {
        void test(Object value) {
        }

        @TypeConverter
        public static Object toObject(Object value) {
            return value;
        }
    }
}
