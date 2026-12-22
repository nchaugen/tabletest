/*
 * Copyright 2025-present Nils Christian Haugen
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.tabletest.parser;

import java.util.AbstractMap;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

import static java.util.stream.Collectors.toList;

/**
 * Parser for converting TableTest format text into Table object.
 */
public class TableParser {
    private static final String ROW_SEPARATOR = "\\n";

    private TableParser() {
    }

    /**
     * Parses input string in TableTest format into a Table representation.
     * String values are unwrapped from their quotes.
     *
     * @param input string to parse
     * @return Table with parsed rows (first valid row as header)
     * @throws NullPointerException if input is null
     */
    public static Table parse(String input) {
        return parse(input, false);
    }

    /**
     * Parses input string in TableTest format into a Table representation.
     *
     * @param input      string to parse
     * @param keepQuotes if true, keeps the written form, as a formatter needs it: string values keep
     *                   their quotes, and a set is a {@link WrittenSet} with every element as written;
     *                   if false, unwraps quotes, and a set holds each value once
     * @return Table with parsed rows (first valid row as header)
     * @throws NullPointerException    if input is null
     * @throws TableTestParseException if input contains no table rows, or a known-issue marker with
     *                                 no data row on the next line
     */
    public static Table parse(String input, boolean keepQuotes) {
        List<String> lines = Arrays.asList(input.split(ROW_SEPARATOR));
        List<Integer> rowLines = IntStream.range(0, lines.size())
            .filter(line -> isRow(lines.get(line)))
            .boxed()
            .collect(toList());
        List<Row> rows = rowLines.stream()
            .map(line -> parseRow(lines.get(line), keepQuotes).withKnownIssue(statedAbove(line, lines)))
            .collect(toList());
        if (rows.isEmpty()) {
            throw new TableTestParseException(
                "Table has no rows: input was empty or contained only blank lines and comments");
        }
        refuseMisplacedMarkers(lines, rowLines.subList(1, rowLines.size()));
        return new Table(rows).withHeadersInRows();
    }

    /** A row is a line that is neither blank nor a comment. */
    private static boolean isRow(String line) {
        String content = line.trim();
        return !content.isEmpty() && !content.startsWith("//");
    }

    private static Optional<KnownIssue> statedAbove(int line, List<String> lines) {
        return line == 0 ? Optional.empty() : KnownIssue.statedBy(lines.get(line - 1));
    }

    private static void refuseMisplacedMarkers(List<String> lines, List<Integer> dataRowLines) {
        IntStream.range(0, lines.size())
            .filter(line -> KnownIssue.statedBy(lines.get(line)).isPresent())
            .filter(line -> !dataRowLines.contains(line + 1))
            .findFirst()
            .ifPresent(line -> {
                throw new TableTestParseException(
                    "`" + lines.get(line).trim() + "` marks no row: a data row must be on the next line");
            });
    }

    private static Row parseRow(String line, boolean keepQuotes) {
        ParseResult parsedRow = RowParser.parse(line);
        if (parsedRow.isIncomplete()) {
            throw new TableTestParseException("Failed to parse `" + parsedRow.rest() + "` in row `" + line + "`"
                + (BracketedPipe.isIn(parsedRow.rest())
                ? ". Quote the value with a `|` inside the brackets, as in `['a | b']`"
                : ""));
        }
        return new Row(parsedRow.captures().stream()
            .map(v -> unwrapValue(v, keepQuotes))
            .collect(toList()));
    }

    private static Object unwrapValue(Object value, boolean keepQuotes) {
        if (value == null) return null;
        if (value instanceof StringValue) {
            StringValue sv = (StringValue) value;
            return keepQuotes ? sv.withQuotes() : sv.value();
        }
        if (value instanceof List) return unwrapList((List<?>) value, keepQuotes);
        if (value instanceof WrittenSet) return unwrapSet((WrittenSet) value, keepQuotes);
        if (value instanceof Map) return unwrapMap((Map<?, ?>) value, keepQuotes);
        return value;
    }

    private static List<Object> unwrapList(List<?> list, boolean keepQuotes) {
        return list.stream().map(v -> unwrapValue(v, keepQuotes)).collect(toList());
    }

    /** A set as written when keeping quotes, for a formatter; otherwise each value once. */
    private static Object unwrapSet(WrittenSet set, boolean keepQuotes) {
        List<Object> elements = unwrapList(set.elements(), keepQuotes);
        return keepQuotes ? new WrittenSet(elements) : new LinkedHashSet<>(elements);
    }

    private static LinkedHashMap<Object, Object> unwrapMap(Map<?, ?> map, boolean keepQuotes) {
        return map.entrySet().stream()
            .map(e -> unwrapEntry(e, keepQuotes))
            .collect(LinkedHashMap::new, TableParser::putEntry, Map::putAll);
    }

    private static Map.Entry<Object, Object> unwrapEntry(Map.Entry<?, ?> entry, boolean keepQuotes) {
        return new AbstractMap.SimpleEntry<>(unwrapValue(entry.getKey(), keepQuotes), unwrapValue(entry.getValue(), keepQuotes));
    }

    private static Object putEntry(LinkedHashMap<Object, Object> m, Map.Entry<Object, Object> e) {
        return m.put(e.getKey(), e.getValue());
    }

}
