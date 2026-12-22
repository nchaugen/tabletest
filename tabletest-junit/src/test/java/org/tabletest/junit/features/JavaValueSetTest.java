package org.tabletest.junit.features;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.TestInfo;
import org.tabletest.junit.Description;
import org.tabletest.junit.Scenario;
import org.tabletest.junit.TableTest;
import org.tabletest.junit.TypeConverter;

import java.time.Year;
import java.time.YearMonth;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Value sets")
@Description("""
        A cell in {curly braces} lists several example values that share one
        expectation. A scalar parameter expands the row into one invocation per
        value. A Set parameter receives the whole set as one argument.

        A value in a set is a converted value, not the text in the cell. The last two
        rules say what follows from that. Read them before you write a value set for
        several spellings of one value.
        """)
public class JavaValueSetTest {

    @DisplayName("Runs a row once per value, unless the parameter is a Set")
    @Description("""
            The "Adding any of" column binds to a scalar parameter, so the row expands into one
            invocation per value. The "To set" column binds to a Set parameter, which receives
            the whole set as one argument.
            """)
    @TableTest("""
        Scenario               | Adding any of | To set    | Makes size?
        Values already present | {1, 2, 3}     | {1, 2, 3} | 3
        New values             | {4, 5, 6}     | {1, 2, 3} | 4
        """)
    void value_sets(Integer value, Set<Integer> set, int expectedSize) {
        Set<Integer> result = new HashSet<>(set);
        result.add(value);
        assertEquals(expectedSize, result.size());
    }

    @DisplayName("Value sets in several columns expand to every combination")
    @Description("""
            Each row runs once per combination of values. Three x values and two y values give
            six invocations per row.
            """)
    @TableTest("""
        Scenario       | x         | y       | Is sum even?
        Even plus even | {2, 4, 6} | {8, 10} | true
        Odd plus even  | {1, 3, 5} | {6, 8}  | false
        """)
    void value_set_combinations(int x, int y, boolean expectedEvenSum) {
        assertEquals(expectedEvenSum, (x + y) % 2 == 0);
    }

    @DisplayName("Runs the combinations with the last column changing fastest")
    @Description("""
            The number in brackets is the position of the case in the run. Each name after it states
            the values that the case took from the value sets of its row.
            """)
    @TableTest("""
        Scenario         | x      | y      | Position?
        Two value sets   | {1, 2} | {a, b} | [1a: 1, 1b: 2, 2a: 3, 2b: 4]
        One value set    | 3      | {c, d} | [3c: 5, 3d: 6]
        No value set     | 4      | e      | [4e: 7]
        """)
    void value_set_combination_order(
        @Scenario String ignoredScenario,
        int x,
        String y,
        Map<String, Integer> position,
        TestInfo info
    ) {
        assertTrue(info.getDisplayName().startsWith("[" + position.get(x + y) + "] "), info.getDisplayName());
    }

    @DisplayName("Names a case by the values it took from value sets")
    @Description("""
            The scenario name comes first. A column with a single value is not part of the name of
            the case.
            """)
    @TableTest("""
        Scenario          | Year         | Month  | Days | Name?
        No value set      | 2024         | 2      | 29   | [2024-2: No value set]
        One value set     | {2023, 2025} | 2      | 28   | ['2023-2': One value set (Year = 2023), '2025-2': One value set (Year = 2025)]
        Two value sets    | {2023, 2024} | {4, 6} | 30   | ['2023-4': 'Two value sets (Year = 2023, Month = 4)', '2023-6': 'Two value sets (Year = 2023, Month = 6)', '2024-4': 'Two value sets (Year = 2024, Month = 4)', '2024-6': 'Two value sets (Year = 2024, Month = 6)']
        """)
    void value_set_values_name_the_case(
        @Scenario String ignoredScenario,
        int year,
        int month,
        int days,
        Map<String, String> name,
        TestInfo info
    ) {
        assertEquals(days, YearMonth.of(year, month).lengthOfMonth());
        assertEquals(name.get(year + "-" + month), info.getDisplayName().replaceFirst("^\\[\\d+] ", ""));
    }

    @DisplayName("Names the case of a null in a value set")
    @Description("A type converter reads the word `unknown` as null. The other member is a year.")
    @TableTest("""
        Scenario  | Vintage         | Name?
        Two wines | {2020, unknown} | ['2020': Two wines (Vintage = 2020), 'null': Two wines (Vintage = null)]
        """)
    void null_in_a_value_set_names_the_case(
        @Scenario String ignoredScenario,
        Year vintage,
        Map<String, String> name,
        TestInfo info
    ) {
        assertEquals(name.get(String.valueOf(vintage)), info.getDisplayName().replaceFirst("^\\[\\d+] ", ""));
    }

    @TypeConverter
    public static Year yearOrUnknown(String year) {
        return year.equals("unknown") ? null : Year.parse(year);
    }

    @DisplayName("Runs a row once per scenario name in a set of names")
    @Description("The scenario column has a parameter here, so a set in it is a value set as in any column.")
    @TableTest("""
        Scenario         | Ticket Price | Name?
        {Child, Student} | 50           | [Child: Child (Scenario = Child), Student: Student (Scenario = Student)]
        Adult            | 100          | [Adult: Adult]
        """)
    void value_set_of_scenario_names(
        @Scenario String scenario,
        int ignoredTicketPrice,
        Map<String, String> name,
        TestInfo info
    ) {
        assertEquals(name.get(scenario), info.getDisplayName().replaceFirst("^\\[\\d+] ", ""));
    }

    @DisplayName("Passes the whole set to any parameter that can hold one")
    @Description("""
            A row expands only when the set cannot be the value of the parameter. A Set
            parameter receives the whole set. An Object and a Collection parameter receive the
            whole set too, because a Set is assignable to both. A method with such a parameter
            runs once, and that one invocation holds every member.

            The three input columns hold the same cell. The counts show that each parameter
            receives the set, and not one member of it.
            """)
    @TableTest("""
        Scenario      | Bound to Object | Bound to Collection | Bound to Set | Members via Object? | Members via Collection? | Members via Set?
        Three members | {1, 2, 3}       | {1, 2, 3}           | {1, 2, 3}    | 3                   | 3                       | 3
        Two members   | {4, 5}          | {4, 5}              | {4, 5}       | 2                   | 2                       | 2
        """)
    void whole_set_reaches_a_parameter_that_can_hold_one(
        Object asObject,
        Collection<Integer> asCollection,
        Set<Integer> asSet,
        int expectedViaObject,
        int expectedViaCollection,
        int expectedViaSet
    ) {
        assertEquals(expectedViaObject, ((Set<?>) asObject).size());
        assertEquals(expectedViaCollection, asCollection.size());
        assertEquals(expectedViaSet, asSet.size());
    }

    @DisplayName("Counts a value once however it is spelled")
    @Description("""
            A set holds converted values. Two cells that convert to the same object are one
            member, and the row expands once. The hexadecimal, decimal and octal spellings of
            fifteen are one value.

            Do not write a value set to show that TableTest accepts several spellings. The set keeps
            one spelling and drops the others, and a dropped spelling never runs. Give each
            spelling a row.

            A value set states that the outcome is the same for several values. That is a
            different claim.
            """)
    @TableTest("""
        Scenario                         | Spellings      | Members after conversion?
        Three spellings of one number    | {0xF, 15, 017} | 1
        Three numbers that stay distinct | {1, 2, 3}      | 3
        """)
    void value_set_holds_converted_values(Set<Integer> spellings, int expectedMembers) {
        assertEquals(expectedMembers, spellings.size());
    }

    @DisplayName("Groups values sharing an expectation, repeating fixed columns")
    @Description("""
            A value set is a claim that the outcome is the same whichever value is chosen. Every value
            in the set must therefore lead to the same result. A column that is not a set, here the
            pass mark, keeps its single value across the whole expansion.
            """)
    @TableTest("""
        Scenario          | Score (any of) | Pass mark | Passes?
        Scores above mark | {50, 75, 100}  | 50        | true
        Scores below mark | {10, 30, 49}   | 50        | false
        """)
    void value_set_shares_one_expectation(int score, int passMark, boolean passes) {
        assertEquals(passes, score >= passMark);
    }

}
