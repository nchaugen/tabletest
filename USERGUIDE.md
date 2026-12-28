# TableTest User Guide
TableTest allows you to express how the system is expected to behave through multiple examples in a concise table format. This reduces the amount of test code and makes it easier to understand, extend, and maintain your tests.

## Table of Contents
- [Usage](#usage)
- [Value Formats](#value-formats)
  - [Single Values](#single-values)
  - [List Values](#list-values)
  - [Set Values](#set-values)
  - [Map Values](#map-values)
  - [Nested Values](#nested-values)
- [Value Conversion](#value-conversion)
  - [Built-In Conversion](#built-in-conversion)
  - [Array Parameters](#array-parameters)
  - [Custom Conversion](#custom-conversion)
  - [Custom Converter Sources](#custom-converter-sources)
  - [Custom Converters in Kotlin](#custom-converters-in-kotlin)
  - [Converter Search Strategy in Java](#converter-search-strategy-in-java)
  - [Converter Search Strategy in Kotlin](#converter-search-strategy-in-kotlin)
  - [Overriding Built-In Conversion](#overriding-built-in-conversion)
  - [Converting Values of Type Object](#converting-values-of-type-object)
- [Additional Features](#additional-features)
  - [Scenario Names](#scenario-names)
  - [Null Values](#null-values)
  - [Value Sets](#value-sets)
  - [Comments and Blank Lines](#comments-and-blank-lines)
  - [Known Issues](#known-issues)
  - [Table in External File](#table-in-external-file)
  - [Parameters Provided By ParameterResolvers](#parameters-provided-by-parameterresolvers)
  - [Escape Sequences](#escape-sequences)
  - [Explicit Argument Conversion](#explicit-argument-conversion)
  - [Row of a Test Case for Other Extensions](#row-of-a-test-case-for-other-extensions)


## Usage
TableTest-style test methods are declared using the `@TableTest` annotation. The annotation accepts a table of data as a text block (Java 15+), a string array (Java 8–14), a Kotlin raw string, or as an [external resource](#table-in-external-file).

```java
@TableTest("""
    Scenario                              | Year | Is leap year?
    Years not divisible by 4              | 2001 | false
    Years divisible by 4                  | 2004 | true
    Years divisible by 100 but not by 400 | 2100 | false
    Years divisible by 400                | 2000 | true
    """)
public void leapYearCalculation(Year year, boolean expectedResult) {
    assertEquals(expectedResult, year.isLeap(), "Year " + year);
}
```

On Java 8–14, where text blocks are unavailable, pass each row as an element of a string array:

```java
@TableTest({
    "Scenario                              | Year | Is leap year?",
    "Years not divisible by 4              | 2001 | false",
    "Years divisible by 4                  | 2004 | true",
    "Years divisible by 100 but not by 400 | 2100 | false",
    "Years divisible by 400                | 2000 | true"
})
public void leapYearCalculation(Year year, boolean expectedResult) {
    assertEquals(expectedResult, year.isLeap(), "Year " + year);
}
```

Each array element represents one row. Empty string elements and comment lines (`//`) are ignored.

Tables use the pipe character (`|`) to separate columns and newline to separate rows. The first row is the header containing column names. Header cells cannot be blank. The following lines are data rows.

Column values can be [single values](#single-values), [lists](#list-values), [sets](#set-values), or [maps](#map-values). Values are automatically converted to the type of the corresponding test parameter.

Each data row will invoke the test method with the cell values being passed as arguments. Optionally, the first column may contain a [scenario name](#scenario-names) describing the situation being exemplified by each row. There must be a test method parameter for each value column (scenario name column excluded). Columns map to parameters based strictly on order, so the first value column maps to the first parameter, the second value column to the second parameter, etc. The column header names and parameter names can be different, but keeping them aligned improves readability.

Technically `@TableTest` is a JUnit `@ParameterizedTest` with a custom-format argument source. Like regular JUnit test methods, `@TableTest` methods must not be `private` or `static` and must not return a value.


## Value Formats
The TableTest format supports four types of values: [single values](#single-values), [lists](#list-values), [sets](#set-values), and [maps](#map-values).

### Single Values
Single values can appear with or without quotes. Surrounding single (`'`) or double (`"`) quotes are required when the value contains a `|` character, or starts with `[` or `{`. For single values appearing as elements in a list, set, or map (see below), the characters `,`, `:`, `]`, and `}` also make the value require quotes to be successfully parsed.

Whitespace around unquoted values is trimmed. Whitespace means space, tab, and every other control character from U+0000 to U+0020. To preserve leading or trailing whitespace, use quotes. Empty values are represented by adjacent quote pairs (`""` or `''`). [Null values](#null-values) are represented by a blank cell.

Quote characters cannot be escaped inside quoted values. To include single quotes in a value, use double quotes around it, and vice versa. Quotes only have special meaning at the start of a value, so a value containing both kinds of quotes can be left unquoted when it doesn't otherwise require quoting (e.g. `a'b"c`). An opening quote without a matching closing quote is not an error: the value parses as a literal including the quote character (e.g. `'abc` is the value `'abc`).

```java

@TableTest("""
    Value                  | Length?
    Hello, world!          | 13
    "cat file.txt | wc -l" | 20
    "[]"                   | 2
    ''                     | 0
    """)
void testString(String value, int expectedLength) {
    assertEquals(expectedLength, value.length());
}
```

### List Values
Lists are enclosed in square brackets with comma-separated elements. Lists can contain single values or compound values (nested lists/sets/maps). Empty lists are represented by `[]`. Lists also convert to array parameter types — see [Array Parameters](#array-parameters).

```java
@TableTest("""
    List      | size? | sum?
    []        | 0     | 0
    [1]       | 1     | 1
    [3, 2, 1] | 3     | 6
    """)
void integerList(List<Integer> list, int expectedSize, int expectedSum) {
  assertEquals(expectedSize, list.size());
  assertEquals(expectedSum, list.stream().mapToInt(Integer::intValue).sum());
}
```

### Set Values
Sets are enclosed in curly braces with comma-separated elements. Sets can contain single values or compound values (nested lists/sets/maps). Empty sets are represented by `{}`. A set parameter iterates in the order the cell wrote its elements — they are neither sorted nor reordered by hashing — so order-sensitive assertions on a `Set` parameter are safe.

```java
@TableTest("""
    Set              | Size?
    {1, 2, 3, 2, 1}  | 3
    {Hello, Hello}   | 1
    {}               | 0
    """)
void testSet(Set<String> set, int expectedSize) {
    assertEquals(expectedSize, set.size());
}
```

### Map Values
Maps use square brackets with comma-separated key-value pairs. Colons separate keys and values. Keys can be unquoted or quoted. Unquoted keys cannot contain characters `,`, `:`, `|`, `[`, `]`, `{`, `}`, `'`, or `"`. To use keys containing these characters or whitespace, wrap them in single or double quotes. Keys must be unique within a map — repeating a key is a parse error, and quoted and unquoted spellings of the same key count as the same key. Values can be single (unquoted/quoted) or compound (list/set/map). Empty maps are represented by `[:]`. A map parameter iterates its entries in the order the cell wrote them.

```java

@TableTest("""
    Map                                  | Size?
    [one: 1, two: 2, three: 3]           | 3
    ["key with spaces": value]           | 1
    ['key:with:colons': value, plain: 2] | 2
    [:]                                  | 0
    """)
void testMap(Map<String, Integer> map, int expectedSize) {
    assertEquals(expectedSize, map.size());
}
```

### Nested Values
TableTest supports nesting compound types (lists, sets, maps). 

```java
@TableTest("""
    Student grades                                                  | Highest grade? | Average grade? | Pass count?
    [Alice: [95, 87, 92], Bob: [78, 85, 90], Charlie: [98, 89, 91]] | 98             | 89.4           | 3
    [David: [45, 60, 70], Emma: [65, 70, 75], Frank: [82, 78, 60]]  | 82             | 67.2           | 2
    [:]                                                             | 0              | 0.0            | 0
    """)
void testNestedParameterizedTypes(
    Map<String, List<Integer>> studentGrades,
    int expectedHighestGrade,
    double expectedAverageGrade,
    int expectedPassCount
) {
    Students students = fromGradesMap(studentGrades);
    assertEquals(expectedHighestGrade, students.highestGrade());
    assertEquals(expectedAverageGrade, students.averageGrade(), 0.1);
    assertEquals(expectedPassCount, students.passCount());
}
```

## Value Conversion
TableTest will attempt to convert values to the type required by the test method parameter. This eliminates the need for manual conversion in your test method, keeping tests focused on invoking the system under test and asserting the results.

### Built-In Conversion
Out of the box, TableTest is able to convert single values to many of the standard types. For this it uses JUnit's built-in type converters. Please see the [JUnit documentation](https://junit.org/junit5/docs/current/user-guide/index.html#writing-tests-parameterized-tests-argument-conversion-implicit) for a list of supported types and the required format for each.

```java
@TableTest("""
    Number | Text | Date       | Class
    1      | abc  | 2025-01-20 | java.lang.Integer
    """)
void singleValues(short number, String text, LocalDate date, Class<?> type) {
    // test implementation
}
```

TableTest will also use this automatic conversion for single values appearing as elements in lists and sets, and for values in a map when the test method parameter is a parameterized type. Map keys remain String type and are not converted.

Collection parameters must be declared using the interface types `List`, `Set`, or `Map` (or a supertype like `Collection`). Concrete collection types such as `TreeSet`, `ArrayList`, or `LinkedHashMap` are rejected with an error, as converted collections implement only the interface. To receive a specific collection implementation, declare a [custom converter](#custom-conversion) producing it.

Automatic conversion for parameterized types works even for nested values:

```java
@TableTest("""
    Grades                                       | Highest Grade?
    [Alice: [95, 87, 92], Bob: [78, 85, 90]]     | 95
    [Charlie: [98, 89, 91], David: [45, 60, 70]] | 98
    """)
void testParameterizedTypes(Map<String, List<Integer>> grades, int expectedHighestGrade) {
    // test implementation
}
```


### Array Parameters

List syntax also converts to array parameter types. This works for object arrays, primitive arrays, nested arrays, and arrays of generic types:

```java
@TableTest("""
    Scenario   | Numbers   | Sum?
    Single     | [5]       | 5
    Multiple   | [1, 2, 3] | 6
    Empty      | []        | 0
    """)
void testIntArray(int[] numbers, int sum) {
    assertEquals(sum, Arrays.stream(numbers).sum());
}
```

Nested arrays and arrays of parameterized types are also supported:

```java
@TableTest("""
    Scenario | Grid             | Rows?
    2x2      | [[a, b], [c, d]] | 2
    1x3      | [[x, y, z]]      | 1
    """)
void testNestedArray(String[][] grid, int rows) {
    assertEquals(rows, grid.length);
}
```

In Kotlin, array types use `Array<T>` for object arrays and `IntArray`, `LongArray`, `DoubleArray` for primitives:

```kotlin
@TableTest("""
    Scenario | Numbers   | Sum?
    Single   | [5]       | 5
    Multiple | [1, 2, 3] | 6
    Empty    | []        | 0
    """)
fun testIntArray(numbers: IntArray, sum: Int) {
    assertEquals(sum, numbers.sum())
}
```

### Custom Conversion
Before falling back to built-in conversion, TableTest will look for a custom converter method present in either the test class, or in a class listed by a `@TypeConverterSources` annotation. Custom converter methods are tagged with the `@TypeConverter` annotation. If found, TableTest will use this method to convert the parsed value to the required test parameter type.

A custom converter method will be used when it:
1. Is annotated with `@TypeConverter`
2. Is defined as a `public static` method in a `public class`
3. Accepts exactly one parameter
4. Returns an object of the target parameter type
5. Is the only `@TypeConverter` method matching the above criteria in the class

A `@TypeConverter` method that does not meet requirements 2 and 3 is ignored. When the conversion then fails, the error names the method and says why.

There is no specific naming pattern for custom converter methods, any method fulfilling the requirements above will be considered.

The test gets the value that the converter returns, also when it is `null`. The built-in conversion does not take over, so a converter must handle every value of its type in the table.

For backwards compatibility, a method fulfilling requirements 2–4 but missing the `@TypeConverter` annotation can still be selected as a converter, with a deprecation warning. When both an annotated and one or more non-annotated methods match, the annotated method is selected. Non-annotated converter methods will not be supported in a future version.

Having selected a custom converter method with a return type matching the test parameter type, TableTest will consider if the value matches the parameter type of the converter method. If it doesn't, TableTest will recursively attempt to convert the value to match the parameter type using the same mechanism.

In the example below, the map with student grades is being passed to the test as a `StudentGrades` domain value using the `toStudentGrades` custom converter method:

```java
@TableTest("""
    Grades                                       | Highest Grade?
    [Alice: [95, 87, 92], Bob: [78, 85, 90]]     | 95
    [Charlie: [98, 89, 91], David: [45, 60, 70]] | 98
    """)
void testParameterizedTypes(StudentGrades grades, int expectedHighestGrade) {
    // test implementation
}

@TypeConverter
public static StudentGrades toStudentGrades(Map<String, List<Integer>> grades) {
    // conversion logic
}
```


### Custom Converter Sources
To enable reuse of custom converter methods across test classes, TableTest provides a class annotation `@TypeConverterSources` to list alternative classes to search for custom converter methods:

```java
@TypeConverterSources({ClassWithFCustomConverters.class, AnotherClassWithCustomConverters.class})
public class ExampleTest {
    //TableTest methods
}
```


### Custom Converters in Kotlin
For tests written in Kotlin, there are two locations to declare static `@TypeConverter` methods local to the test class:

1. In the companion object of a test class using [`@JvmStatic` annotation](https://kotlinlang.org/docs/java-to-kotlin-interop.html#static-methods) in addition to `@TypeConverter`.
2. At [package-level](https://kotlinlang.org/docs/java-to-kotlin-interop.html#package-level-functions) in the file containing the test class.

TableTest supports both locations in a single test class. 

Dedicated custom converter sources in Kotlin should be declared `object` with custom converter methods annotated with `@JvmStatic` and `@TypeConverter`:

```kotlin
object KotlinTypeConverterSource { 
    @JvmStatic
    @TypeConverter
    fun toStudentGrades(input: Map<String, List<Int>>): StudentGrades {
        // implementation
    }
}
```

Usage:

```kotlin
@TypeConverterSources(KotlinTypeConverterSource::class)
class ExampleTest {
    // TableTest methods
}
```

Alternatively, regular Kotlin classes with custom converter methods defined as `@JvmStatic` and `@TypeConverter` in a companion object can also be referenced as a custom converter source.


### Custom Converter Search Strategy in Java
TableTest uses the following strategy to search for custom converters in Java test classes:

1. Search current test class, including inherited methods
2. In case of a `@Nested` test class, search enclosing classes, starting with the direct outer class
3. Search classes listed in a `@TypeConverterSources` annotation on current test class in the order they are listed
4. In case of a `@Nested` test class, search classes listed by `@TypeConverterSources` of enclosing classes, starting with the direct outer class

TableTest will stop searching as soon as it finds a matching custom converter method and use this for the conversion.


### Custom Converter Search Strategy in Kotlin
Kotlin does not support inheritance of static, companion object methods. Also, a `@Nested` test class must be declared `inner class` and these are not allowed to have companion objects. Hence, test class custom converters must be either declared in the companion object of the outer class (with `@JvmStatic` in addition to `@TypeConverter`) or at package level in the same file as the test class .

So for Kotlin, the search strategy becomes as follows:

1. Search the current file (methods declared at package-level or in outer class companion object)
2. Search classes listed by a `@TypeConverterSources` annotation on current test class in the order they are listed
3. In case of a `@Nested` test class, search classes listed by `@TypeConverterSources` of enclosing classes, starting with direct outer

As for Java, TableTest will stop searching as soon as it finds a matching `@TypeConverter` method and use this for the conversion.


### Overriding Built-In Conversion
As TableTest will prefer using a custom converter over the built-in conversion, it is possible to override the built-in conversion of specific types. The example below demonstrates this, allowing conversion to LocalDate to understand certain custom constant values.

```java
@TableTest("""
    This Date  | Other Date | Is Before?
    today      | tomorrow   | true
    today      | yesterday  | false
    2024-02-29 | 2024-03-01 | true
    """)
void testIsBefore(LocalDate thisDate, LocalDate otherDate, boolean expectedIsBefore) {
  assertEquals(expectedIsBefore, thisDate.isBefore(otherDate));
}

@TypeConverter
public static LocalDate parseLocalDate(String input) {
    return switch (input) {
        case "yesterday" -> LocalDate.parse("2025-06-06");
        case "today" -> LocalDate.parse("2025-06-07");
        case "tomorrow" -> LocalDate.parse("2025-06-08");
        default -> LocalDate.parse(input);
    };
}
```

### Converting Values of Type Object
Where a test declares the type `Object` (`Any` in Kotlin), or no type, as in `List<?>`, a value is text, because text fits any such type. This is common for data of mixed types, such as `Map<String, Object>`. To give the values other types, write a custom converter that returns exactly `Object`:

```java
@TableTest("""
    Scenario     | Input                                 | Json?
    Empty map    | [:]                                   | '{}'
    Single entry | [name: Ada]                           | '{"name":"Ada"}'
    Mixed types  | [name: <null>, visits: 3, vip: <yes>] | '{"name":null,"visits":3,"vip":true}'
    """)
void writesJson(Map<String, Object> input, String json) {
    assertEquals(json, toJson(input));
}

@TypeConverter
public static Object toObject(String value) {
    return switch (value) {
        case "<null>" -> null;
        case "<yes>" -> true;
        default -> value.matches("\\d+") ? Integer.valueOf(value) : value;
    };
}
```

The converter gets each single value, also inside nested lists, sets and maps. The notation, such as `<null>`, is your own. Values of all other types keep their own conversion.

Use the real type where there is one. In Kotlin, declare `Map<String, Any?>` when a value can be `null`.


## Additional Features
TableTest contains a number of other useful features for expressing examples in a table format.

### Scenario Names
TableTest supports providing a descriptive name for each row that will be used as the test display name. This makes the tests easier to understand and failures easier to diagnose.

```java
@TableTest("""
    Scenario                              | Year | Is leap year?
    Years not divisible by 4              | 2001 | false
    Years divisible by 4                  | 2004 | true
    Years divisible by 100 but not by 400 | 2100 | false
    Years divisible by 400                | 2000 | true
    """)
public void testLeapYear(Year year, boolean expectedResult) {
    assertEquals(expectedResult, year.isLeap());
}
```

Optionally, the scenario column can also be included as a test parameter. It will then need a `@Scenario` annotation to be picked up as display name. If additional arguments are provided by [JUnit parameter resolvers](#parameters-provided-by-parameterresolvers) (TestInfo, TestReporter, etc.), declaring a parameter for the scenario name column is required.

```java
@TableTest("""
    Scenario                              | Year | Is leap year?
    Years not divisible by 4              | 2001 | false
    Years divisible by 4                  | 2004 | true
    Years divisible by 100 but not by 400 | 2100 | false
    Years divisible by 400                | 2000 | true
    """)
public void testLeapYear(@Scenario String scenario, Year year, boolean expectedResult) {
    assertEquals(expectedResult, year.isLeap(), "Failed for " + scenario);
}
```

### Null Values
Blank cells translate to `null` for all parameter types except primitives. For primitives, it will cause an exception as they cannot represent a `null` value.

A blank cell never reaches a [custom converter](#custom-conversion), so a converter cannot give it another value. To let a converter supply defaults, write an empty value: `[:]`, `[]` or `''`. An empty set `{}` works only for a parameter that takes a set; elsewhere it is an [empty value set](#value-sets), which fails. A blank is not allowed inside a list, set or map. For a `null` there, use [a converter that returns `Object`](#converting-values-of-type-object).

```java
@TableTest("""
    String | Integer | List | Map | Set
           |         |      |     |
    """)
void blankConvertsToNull(String string, Integer integer, List<?> list, Map<String, ?> map, Set<?> set) {
    assertNull(string);
    assertNull(integer);
    assertNull(list);
    assertNull(map);
    assertNull(set);
}
```

### Value Sets
TableTest supports using the set format to specify multiple examples of values that are applicable for the current scenario. This is a powerful feature that can be used to contract multiple rows that have identical expectations. 

When a value is a set (enclosed in curly braces) and the corresponding parameter isn't declared as a `Set` type, TableTest will create multiple test invocations for this row, one for each value in the set. A value set must hold at least one value — an empty set (`{}`) would generate no invocations for the row, so it fails with an error naming the column. Use a blank cell to pass null. 

In the example below, the test method will be invoked 12 times, three times for each row, once for each value in the set in column `Example years`.

```java
@TableTest("""
    Scenario                              | Example years      | Is leap year?
    Years not divisible by 4              | {2001, 2002, 2003} | false
    Years divisible by 4                  | {2004, 2008, 2012} | true
    Years divisible by 100 but not by 400 | {2100, 2200, 2300} | false
    Years divisible by 400                | {2000, 2400, 2800} | true
    """)
public void testLeapYear(Year year, boolean expectedResult) {
    assertEquals(expectedResult, year.isLeap(), "Year " + year);
}
```

Using scenario names in combination with value sets, the display name will be the scenario name plus a description of the actual value used from the set for this invocation. This makes it easier to pinpoint which values caused problems in case of test failures. 

Multiple values in the same row can be specified as value sets. TableTest will then perform a cartesian product, generating test invocations for all possible combinations of values. The example below will invoke the test method 6 times for each row, with each possible combination of the provided x and y values.

```java
@TableTest("""
    Scenario       | x         | y       | even sum?
    Even plus even | {2, 4, 6} | {8, 10} | true
    Odd plus even  | {1, 3, 5} | {6, 8}  | false
    """)
void testEvenOddSums(int x, int y, boolean expectedResult) {
    boolean isEvenSum = (x + y) % 2 == 0;
    assertEquals(expectedResult, isEvenSum);
}
```

Use value sets judiciously. The number of test cases grows multiplicatively with each additional set (two sets of size 10 generate 100 test invocations), which can significantly increase test execution time.

Sets are only expanded when the parameter type doesn't match `Set<?>`. When the parameter is declared as a set type, the entire set is passed as a single argument: 

```java
@TableTest("""
    Values       | Size?
    {1, 2, 3}    | 3
    {a, b, c, d} | 4
    {}           | 0
    """)
void testSetParameter(Set<String> values, int expectedSize) {
    assertEquals(expectedSize, values.size());
}
```

### Comments and Blank Lines
Lines starting with `//` (ignoring leading whitespace) are treated as comments and ignored. Comments allow adding explanations or temporarily disabling data rows.

Blank lines are also ignored and can be used to visually group related rows.

```java
@TableTest("""
    String         | Length?
    
    Hello world    | 11

    // The next row is currently disabled
    // "World, hello" | 12

    // Special characters must be quoted
    '|'            | 1
    '[:]'          | 3
    """)
void testComment(String string, int expectedLength) {
    assertEquals(expectedLength, string.length());
}
```

### Known Issues
A row can be right while the code is still wrong. To keep such a row in the table, put a `// @known-issue` comment on the line directly above it. The colon and the reason are optional.

```java
@TableTest("""
    Scenario         | Value | Rounded?
    Below the middle | 12    | 10
    // @known-issue: a five rounds down
    In the middle    | 15    | 20
    """)
void roundsToTheNearestTen(int value, int rounded) {
    assertEquals(rounded, Rounding.toTen(value));
}
```

The row still runs:

- While it fails, it does not fail the build. JUnit has no result for a known issue, so most tools show the row as skipped, with the reason.
- When it passes, the test fails and asks you to remove the marker.

In a row with a [value set](#value-sets), each value must fail. Move a value that passes to a row of its own.

Markers need `tabletest-parser` 1.4.0 or later, which `tabletest-junit` 1.3.0 brings. If a marked row that fails still fails the build, look for an older parser with `mvn dependency:tree`. Another dependency can bring one, such as `tabletest-reporter-junit` 1.7.0.

With a second source of test cases on the method, such as `@MethodSource`, put `@TableTest` first. A table with a marker below another source is an error.

A marker with no data row on the next line is an error. A row with a value that cannot be parsed or converted still fails, because the test cannot run. To turn off such a row, comment it out.

A failure that comes after the test method is not covered: one from `@AfterEach`, or one that AssertJ's `SoftAssertionsExtension` reports. Use `SoftAssertions.assertSoftly` in a marked row.

### Table in External File
As an alternative to specifying the table as a multi-line string in the annotation, you can load it from an external file using the `resource` attribute. The file is located as a resource relative to the test class and is typically stored in the test `resources` directory or one of its subdirectories.

A test has either a table in the annotation or a `resource`. With both, it fails.

By default, the file is assumed to use UTF-8 encoding. If your file uses a different encoding, specify it with the `encoding` attribute.

```java
@TableTest(resource = "/external.table")
void testExternalTable(int a, int b, int sum) {
    assertEquals(sum, a + b);
}

@TableTest(resource = "/custom-encoding.table", encoding = "ISO-8859-1")
void testExternalTableWithCustomEncoding(String string, int expectedLength) {
    assertEquals(expectedLength, string.length());
}
```


### Parameters Provided By ParameterResolvers
TableTest method parameters correspond to columns following a one-to-one correlation between table column index and method parameter index (scenario name column can be excluded). For TableTest methods to receive additional arguments provided by a ParameterResolver (TestInfo, TestReporter, etc.), these must be declared last. Also, if the table includes a scenario name column, this now needs an explicit parameter with `@Scenario` annotation:

```java
@TableTest("""
    Scenario | value | double?
    Zero     | 0     | 0
    Two      | 2     | 4
    """)
void testDoubleValue(@Scenario String scenario, int value, int expectedResult, TestInfo info) {
    assertEquals(expectedResult, 2 * value);
    assertNotNull(info);
}
```


### Escape Sequences
Escape sequence handling varies depending on the programming language used for the test. 

#### Java Text Blocks
When providing the table using text blocks in Java, all Java escape sequences like `\t`, `\"`, `\\`, `\uXXXX`, `\XXX`, etc. are processed by the Java compiler before handed to TableTest:

```java
@TableTest("""
    Scenario                                | Input      | Length?
    Tab character processed by compiler     | a\tb       | 3
    Quote marks processed by compiler       | Say \"hi\" | 8
    Backslash processed by compiler         | path\\file | 9
    Unicode character processed by compiler | \u0041B    | 2
    Octal character processed by compiler   | \101B      | 2
    """)
void testEscapeSequences(String input, int expectedLength) {
  assertEquals(expectedLength, input.length());
}
```

#### Java String Arrays
When providing the table as a string array, each element is a regular Java string literal.
Escape sequences are processed by the Java compiler, behaving identically to text blocks:

```java
@TableTest({
    "Scenario                                | Input      | Length?",
    "Tab character processed by compiler     | a\tb       | 3",
    "Quote marks processed by compiler       | Say \"hi\" | 8",
    "Backslash processed by compiler         | path\\file | 9"
})
void testEscapeSequences(String input, int expectedLength) {
    assertEquals(expectedLength, input.length());
}
```

#### Kotlin Raw Strings
Using Kotlin raw strings, escape sequences are **not** processed. They remain as literal backslash characters:

```kotlin
@TableTest(
    """
    Scenario                                    | Input      | Length?
    Tab character NOT processed by compiler     | a\tb       | 4
    Quote marks NOT processed by compiler       | Say \"hi\" | 10
    Backslash NOT processed by compiler         | path\\file | 10
    Unicode character NOT processed by compiler | \u0041B    | 7
    Octal character NOT processed by compiler   | \101B      | 5
    """)
fun testEscapeSequences(input: String, expectedLength: Int) {
    assertEquals(expectedLength, input.length)
}
```

#### External File 
Table files are read as raw text independent of the programming language, meaning escape sequences are **not** processed and remain literal.

#### Workarounds
If you need special characters in Kotlin or external Table files, you have three options:

1. Use actual characters instead of escape sequences
2. Use Kotlin regular strings for simple cases
3. Consider switching to Java for tests requiring complex escape sequences.


### Explicit Argument Conversion
In addition to implicitly called custom converter methods and built-in conversion, TableTest supports JUnit [explicit argument conversion](https://junit.org/junit5/docs/current/user-guide/index.html#writing-tests-parameterized-tests-argument-conversion-explicit). This can be used for explicit conversion to custom types.

As there is no parameter type information available in the ArgumentConverter interface, custom ArgumentConverters will receive the [parsed value](#value-conversion). In the example below, the value of the `source` parameter received by `PersonConverter.convert` will be of type `Map<String, String>`. However, since the `ArgumentConverter` interface specifies `source` parameter as type `Object`, the value needs to be inspected and processed using `instanceof`.

```java
@TableTest("""
        Person                 | AgeCategory?
        [name: Fred, age: 22]  | ADULT
        [name: Wilma, age: 19] | TEEN
        """)
void testExplicitConversion(
                @ConvertWith(PersonConverter.class) Person person,
                AgeCategory expectedAgeCategory
        ) {
  assertEquals(expectedAgeCategory, person.ageCategory());
}

record Person(String firstName, String lastName, int age) {
  AgeCategory ageCategory() {
    return AgeCategory.of(age);
  }
}

enum AgeCategory {
  CHILD, TEEN, ADULT;

  static AgeCategory of(int age) {
    if (age < 13) return AgeCategory.CHILD;
    if (age < 20) return AgeCategory.TEEN;
    return AgeCategory.ADULT;
  }
}

private static class PersonConverter implements ArgumentConverter {
  @Override
  public Object convert(Object source, ParameterContext context) throws ArgumentConversionException {
    if (source instanceof Map attributes) {
      return new Person(
              (String) attributes.getOrDefault("name", "Fred"),
              "Flintstone",
              Integer.parseInt((String) attributes.getOrDefault("age", "16"))
      );
    }
    throw new ArgumentConversionException("Cannot convert " + source.getClass().getSimpleName() + " to Person");
  }
}
```

### Row of a Test Case for Other Extensions
TableTest states the data row that each test case comes from, and how many test cases that row gives, so that another JUnit extension can read them. A reporting tool can then show the result of a row, also when a [value set](#value-sets) gives the row several test cases.

Both values are in the store of the test method, in the namespace `Namespace.create("org.tabletest")`:

| Key | Value |
|---|---|
| `row:` and the number of the invocation, such as `row:3` | An `Integer`: the position of the data row in its table, from 1 |
| `row-cases:` and the number of the invocation, such as `row-cases:3` | An `Integer`: the number of test cases that this row gives |

In a row with a value set of two numbers, each of its two test cases has the same `row` and a `row-cases` of 2. Two values that convert to one, such as `{0xF, 15}` for a number, are one test case.

```java
class RowLogger implements TestWatcher {

    @Override
    public void testFailed(ExtensionContext context, Throwable cause) {
        ExtensionContext method = context.getParent().orElseThrow();
        Integer row = method.getStore(Namespace.create("org.tabletest")).get("row:" + invocationNumberOf(context), Integer.class);
        ...
    }

    // JUnit gives the number as the end of the unique id: [test-template-invocation:#3]
    private static String invocationNumberOf(ExtensionContext context) {
        return UniqueId.parse(context.getUniqueId()).getLastSegment().getValue().substring(1);
    }
}
```

Read the store of the test method, which is the parent of the context of a test case. JUnit closes the store of a test case before it calls a `TestWatcher`.

A comment line and a blank line are no data rows. The names and the `Integer` are plain on purpose: an extension can run in another class loader, as with Quarkus, and no TableTest class is then shared.

A test case has no stated row, and both values are `null`, when:

- another source of test cases stands above `@TableTest`, such as `@MethodSource`, because its cases move the numbers. Put `@TableTest` first;
- its table comes from the deprecated `io.github.nchaugen.tabletest.junit.TableTest` annotation;
- `tabletest-junit` is older than 1.4.0.
