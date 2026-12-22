import org.tabletest.junit.Scenario;
import org.tabletest.junit.TableTest;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class SmokeTest {
    @TableTest({
        "a | b | sum",
        "1 | 2 | 3",
        "4 | 5 | 9"
    })
    void testBasicTableTest(int a, int b, int sum) {
        assertEquals(sum, a + b);
    }

    @TableTest({
        "Scenario | a | b | sum?",
        "Adding   | 1 | 2 | 3",
        "Zero sum | 0 | 0 | 0"
    })
    void scenario_column(int a, int b, int sum) {
        assertEquals(sum, a + b);
    }

    @TableTest({
        "name | value?",
        "     |"
    })
    void null_values(String name, String value) {
        assertNull(name);
        assertNull(value);
    }

    @TableTest({
        "a | b | sum?",
        "// this row is a comment",
        "1 | 2 | 3",
        "",
        "4 | 5 | 9"
    })
    void comments_and_blank_lines(int a, int b, int sum) {
        assertEquals(sum, a + b);
    }

    @TableTest({
        "flag  | expected?",
        "true  | true",
        "false | false"
    })
    void boolean_conversion(boolean flag, boolean expected) {
        assertEquals(expected, flag);
    }

    @TableTest({
        "Scenario     | a | b | sum?",
        "Adding       | 1 | 2 | 3",
        "// @known-issue: the sum is wrong",
        "Wrong result | 1 | 2 | 4"
    })
    void known_issue(int a, int b, int sum) {
        assertEquals(sum, a + b);
    }
}
