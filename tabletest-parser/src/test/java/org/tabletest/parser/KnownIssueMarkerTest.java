package org.tabletest.parser;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.junit.Lines;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Known issues")
@Description("""
        A comment can mark the row below it as a known issue: the row is right, and the code
        is wrong for now. The row stays in the table and still runs.
        """)
public class KnownIssueMarkerTest {

    @DisplayName("Reads a @known-issue comment as a marker")
    @Description("Each comment line stands directly above a data row.")
    @TableTest("""
        Scenario                         | Comment Line                              | Marks the row? | Reason?
        With a reason                    | "// @known-issue: a five rounds down"     | true           | a five rounds down
        With no colon                    | "// @known-issue a five rounds down"      | true           | a five rounds down
        With no reason                   | {"// @known-issue", "// @known-issue: "}  | true           |
        With no space                    | "//@known-issue:late"                     | true           | late
        With more space than it needs    | "  //   @known-issue:   late  bus  "      | true           | late  bus
        With a colon later in the line   | "// @known-issue late: see the bus rule"  | true           | "late: see the bus rule"
        With pipes and brackets          | "// @known-issue: a | b [c"               | true           | "a | b [c"
        A longer word                    | "// @known-issues: late"                  | false          |
        Another case                     | "// @Known-Issue: late"                   | false          |
        No at sign                       | "// known-issue: late"                    | false          |
        Text before the word             | "// see @known-issue: late"               | false          |
        A third slash                    | "/// @known-issue: late"                  | false          |
        """)
    void shouldReadMarker(String commentLine, boolean marksTheRow, String reason) {
        Row row = TableParser.parse("a\n" + commentLine + "\n1").row(0);

        assertEquals(marksTheRow, row.knownIssue().isPresent());
        assertEquals(Optional.ofNullable(reason), row.knownIssue().flatMap(KnownIssue::reason));
    }

    @DisplayName("Marks only the row directly below the marker")
    @TableTest("""
        Scenario                 | Input                                                        | Marked rows?
        No marker                | [a, 1, 2]                                                    | []
        One marked row           | [a, 1, "// @known-issue: late", 2, 3]                        | [2]
        Two marked rows          | [a, "// @known-issue: late", 1, 2, "// @known-issue", 3]     | [1, 3]
        A comment above a marker | [a, "// The bus rule", "// @known-issue: late", 1]           | [1]
        """)
    void shouldMarkTheNextRow(@Lines List<String> inputLines, List<Integer> markedRows) {
        Table table = TableParser.parse(String.join("\n", inputLines));

        assertEquals(markedRows, IntStream.rangeClosed(1, table.rowCount())
            .filter(number -> table.row(number - 1).knownIssue().isPresent())
            .boxed()
            .toList());
    }

    @DisplayName("Refuses a marker with no data row directly below it")
    @TableTest("""
        Scenario             | Input                                                     | Error message?
        Above the header row | ["// @known-issue: late", a, 1]                           | "`// @known-issue: late` marks no row: a data row must be on the next line"
        Above a blank line   | [a, "// @known-issue: late", '', 1]                       | "`// @known-issue: late` marks no row: a data row must be on the next line"
        Above a comment      | [a, "// @known-issue: late", "// The bus rule", 1]        | "`// @known-issue: late` marks no row: a data row must be on the next line"
        Above another marker | [a, "// @known-issue: late", "// @known-issue: early", 1] | "`// @known-issue: late` marks no row: a data row must be on the next line"
        On the last line     | [a, 1, "// @known-issue: late"]                           | "`// @known-issue: late` marks no row: a data row must be on the next line"
        """)
    void shouldRefuseMisplacedMarker(@Lines List<String> inputLines, String expectedErrorMessage) {
        TableTestParseException failure = assertThrows(
            TableTestParseException.class,
            () -> TableParser.parse(String.join("\n", inputLines))
        );

        assertEquals(expectedErrorMessage, failure.getMessage());
    }

    @Test
    void shouldReadMarkerWithWindowsLineEnding() {
        Row row = TableParser.parse("a\r\n// @known-issue: late\r\n1\r\n").row(0);

        assertEquals(Optional.of("late"), row.knownIssue().flatMap(KnownIssue::reason));
    }

    @Test
    void shouldKeepTheMarkWhenARowLosesItsScenarioCell() {
        Row row = TableParser.parse("Scenario | a\n// @known-issue: late\nBus | 1").row(0);

        assertEquals(Optional.of("late"), row.skipFirstIf(true).knownIssue().flatMap(KnownIssue::reason));
        assertEquals(Optional.of("late"), row.skipFirstUnless(false).knownIssue().flatMap(KnownIssue::reason));
    }
}
