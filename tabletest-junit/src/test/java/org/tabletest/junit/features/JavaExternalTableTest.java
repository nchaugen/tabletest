package org.tabletest.junit.features;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.InputResolver;
import org.tabletest.junit.TableTest;
import org.tabletest.junit.TableTestException;
import org.tabletest.reporter.junit.Lines;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("External table files")
@Description("""
        A table can live in a classpath resource file instead of the annotation:
        @TableTest(resource = "external.table", encoding = "UTF-8").

        The first four rules below call the loading API with those same arguments. Their tables
        can therefore show which paths resolve, what text the file's bytes become, and how loading
        fails.

        The rules after them are driven by the very files shown. Each row comes from a line of the
        file rather than from the annotation.
        """)
public class JavaExternalTableTest {

    @DisplayName("Resolves a resource path from the classpath root")
    @Description("""
            The rule reads each file as UTF-8, and the column holds the lines of the file
            itself. A leading slash makes no difference, and the first row holds both spellings
            of a root path.
            """)
    @TableTest("""
        Scenario            | Resource path                     | Lines loaded from the file?
        Path at the root    | {external.table, /external.table} | ["Scenario   | a | b | a + b?", "Zero sum   | 0 | 0 | 0", "Zero right | 2 | 0 | 2", "Two twos   | 2 | 2 | 4"]
        Path in a subfolder | subfolder/nested.table            | ["Scenario  | a | b | a - b?", "Positive  | 3 | 1 | 2", "Negative  | 1 | 3 | -2"]
        """)
    void resolves_resource_paths(String resourcePath, @Lines List<String> expectedLines) {
        assertEquals(
            String.join("\n", expectedLines),
            InputResolver.loadResource(resourcePath, "UTF-8", getClass())
        );
    }

    @DisplayName("Decodes the file's bytes with the declared encoding")
    @Description("""
            The last row of /subfolder/custom_encoding.table holds the six ISO-8859-1
            letters ÉÜ¥ÆØÅ. Read in another encoding the same bytes decode to other
            characters, so the encoding belongs with the resource path.
            """)
    @TableTest("""
        Scenario                   | Encoding   | Characters in the last row's first cell? | Code points?
        The encoding the file uses | ISO-8859-1 | 6                                        | [201, 220, 165, 198, 216, 197]
        Read as UTF-8 instead      | UTF-8      | 5                                        | [65533, 1829, 65533, 65533, 65533]
        """)
    void decodes_bytes_with_the_declared_encoding(
        String encoding,
        int expectedCharacterCount,
        List<Integer> expectedCodePoints
    ) {
        String firstCellOfLastRow = firstCellOfLastRow(
            InputResolver.loadResource("/subfolder/custom_encoding.table", encoding, getClass())
        );
        assertEquals(expectedCharacterCount, firstCellOfLastRow.length());
        assertEquals(expectedCodePoints, firstCellOfLastRow.chars().boxed().toList());
    }

    @DisplayName("Names the file when a resource cannot be read")
    @Description("""
            Loading fails in two ways. The table shows the first way twice, because the search
            has two halves. A path can resolve to nothing at the classpath root, or inside a
            folder on it. The second way is a file that resolves while the declared encoding
            cannot decode it.

            Every failure raises the same exception type. The message tells the two ways apart,
            and each message names the file the rule could not read.
            """)
    @TableTest("""
        Scenario                | Resource path  | Encoding | Throws?                                | Error message?
        No such file anywhere   | no_such.table  | UTF-8    | org.tabletest.junit.TableTestException | External table file no_such.table not found, searched the classpath relative to org.tabletest.junit.features.JavaExternalTableTest and from the root
        Subfolder file misspelt | subfolder/x    | UTF-8    | org.tabletest.junit.TableTestException | External table file subfolder/x not found, searched the classpath relative to org.tabletest.junit.features.JavaExternalTableTest and from the root
        Encoding does not exist | external.table | Latin-42 | org.tabletest.junit.TableTestException | Failed to read table from external file external.table using encoding Latin-42
        """)
    void reports_a_resource_it_cannot_read(
        String resourcePath,
        String encoding,
        Class<? extends Throwable> expectedException,
        String expectedMessage
    ) {
        Throwable thrown = assertThrows(
            expectedException,
            () -> InputResolver.loadResource(resourcePath, encoding, getClass())
        );
        assertEquals(expectedMessage, thrown.getMessage());
    }

    @DisplayName("Refuses an inline table together with a resource")
    @Description("""
            The two columns on the left hold the value and the resource of one @TableTest. A blank
            cell is one that the annotation leaves out. A rule with no message uses its table.
            """)
    @TableTest("""
        Scenario               | Inline table | Resource path  | Error message?
        Only an inline table   | a            |                |
        Only a resource        |              | external.table |
        Both                   | a            | external.table | "@TableTest has both an inline table and the resource external.table, and it can run only one of them. Remove either value or resource"
        Inline table of spaces | '  '         | external.table |
        """)
    void refuses_an_inline_table_together_with_a_resource(String inlineTable, String resourcePath, String message) {
        assertEquals(message, failureOf(inlineTable, resourcePath));
    }

    private String failureOf(String inlineTable, String resourcePath) {
        try {
            InputResolver.resolve(orEmpty(inlineTable), orEmpty(resourcePath), "UTF-8", getClass());
            return null;
        } catch (TableTestException failure) {
            return failure.getMessage();
        }
    }

    private static String orEmpty(String value) {
        return value == null ? "" : value;
    }

    @DisplayName("Runs a table loaded from a resource like an inline one")
    @Description("The rows below are the lines of src/test/resources/external.table.")
    @TableTest(resource = "external.table")
    void table_in_external_file_in_implicit_root(int a, int b, int expectedSum) {
        assertEquals(expectedSum, a + b);
    }

    @TableTest(resource = "/external.table")
    void table_in_external_file_in_explicit_root(int a, int b, int expectedSum) {
        assertEquals(expectedSum, a + b);
    }

    @DisplayName("Resource files can declare a non-default character encoding")
    @Description("""
            The rows below are the lines of src/test/resources/subfolder/custom_encoding.table.
            The rule reads that file with encoding = "ISO-8859-1". The letters in the last row
            count as six characters. That holds only where the rule reads the file in the
            encoding the author wrote it in.
            """)
    @TableTest(resource = "/subfolder/custom_encoding.table", encoding = "ISO-8859-1")
    void table_in_external_file_in_subfolder_with_custom_encoding(String string, int expectedLength) {
        assertEquals(expectedLength, string.length());
    }

    private static String firstCellOfLastRow(String table) {
        List<String> lines = List.of(table.split("\n"));
        return lines.get(lines.size() - 1).split("\\|")[0].trim();
    }
}
