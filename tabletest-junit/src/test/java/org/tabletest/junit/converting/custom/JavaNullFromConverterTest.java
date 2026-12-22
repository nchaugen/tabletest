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

@DisplayName("Null from a type converter")
public class JavaNullFromConverterTest {

    @DisplayName("Fails a null from a converter where the type is primitive")
    @Description("""
            The type converter of the test class reads `none` as null. A primitive cannot hold null,
            as a parameter or as an element of an array.
            """)
    @TableTest("""
        Scenario            | Cell      | Parameter type | Error message?
        Primitive parameter | none      | int            | Type converter Numbers.toNumber() returned null for "none", but null cannot be assigned to primitive type int
        Element of an array | [1, none] | "int[]"        | Type converter Numbers.toNumber() returned null for "none", but null cannot be assigned to primitive type int
        """)
    void failsANullForAPrimitive(String cell, String parameterType, String message) {
        TableTestException error = assertThrows(
            TableTestException.class,
            () -> provideArgumentsForInput(methodTaking(parameterType), "Value\n" + cell).count()
        );

        assertEquals(message, error.getMessage().replace(Numbers.class.getTypeName(), "Numbers"));
    }

    private static Method methodTaking(String parameterType) {
        return Arrays.stream(Numbers.class.getDeclaredMethods())
            .filter(method -> method.getName().equals("test"))
            .filter(method -> method.getParameterTypes()[0].getTypeName().equals(parameterType))
            .findFirst()
            .orElseThrow();
    }

    @SuppressWarnings("unused")
    public static class Numbers {
        void test(int value) {
        }

        void test(int[] value) {
        }

        @TypeConverter
        public static Integer toNumber(String value) {
            return value.equals("none") ? null : Integer.valueOf(value);
        }
    }
}
