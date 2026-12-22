package org.tabletest.parser;

import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Row grammar")
@Description("""
        These rules cover how one line divides into fields. They apply before the parser
        reads a field as a value.

        Each Row below is parsed as the only data row under a one-column header. Fields
        shows the captured field list, printed back out. Fields is text rather than a list
        column because a list cannot hold a null element: writing [a, , c] is itself a parse
        error. A null field is what several of these rules are about.
        """)
public class RowGrammarTest {

    @DisplayName("Divides a row into fields at each unquoted pipe")
    @Description("""
            A leading pipe, a trailing pipe, or two pipes together leave a field with no text.
            The parser captures that field as null.

            Spacing around a pipe changes nothing. One row carries both spellings of the same
            three fields, in place of two rows with one expectation between them.
            """)
    @TableTest("""
        Scenario                     | Row                    | Fields?
        No pipe at all               | a                      | "[a]"
        One pipe                     | "a | b"                | "[a, b]"
        Spaced or unspaced pipes     | {"a | b | c", "a|b|c"} | "[a, b, c]"
        A trailing pipe              | "a | b |"              | "[a, b, null]"
        A leading pipe               | "| a | b"              | "[null, a, b]"
        An empty field between pipes | "a | | c"              | "[a, null, c]"
        Nothing but pipes            | "|||"                  | "[null, null, null, null]"
        """)
    void shouldDivideRowIntoFields(String row, String fields) {
        assertEquals(fields, TableParser.parse("Field\n" + row).row(0).values().toString());
    }

    @DisplayName("Keeps a quoted pipe inside its field")
    @Description("Either quote style works; the surrounding quotes are discarded from the field.")
    @TableTest("""
        Scenario           | Row                            | Fields?
        Either quote style | {'"a | b" | c', "'a | b' | c"} | "[a | b, c]"
        Whole row quoted   | '"a | b | c"'                  | "[a | b | c]"
        """)
    void shouldKeepPipeInsideQuotedField(String row, String fields) {
        assertEquals(fields, TableParser.parse("Field\n" + row).row(0).values().toString());
    }

    @DisplayName("Treats every control character as whitespace")
    @Description("""
            Whitespace is every character from U+0000 to U+0020, not only space and tab. The
            parser removes it around a field and around a list, set, or map element. Quote a
            value to keep a control character at its start or end.

            A cell cannot hold a control character, so ␋ in these rows stands for a vertical tab
            (U+000B) and ␀ stands for NUL (U+0000).
            """)
    @TableTest("""
        Scenario                | Row      | Fields?
        Before a quoted value   | "␋'x'"   | "[x]"
        After a quoted value    | "'x'␋"   | "[x]"
        Before a list           | "␋[x]"   | "[[x]]"
        Before a quoted element | "[␋'x']" | "[[x]]"
        After a quoted element  | "['x'␋]" | "[[x]]"
        At the end of a value   | "x␀"     | "[x]"
        The whole field         | "a | ␋"  | "[a, null]"
        Inside a quoted value   | "'␋x'"   | "[␋x]"
        """)
    void shouldTreatControlCharactersAsWhitespace(String row, String fields) {
        assertEquals(
            withControlCharacters(fields),
            TableParser.parse("Field\n" + withControlCharacters(row)).row(0).values().toString()
        );
    }

    private static String withControlCharacters(String text) {
        return text.replace('␋', '\u000B').replace('␀', '\u0000');
    }

    @DisplayName("Refuses an unquoted pipe inside a list, set, or map")
    @Description("""
            Brackets and braces do not protect a pipe. Only quotes do.

            The pipe splits the row inside the collection, so the collection has no end. The error
            message names the pipe when the brackets close after it.
            """)
    @TableTest("""
        Scenario                       | Row                | Error message?
        Unquoted pipe in a list        | "[a | b]"          | "Failed to parse `[a | b]` in row `[a | b]`. Quote the value with a `|` inside the brackets, as in `['a | b']`"
        Unquoted pipe in a set         | "{a | b}"          | "Failed to parse `{a | b}` in row `{a | b}`. Quote the value with a `|` inside the brackets, as in `['a | b']`"
        Unquoted pipe in a map value   | "[k: a | b]"       | "Failed to parse `[k: a | b]` in row `[k: a | b]`. Quote the value with a `|` inside the brackets, as in `['a | b']`"
        Unquoted pipe in a nested list | "[[x], [a | b]]"   | "Failed to parse `[[x], [a | b]]` in row `[[x], [a | b]]`. Quote the value with a `|` inside the brackets, as in `['a | b']`"
        Pipe after an apostrophe       | "[it's | b]"       | "Failed to parse `[it's | b]` in row `[it's | b]`. Quote the value with a `|` inside the brackets, as in `['a | b']`"
        Bracket that never closes      | "[a | b"           | "Failed to parse `[a | b` in row `[a | b`"
        Next cell closes its own list  | "[a | [b]"         | "Failed to parse `[a | [b]` in row `[a | [b]`"
        Quoted pipe, missing element   | "['a | b',]"       | "Failed to parse `['a | b',]` in row `['a | b',]`"
        """)
    void shouldRejectUnquotedPipeInsideCollection(String row, String expectedErrorMessage) {
        TableTestParseException actualException = assertThrows(
            TableTestParseException.class,
            () -> TableParser.parse("Field\n" + row)
        );

        assertEquals(expectedErrorMessage, actualException.getMessage());
    }

}
