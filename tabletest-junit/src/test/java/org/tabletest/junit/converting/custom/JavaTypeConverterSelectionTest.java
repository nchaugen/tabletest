package org.tabletest.junit.converting.custom;

import org.tabletest.junit.TableTest;
import org.tabletest.junit.TypeConverter;
import org.tabletest.junit.javadomain.Age;

import java.time.Year;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests that converter selection prefers the {@link TypeConverter}-annotated method
 * when non-annotated candidates with the same return type are also present.
 */
public class JavaTypeConverterSelectionTest {

    @TableTest("""
        Age | Expected age?
        16  | 16
        """)
    void annotated_converter_wins_over_non_annotated_candidates(Age age, int expectedAge) {
        assertEquals(new Age(expectedAge), age);
    }

    @TableTest("""
        Scenario              | Year    | Is null?
        Converter gives null  | unknown | true
        Converter gives value | 2024    | false
        """)
    void null_from_a_converter_is_the_value(Year year, boolean isNull) {
        assertEquals(isNull, year == null);
    }

    @TypeConverter
    @SuppressWarnings("unused")
    public static Year parseYear(String year) {
        return year.equals("unknown") ? null : Year.parse(year);
    }

    @TypeConverter
    @SuppressWarnings("unused")
    public static Age parseAge(int age) {
        return new Age(age);
    }

    @SuppressWarnings("unused")
    public static Age defaultAge(String ignored) {
        throw new IllegalStateException("non-annotated candidate should not be selected");
    }
}
