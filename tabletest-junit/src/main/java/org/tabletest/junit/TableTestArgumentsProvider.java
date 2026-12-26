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
package org.tabletest.junit;

import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.ArgumentsSource;
import org.tabletest.parser.KnownIssue;
import org.tabletest.parser.Row;
import org.tabletest.parser.Table;
import org.tabletest.parser.TableParser;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static java.util.stream.Collectors.toList;
import static org.junit.platform.commons.support.AnnotationSupport.findRepeatableAnnotations;
import static org.tabletest.junit.ParameterTypeConverter.convertValue;
import static org.tabletest.junit.ScenarioNameUtil.hasScenarioName;
import static org.tabletest.junit.ScenarioNameUtil.hasUndeclaredColumn;
import static org.tabletest.junit.ScenarioNameUtil.toDisplayName;
import static org.tabletest.junit.TableTestException.knownIssueBelowAnotherSource;
import static org.tabletest.junit.TableTestException.notEnoughTestParameters;
import static org.tabletest.junit.TableTestException.rowWidthMismatch;
import static org.tabletest.junit.ValueSetUtil.generateValueCombinations;
import static org.tabletest.junit.ValueSetUtil.validateValueSetsNotEmpty;

/**
 * Provides arguments for parameterized tests from tabular data in TableTest format.
 * <p>
 * Parses table format strings, validates column/parameter count matching, and converts
 * each row into appropriately typed method arguments. Supports both inline tables and
 * external resources.
 */
public class TableTestArgumentsProvider {

    private static final List<Class<?>> TABLE_SOURCES = Arrays.asList(
        TableArgumentsProvider.class,
        io.github.nchaugen.tabletest.junit.TableArgumentsProvider.class
    );

    /**
     * Provides a stream of arguments for parameterized tests from tabular data.
     * <p>
     * The method parses the table string provided by the input string, validates
     * that the number of columns matches the number of method parameters, and
     * converts each row into one or more method arguments.
     * <p>
     * A row becomes multiple instances of method arguments when cells contain sets of
     * values and the corresponding test method parameter is not of type Set. In this
     * situation, method arguments are generated for all set values. If multiple columns
     * contain sets, method arguments are generated for all combinations.
     * <p>
     * NOTE! Be careful with excessive use of expanding sets in the same table, as the
     * number of value combinations can quickly explode and cause long run times.
     *
     * @param context The current extension context
     * @param input   The string containing the table data
     * @return A stream of Arguments objects, one for each data row in the table
     * @throws TableTestException if unable to provide an argument
     */
    public static Stream<? extends Arguments> provideArgumentsForInput(ExtensionContext context, String input) {
        return provideArguments(context, input, TestCases::add);
    }

    /**
     * Provides the arguments of the table of {@link TableTest}, and states the row of each test
     * case for other extensions: see {@link StatedRows}.
     * <p>
     * See {@link #provideArgumentsForInput(ExtensionContext, String)} for the table semantics.
     */
    static Stream<? extends Arguments> provideArgumentsWithStatedRows(ExtensionContext context, String input) {
        return provideArguments(
            context,
            input,
            hasOnlyTablesAbove(context.getRequiredTestMethod()) ? TestCases::addWithStatedRow : TestCases::add
        );
    }

    private static Stream<? extends Arguments> provideArguments(
        ExtensionContext context,
        String input,
        BiConsumer<TestCases, TestCase> addCase
    ) {
        Table table = TableParser.parse(input);
        refuseMarkersBelowAnotherSource(table, context.getRequiredTestMethod());
        TestCases testCases = TestCases.of(context);
        return testCasesOf(context.getRequiredTestMethod(), table)
            .peek(testCase -> addCase.accept(testCases, testCase))
            .map(TestCase::arguments);
    }

    /**
     * Provides a stream of arguments for the given test method from tabular data.
     * <p>
     * See {@link #provideArgumentsForInput(ExtensionContext, String)} for the table semantics.
     *
     * @param testMethod The test method the arguments are provided for
     * @param input      The string containing the table data
     * @return A stream of Arguments objects, one for each data row in the table
     * @throws TableTestException if unable to provide an argument
     */
    public static Stream<? extends Arguments> provideArgumentsForInput(Method testMethod, String input) {
        return testCasesOf(testMethod, TableParser.parse(input)).map(TestCase::arguments);
    }

    /**
     * A marked row is found again by the number of its test case. JUnit takes the cases from the
     * sources in the order of the annotations, so the cases of a source above the table would move
     * those numbers.
     */
    private static void refuseMarkersBelowAnotherSource(Table table, Method testMethod) {
        boolean hasMarker = table.rows().stream().anyMatch(row -> knownIssueOf(row).isPresent());
        if (hasMarker && isBelowAnotherSource(testMethod)) {
            throw new TableTestException(knownIssueBelowAnotherSource());
        }
    }

    /** A second table above the table is no other source: its cases are known. */
    private static boolean isBelowAnotherSource(Method testMethod) {
        return findRepeatableAnnotations(testMethod, ArgumentsSource.class).stream()
            .findFirst()
            .filter(source -> !TABLE_SOURCES.contains(source.value()))
            .isPresent();
    }

    /**
     * The number of a case of the table of {@link TableTest} is known when only tables stand above
     * it: JUnit takes the cases from the sources in the order of the annotations, and the cases of
     * a table are known.
     */
    private static boolean hasOnlyTablesAbove(Method testMethod) {
        List<Class<?>> sources = findRepeatableAnnotations(testMethod, ArgumentsSource.class).stream()
            .map(ArgumentsSource::value)
            .collect(toList());
        int table = sources.indexOf(TableArgumentsProvider.class);
        return table >= 0 && TABLE_SOURCES.containsAll(sources.subList(0, table));
    }

    private static Stream<TestCase> testCasesOf(Method testMethod, Table table) {
        Parameter[] parameters = resolveParameters(testMethod, table.columnCount());
        validateRowWidths(table);

        List<Row> rows = table.rows();
        return IntStream.range(0, rows.size())
            .boxed()
            .flatMap(index -> toTestCases(rows.get(index), index + 1, parameters));
    }

    /**
     * Validates that every data row has the same number of cells as the header row.
     * <p>
     * Without this guarantee, rows with missing or extra cells would silently shift
     * values to the wrong parameters or be misread as having a scenario name column.
     *
     * @param table The parsed table
     * @throws TableTestException if a data row's width differs from the header's
     */
    private static void validateRowWidths(Table table) {
        List<Row> rows = table.rows();
        IntStream.range(0, rows.size())
            .filter(index -> rows.get(index).valueCount() != table.columnCount())
            .findFirst()
            .ifPresent(index -> {
                throw new TableTestException(
                    rowWidthMismatch(index + 1, rows.get(index), table.columnCount())
                );
            });
    }

    /**
     * Resolves and validates method parameters against the table structure.
     * <p>
     * Verifies that there are enough method parameters to represent the table columns.
     * One extra column is allowed, which will be interpreted as the name of the argument set.
     *
     * @param testMethod  The test method
     * @param columnCount The number of columns in the table
     * @return Array of method parameters
     * @throws TableTestException if there are fewer parameters than columns
     */
    private static Parameter[] resolveParameters(Method testMethod, int columnCount) {
        Parameter[] parameters = testMethod.getParameters();
        if (parameters.length < columnCount - 1) {
            throw new TableTestException(notEnoughTestParameters(parameters.length, columnCount));
        }
        return parameters;
    }

    /**
     * Converts a table row into a stream of test cases by mapping each cell value to the
     * corresponding parameter type and expanding value sets to one test case per value.
     * <p>
     * Uses {@link ParameterTypeConverter} to convert cell values to the expected parameter type.
     * <p>
     * If the row has one additional cell compared to the number of parameters, the first cell is
     * assumed to be the name of the argument set. Alternatively, a single parameter with annotation
     * `@Scenario` will be used as the name.
     *
     * @param row        The row of data from the table
     * @param position   The position of the row among the data rows of the table, from 1
     * @param parameters The method parameters defining the expected types
     * @return Stream of test cases containing the converted values
     */
    private static Stream<TestCase> toTestCases(Row row, int position, Parameter[] parameters) {

        Row dataRow = row.skipFirstIf(hasUndeclaredColumn(row, parameters)); // first column is scenario name by convention
        List<Object> convertedValues = dataRow
            .mapIndexed((index, cell) -> convertValue(cell, parameters[index]))
            .collect(toList());
        validateValueSetsNotEmpty(convertedValues, parameters, dataRow);

        List<Arguments> cases = generateValueCombinations(convertedValues, parameters, 0)
            .map(values -> toArguments(values, row, parameters))
            .collect(toList());
        return cases.stream()
            .map(arguments -> new TestCase(arguments, position, knownIssueOf(row), cases.size() > 1));
    }

    private static Arguments toArguments(List<?> values, Row row, Parameter[] parameters) {
        return hasScenarioName(row, parameters)
            ? Arguments.argumentSet(toDisplayName(values, row, parameters), values.toArray())
            : Arguments.of(values.toArray());
    }

    /**
     * Another dependency, such as tabletest-reporter-junit 1.7.0, can put a parser older than 1.4.0
     * on the class path. That parser reads a marker as a comment, so no row has a known issue.
     */
    private static Optional<KnownIssue> knownIssueOf(Row row) {
        try {
            return row.knownIssue();
        } catch (NoSuchMethodError olderParser) {
            return Optional.empty();
        }
    }
}
