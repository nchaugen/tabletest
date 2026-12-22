package org.tabletest.junit.features;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.testkit.engine.EngineTestKit;
import org.junit.platform.testkit.engine.EventType;
import org.tabletest.junit.Description;
import org.tabletest.junit.KnownIssueException;
import org.tabletest.junit.TableTest;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod;

@DisplayName("Known issues")
@Description("""
        A `// @known-issue` comment says that the row below it is right, and that the code is
        wrong for now. JUnit has no result for a known issue, so most tools show one as skipped.
        """)
public class JavaKnownIssueTest {

    enum Behaviour { PASSES, FAILS, THROWS, IS_SKIPPED, FAILS_IN_TEARDOWN }

    enum Result { PASSED, FAILED, SKIPPED, KNOWN_ISSUE }

    @DisplayName("Fails the test when a marked row passes")
    @Description("""
            A failing row does not fail the run, and the reason of its marker becomes the message.
            """)
    @TableTest("""
        Scenario                   | Marker            | The Test          | Result?     | Message?
        Assertion fails            | Marked            | FAILS             | KNOWN_ISSUE | a five rounds down
        Exception from the code    | Marked            | THROWS            | KNOWN_ISSUE | a five rounds down
        Marker without a reason    | Marked, no reason | FAILS             | KNOWN_ISSUE | "expected: <20> but was: <10>"
        Fault is fixed             | Marked            | PASSES            | FAILED      | "This row passes, so remove its @known-issue marker: a five rounds down"
        Fault is fixed, no reason  | Marked, no reason | PASSES            | FAILED      | This row passes, so remove its @known-issue marker
        Assumption stops the test  | Marked            | IS_SKIPPED        | SKIPPED     | "Assumption failed: not on this machine"
        Teardown fails             | Marked            | FAILS_IN_TEARDOWN | FAILED      | teardown
        Failing row with no marker | Not marked        | FAILS             | FAILED      | "expected: <20> but was: <10>"
        Passing row with no marker | Not marked        | PASSES            | PASSED      |
        """)
    void decidesTheResult(String marker, Behaviour behaviour, Result result, String message) {
        assertOutcome(result, message, marker + " " + behaviour, MarkedRows.class);
    }

    @DisplayName("Decides each case of a marked value set")
    @Description("The marked row holds the values 15 and 17. The row after it has no marker.")
    @TableTest("""
        Scenario                    | Value | Result?     | Message?
        A value that still fails    | 15    | KNOWN_ISSUE | a five rounds down
        A value that passes         | 17    | FAILED      | "This case passes, but its row is marked @known-issue. Remove the marker, or move the passing values to a row of their own: a five rounds down"
        A value of the row after it | 18    | PASSED      |
        """)
    void decidesEachCaseOfAValueSet(int value, Result result, String message) {
        assertOutcome(result, message, "Rounded to 20 (Value = " + value + ")", MarkedValueSet.class);
    }

    @DisplayName("Refuses a marked table below another case source")
    @Description("""
            A marker finds its row by the number of the test case. The cases of an annotation above
            `@TableTest`, such as `@MethodSource`, come first and move those numbers.
            """)
    @TableTest("""
        Scenario                 | Annotations                  | Marked Row | Error?
        Table is the only source | [TableTest]                  | true       |
        Other source comes after | [TableTest, MethodSource]    | true       |
        Other source comes first | [MethodSource, TableTest]    | true       | "A table with a @known-issue marker must be the first source of test cases. Put @TableTest above the other sources, such as @MethodSource"
        No marker in the table   | [MethodSource, TableTest]    | false      |
        """)
    void refusesAMarkedTableBelowAnotherSource(List<String> annotations, boolean markedRow, String error) {
        String method = String.join("Then", annotations) + (markedRow ? "Marked" : "");
        Optional<String> containerError = EngineTestKit.engine("junit-jupiter")
            .selectors(selectMethod(SeveralSources.class, method, "int, int"))
            .execute()
            .containerEvents()
            .stream()
            .filter(event -> event.getType() == EventType.FINISHED)
            .map(event -> event.getRequiredPayload(TestExecutionResult.class))
            .flatMap(outcome -> outcome.getThrowable().map(Throwable::getMessage).stream())
            .findFirst();

        assertEquals(Optional.ofNullable(error), containerError);
    }

    /** The old and the new annotation can stand on one method, and JUnit then runs both tables. */
    @Test
    void findsTheMarkedRowsOfTwoTablesOnOneMethod() {
        EngineTestKit.engine("junit-jupiter")
            .selectors(selectClass(TwoTables.class))
            .execute()
            .testEvents()
            .assertStatistics(stats -> stats.started(10).succeeded(6).aborted(4).failed(0));
    }

    @Test
    void findsTheMarkedRowsWhenTheCasesRunInParallel() {
        EngineTestKit.engine("junit-jupiter")
            .selectors(selectClass(ParallelTables.class))
            .configurationParameter("junit.jupiter.execution.parallel.enabled", "true")
            .configurationParameter("junit.jupiter.execution.parallel.mode.default", "concurrent")
            .configurationParameter("junit.jupiter.execution.parallel.config.strategy", "fixed")
            .configurationParameter("junit.jupiter.execution.parallel.config.fixed.parallelism", "8")
            .execute()
            .testEvents()
            .assertStatistics(stats -> stats.started(400).succeeded(200).aborted(200).failed(0));
    }

    private static void assertOutcome(Result result, String message, String caseName, Class<?> testClass) {
        TestExecutionResult outcome = EngineTestKit.engine("junit-jupiter")
            .selectors(selectClass(testClass))
            .execute()
            .testEvents()
            .stream()
            .filter(event -> event.getType() == EventType.FINISHED)
            .filter(event -> event.getTestDescriptor().getDisplayName().endsWith(caseName))
            .findFirst()
            .orElseThrow(() -> new AssertionError("No test case is named " + caseName))
            .getRequiredPayload(TestExecutionResult.class);

        assertEquals(result, resultOf(outcome));
        assertEquals(message, outcome.getThrowable().map(Throwable::getMessage).orElse(null));
    }

    private static Result resultOf(TestExecutionResult outcome) {
        return switch (outcome.getStatus()) {
            case SUCCESSFUL -> Result.PASSED;
            case FAILED -> Result.FAILED;
            case ABORTED -> outcome.getThrowable().filter(KnownIssueException.class::isInstance).isPresent()
                ? Result.KNOWN_ISSUE
                : Result.SKIPPED;
        };
    }

    static int roundToTen(int value) {
        return (value + 4) / 10 * 10;
    }

    /** Run by the engine test kit only: some of its cases fail on purpose. */
    static class MarkedRows {

        private boolean failInTeardown;

        @TableTest("""
            Scenario                 | Behaviour
            Not marked PASSES        | PASSES
            // @known-issue: a five rounds down
            Marked PASSES            | PASSES
            // @known-issue: a five rounds down
            Marked FAILS             | FAILS
            // @known-issue: a five rounds down
            Marked THROWS            | THROWS
            // @known-issue: a five rounds down
            Marked IS_SKIPPED        | IS_SKIPPED
            // @known-issue: a five rounds down
            Marked FAILS_IN_TEARDOWN | FAILS_IN_TEARDOWN
            // @known-issue
            Marked, no reason FAILS  | FAILS
            // @known-issue
            Marked, no reason PASSES | PASSES
            Not marked FAILS         | FAILS
            """)
        void behaves(Behaviour behaviour) {
            switch (behaviour) {
                case PASSES -> assertEquals(10, roundToTen(12));
                case FAILS -> assertEquals(20, roundToTen(15));
                case THROWS -> throw new IllegalStateException("thrown by the code");
                case IS_SKIPPED -> Assumptions.assumeTrue(false, "not on this machine");
                case FAILS_IN_TEARDOWN -> failInTeardown = true;
            }
        }

        @AfterEach
        void tearDown() {
            if (failInTeardown) {
                fail("teardown");
            }
        }
    }

    /** Run by the engine test kit only: the name of a method lists its annotations in order. */
    static class SeveralSources {

        static Stream<Arguments> cases() {
            return Stream.of(Arguments.of(12, 10), Arguments.of(18, 20));
        }

        @TableTest("""
            Value | Rounded?
            // @known-issue
            15    | 20
            """)
        void TableTestMarked(int value, int rounded) {
            assertEquals(rounded, roundToTen(value));
        }

        @TableTest("""
            Value | Rounded?
            // @known-issue
            15    | 20
            """)
        @MethodSource("cases")
        void TableTestThenMethodSourceMarked(int value, int rounded) {
            assertEquals(rounded, roundToTen(value));
        }

        @MethodSource("cases")
        @TableTest("""
            Value | Rounded?
            // @known-issue
            15    | 20
            """)
        void MethodSourceThenTableTestMarked(int value, int rounded) {
            assertEquals(rounded, roundToTen(value));
        }

        @MethodSource("cases")
        @TableTest("""
            Value | Rounded?
            12    | 10
            """)
        void MethodSourceThenTableTest(int value, int rounded) {
            assertEquals(rounded, roundToTen(value));
        }
    }

    /** Run by the engine test kit only. The rows for 15 and 25 fail and are marked. */
    @SuppressWarnings("deprecation")
    static class TwoTables {

        @io.github.nchaugen.tabletest.junit.TableTest("""
            Value | Rounded?
            // @known-issue
            15    | 20
            12    | 10
            """)
        @TableTest("""
            Value | Rounded?
            18    | 20
            // @known-issue
            25    | 30
            31    | 30
            """)
        void oldTableFirst(int value, int rounded) {
            assertEquals(rounded, roundToTen(value));
        }

        @TableTest("""
            Value | Rounded?
            // @known-issue
            15    | 20
            12    | 10
            """)
        @io.github.nchaugen.tabletest.junit.TableTest("""
            Value | Rounded?
            18    | 20
            // @known-issue
            25    | 30
            31    | 30
            """)
        void newTableFirst(int value, int rounded) {
            assertEquals(rounded, roundToTen(value));
        }
    }

    /** Run by the engine test kit only. Every second case of each table fails and is marked. */
    static class ParallelTables {

        @TableTest("""
            Values                  | Values Again            | Is Marked
            {0,1,2,3,4,5,6,7,8,9}   | {0,1,2,3,4,5,6,7,8,9}   | false
            // @known-issue
            {0,1,2,3,4,5,6,7,8,9}   | {0,1,2,3,4,5,6,7,8,9}   | true
            """)
        void firstTable(int value, int other, boolean isMarked) {
            assertFalse(isMarked);
        }

        @TableTest("""
            Values                  | Values Again            | Is Marked
            // @known-issue
            {0,1,2,3,4,5,6,7,8,9}   | {0,1,2,3,4,5,6,7,8,9}   | true
            {0,1,2,3,4,5,6,7,8,9}   | {0,1,2,3,4,5,6,7,8,9}   | false
            """)
        void secondTable(int value, int other, boolean isMarked) {
            assertFalse(isMarked);
        }
    }

    /** Run by the engine test kit only: some of its cases fail on purpose. */
    static class MarkedValueSet {

        @TableTest("""
            Scenario      | Value    | Rounded?
            // @known-issue: a five rounds down
            Rounded to 20 | {15, 17} | 20
            Rounded to 20 | {18, 19} | 20
            """)
        void roundsToTen(int value, int rounded) {
            assertEquals(rounded, roundToTen(value));
        }
    }
}
