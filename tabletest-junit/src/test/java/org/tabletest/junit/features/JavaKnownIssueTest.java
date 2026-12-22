package org.tabletest.junit.features;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.testkit.engine.EngineTestKit;
import org.junit.platform.testkit.engine.EventType;
import org.tabletest.junit.Description;
import org.tabletest.junit.KnownIssueException;
import org.tabletest.junit.TableTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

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
