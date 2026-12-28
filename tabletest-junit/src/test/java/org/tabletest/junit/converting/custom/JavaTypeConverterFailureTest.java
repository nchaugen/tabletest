package org.tabletest.junit.converting.custom;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.junit.TableTestException;
import org.tabletest.junit.TypeConverter;

import java.lang.reflect.Method;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.tabletest.junit.TableTestArgumentsProvider.provideArgumentsForInput;

@DisplayName("Failures of a type converter")
public class JavaTypeConverterFailureTest {

    @DisplayName("Names the type converter that throws")
    @Description("""
            One type converter makes an Amount from the text of the cell. It reads `none` as null, and
            throws for a word. A second one makes Money from that Amount, and throws for a null and for
            a negative amount.
            """)
    @TableTest("""
        Scenario                         | Cell | Error message?
        The first converter throws       | many | Failed to convert java.lang.String "many" to type Amount with type converter Converters.toAmount()
        The second converter throws      | -5   | Failed to convert Amount "Amount -5" to type Money with type converter Converters.toMoney()
        The second converter gets a null | none | Failed to convert null to type Money with type converter Converters.toMoney()
        """)
    void namesTheTypeConverterThatThrows(String cell, String message) {
        assertEquals(message, failureOf(Converters.class, cell));
    }

    @DisplayName("Says why it ignores a type converter")
    @Description("""
            Each test class has one method with `@TypeConverter` that returns Money, and each method
            breaks the rules for a type converter in another way. The cell is `12`. The message ends with
            the classes searched, which the table leaves out.
            """)
    @TableTest("""
        Scenario                     | Test class        | Reason in the message?
        A method that is not public  | NotPublic         | the method is not public
        A method that is not static  | NotStatic         | the method is not static
        A method with two parameters | TwoParameters     | the method does not have exactly one parameter
        A class that is not public   | ClassNotPublic    | the class is not public
        Two reasons                  | Neither           | the method is not public, the method is not static
        A method of a superclass     | InheritsNotPublic | the method is not public
        """)
    void saysWhyItIgnoresATypeConverter(String testClass, String reason) {
        String declaringClass = testClass.equals("InheritsNotPublic") ? "NotPublic" : testClass;

        assertEquals(
            "Built-in conversion of value \"12\" to type Money failed. " +
                "The @TypeConverter method " + declaringClass + ".toMoney() is ignored: " + reason + ". " +
                "Locations searched for type converters: " + testClass,
            failureOf(fixtureNamed(testClass), "12")
        );
    }

    private static String failureOf(Class<?> testClass, String cell) {
        TableTestException failure = assertThrows(
            TableTestException.class,
            () -> provideArgumentsForInput(methodTakingMoney(testClass), "Value\n" + cell).count()
        );
        return failure.getMessage()
            .replace(", " + JavaTypeConverterFailureTest.class.getTypeName(), "")
            .replace(JavaTypeConverterFailureTest.class.getTypeName() + "$", "");
    }

    private static Class<?> fixtureNamed(String name) {
        return Arrays.stream(JavaTypeConverterFailureTest.class.getDeclaredClasses())
            .filter(it -> it.getSimpleName().equals(name))
            .findFirst()
            .orElseThrow();
    }

    private static Method methodTakingMoney(Class<?> testClass) {
        return Arrays.stream(testClass.getDeclaredMethods())
            .filter(method -> method.getName().equals("test"))
            .findFirst()
            .orElseThrow();
    }

    public static class Amount {
        private final int value;

        private Amount(int value) {
            this.value = value;
        }

        @Override
        public String toString() {
            return "Amount " + value;
        }
    }

    public static class Money {
        private Money() {
        }
    }

    @SuppressWarnings("unused")
    public static class Converters {
        void test(Money value) {
        }

        @TypeConverter
        public static Amount toAmount(String value) {
            return value.equals("none") ? null : new Amount(Integer.parseInt(value));
        }

        @TypeConverter
        public static Money toMoney(Amount amount) {
            if (amount.value < 0) throw new IllegalArgumentException("negative");
            return new Money();
        }
    }

    @SuppressWarnings("unused")
    public static class NotPublic {
        void test(Money value) {
        }

        @TypeConverter
        static Money toMoney(String value) {
            return new Money();
        }
    }

    @SuppressWarnings("unused")
    public static class InheritsNotPublic extends NotPublic {
        void test(Money value) {
        }
    }

    @SuppressWarnings("unused")
    public static class NotStatic {
        void test(Money value) {
        }

        @TypeConverter
        public Money toMoney(String value) {
            return new Money();
        }
    }

    @SuppressWarnings("unused")
    public static class TwoParameters {
        void test(Money value) {
        }

        @TypeConverter
        public static Money toMoney(String value, String currency) {
            return new Money();
        }
    }

    @SuppressWarnings("unused")
    static class ClassNotPublic {
        void test(Money value) {
        }

        @TypeConverter
        public static Money toMoney(String value) {
            return new Money();
        }
    }

    @SuppressWarnings("unused")
    public static class Neither {
        void test(Money value) {
        }

        @TypeConverter
        Money toMoney(String value) {
            return new Money();
        }
    }
}
