package org.tabletest.junit.features;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.TestWatcher;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.platform.engine.UniqueId;
import org.junit.platform.testkit.engine.EngineTestKit;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod;

@DisplayName("Stated rows")
@Description("""
        TableTest states the data row that each test case comes from, so that another JUnit
        extension can read it. The row is an `Integer` in the store of the test method, in the
        namespace `org.tabletest`, with the key `row:` and the number of the test case. The key
        `row-cases:` and the same number has the number of test cases that this row gives.
        """)
public class JavaStatedRowTest {

    @DisplayName("States the row of each test case")
    @Description("""
            Each table has three data rows with one column. The first row holds 12 and the third
            row holds 18. A `Set` parameter gets each value as a set of its own.
            """)
    @TableTest("""
        Scenario                           | Above The Second Row       | Second Row  | Parameter    | Row Of Each Case?        | Cases Of Each Row?
        One value                          |                            | 15          | int          | [1: 1, 2: 2, 3: 3]       | [1: 1, 2: 1, 3: 1]
        Set of two values                  |                            | "{15, 17}"  | int          | [1: 1, 2: 2, 3: 2, 4: 3] | [1: 1, 2: 2, 3: 1]
        Two values that are one number     |                            | "{0xF, 15}" | int          | [1: 1, 2: 2, 3: 3]       | [1: 1, 2: 1, 3: 1]
        Set that the parameter takes whole |                            | "{15, 17}"  | Set<Integer> | [1: 1, 2: 2, 3: 3]       | [1: 1, 2: 1, 3: 1]
        Lines that are no data rows        | a comment and a blank line | 15          | int          | [1: 1, 2: 2, 3: 3]       | [1: 1, 2: 1, 3: 1]
        """)
    void statesTheRowOfEachTestCase(
        String aboveTheSecondRow,
        String secondRow,
        String parameter,
        Map<String, Integer> rowOfEachCase,
        Map<String, Integer> casesOfEachRow
    ) {
        String table = ThreeRows.TABLES.get(Arrays.asList(aboveTheSecondRow, secondRow, parameter));

        assertEquals(rowOfEachCase, statedRowsOf(ThreeRows.class, table));
        assertEquals(casesOfEachRow, RowReader.CASES_OF_ROWS.get(table));
    }

    @DisplayName("Leaves a table below another source without rows")
    @Description("""
            Each table has two data rows, and `@MethodSource` gives two test cases. JUnit takes the
            cases from the annotations in their order, so the cases of a source above the table
            move the numbers of the cases of the table.
            """)
    @TableTest("""
        Scenario                 | Annotations               | Row Of Each Case?
        Table is the only source | [TableTest]               | [1: 1, 2: 2]
        Other source comes after | [TableTest, MethodSource] | [1: 1, 2: 2]
        Other source comes first | [MethodSource, TableTest] | [:]
        """)
    void leavesATableBelowAnotherSourceWithoutRows(List<String> annotations, Map<String, Integer> rowOfEachCase) {
        assertEquals(rowOfEachCase, statedRowsOf(SeveralSources.class, String.join("Then", annotations)));
    }

    @DisplayName("Leaves the deprecated annotation without rows")
    @Description("""
            Each table has two data rows. `Deprecated` is the `@TableTest` annotation of the
            package `io.github.nchaugen.tabletest.junit`. Both annotations can stand on one method,
            and JUnit then runs both tables.
            """)
    @TableTest("""
        Scenario                     | Annotations             | Row Of Each Case?
        Deprecated table alone       | [Deprecated]            | [:]
        Deprecated table comes after | [TableTest, Deprecated] | [1: 1, 2: 2]
        Deprecated table comes first | [Deprecated, TableTest] | [3: 1, 4: 2]
        """)
    void leavesTheDeprecatedAnnotationWithoutRows(List<String> annotations, Map<String, Integer> rowOfEachCase) {
        assertEquals(rowOfEachCase, statedRowsOf(SeveralSources.class, String.join("Then", annotations)));
    }

    private static Map<String, Integer> statedRowsOf(Class<?> testClass, String methodName) {
        Method method = Arrays.stream(testClass.getDeclaredMethods())
            .filter(candidate -> candidate.getName().equals(methodName))
            .findFirst()
            .orElseThrow(() -> new AssertionError("No table is named " + methodName));
        RowReader.ROWS.remove(methodName);
        RowReader.CASES_OF_ROWS.remove(methodName);

        EngineTestKit.engine("junit-jupiter")
            .selectors(selectMethod(testClass, method))
            .execute()
            .testEvents()
            .assertStatistics(stats -> stats.failed(0).aborted(0));

        return RowReader.ROWS.getOrDefault(methodName, Map.of());
    }

    /** Reads the row of each test case as an extension outside TableTest does: after the case, by plain names. */
    static class RowReader implements TestWatcher {

        static final Map<String, Map<String, Integer>> ROWS = new ConcurrentHashMap<>();
        static final Map<String, Map<String, Integer>> CASES_OF_ROWS = new ConcurrentHashMap<>();

        @Override
        public void testSuccessful(ExtensionContext context) {
            ExtensionContext method = context.getParent().orElseThrow();
            String table = method.getRequiredTestMethod().getName();
            String number = UniqueId.parse(context.getUniqueId()).getLastSegment().getValue().substring(1);
            ExtensionContext.Store store = method.getStore(Namespace.create("org.tabletest"));
            Integer row = store.get("row:" + number, Integer.class);
            Integer casesOfRow = store.get("row-cases:" + number, Integer.class);
            if (row != null) {
                ROWS.computeIfAbsent(table, name -> new ConcurrentHashMap<>()).put(number, row);
            }
            if (casesOfRow != null) {
                CASES_OF_ROWS.computeIfAbsent(table, name -> new ConcurrentHashMap<>())
                    .merge(String.valueOf(row), casesOfRow, RowReader::sameForEachCaseOfARow);
            }
        }

        private static Integer sameForEachCaseOfARow(Integer stated, Integer statedAgain) {
            if (!stated.equals(statedAgain)) {
                throw new AssertionError("Two cases of one row state " + stated + " and " + statedAgain + " cases");
            }
            return stated;
        }
    }

    /** Run by the engine test kit only. */
    @ExtendWith(RowReader.class)
    static class ThreeRows {

        /** The table that has the lines above its second row, the second row and the parameter of a scenario. */
        static final Map<List<String>, String> TABLES = Map.of(
            Arrays.asList(null, "15", "int"), "oneValue",
            Arrays.asList(null, "{15, 17}", "int"), "setOfTwoValues",
            Arrays.asList(null, "{0xF, 15}", "int"), "twoValuesThatAreOneNumber",
            Arrays.asList(null, "{15, 17}", "Set<Integer>"), "setThatTheParameterTakesWhole",
            Arrays.asList("a comment and a blank line", "15", "int"), "linesThatAreNoDataRows"
        );

        @TableTest("""
            Value
            12
            15
            18
            """)
        void oneValue(int value) {
            assertTrue(value > 0);
        }

        @TableTest("""
            Value
            12
            {15, 17}
            18
            """)
        void setOfTwoValues(int value) {
            assertTrue(value > 0);
        }

        @TableTest("""
            Value
            12
            {0xF, 15}
            18
            """)
        void twoValuesThatAreOneNumber(int value) {
            assertTrue(value > 0);
        }

        @TableTest("""
            Values
            {12}
            {15, 17}
            {18}
            """)
        void setThatTheParameterTakesWhole(Set<Integer> values) {
            assertFalse(values.isEmpty());
        }

        @TableTest("""
            Value
            12
            // a comment

            15
            18
            """)
        void linesThatAreNoDataRows(int value) {
            assertTrue(value > 0);
        }
    }

    /** Run by the engine test kit only: the name of a method lists its annotations in order. */
    @ExtendWith(RowReader.class)
    @SuppressWarnings("deprecation")
    static class SeveralSources {

        static Stream<Integer> cases() {
            return Stream.of(31, 44);
        }

        @TableTest("""
            Value
            12
            18
            """)
        void TableTest(int value) {
            assertTrue(value > 0);
        }

        @TableTest("""
            Value
            12
            18
            """)
        @MethodSource("cases")
        void TableTestThenMethodSource(int value) {
            assertTrue(value > 0);
        }

        @MethodSource("cases")
        @TableTest("""
            Value
            12
            18
            """)
        void MethodSourceThenTableTest(int value) {
            assertTrue(value > 0);
        }

        @io.github.nchaugen.tabletest.junit.TableTest("""
            Value
            12
            18
            """)
        void Deprecated(int value) {
            assertTrue(value > 0);
        }

        @TableTest("""
            Value
            12
            18
            """)
        @io.github.nchaugen.tabletest.junit.TableTest("""
            Value
            31
            44
            """)
        void TableTestThenDeprecated(int value) {
            assertTrue(value > 0);
        }

        @io.github.nchaugen.tabletest.junit.TableTest("""
            Value
            31
            44
            """)
        @TableTest("""
            Value
            12
            18
            """)
        void DeprecatedThenTableTest(int value) {
            assertTrue(value > 0);
        }
    }
}
