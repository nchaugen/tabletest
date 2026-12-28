# TableTest Changelog

## [Unreleased]
### Added
- Another JUnit extension can read which data row a test case comes from, and how many test cases the row gives, so a reporting tool can show the result of each row. See [Row of a Test Case for Other Extensions](https://github.com/nchaugen/tabletest/blob/main/USERGUIDE.md#row-of-a-test-case-for-other-extensions)
### Changed
- **Breaking:** A `@TableTest` with both an inline table and a `resource` now fails. Before, only the file ran, without a warning. Remove the one that you do not need
- When a conversion fails and the class has a `@TypeConverter` method that TableTest ignores, the error now names the method and says why, such as *the method is not static*
### Fixed
- A type converter that throws when it gets `null` from another converter now fails with an error that names it, instead of a `NullPointerException` from TableTest
### Documented
- An empty set `{}` never reaches a type converter for a parameter that does not take a set. The user guide said that it does

## [1.3.0] - 2026-12-22
### Added
- Mark a row as a known issue with a `// @known-issue: reason` comment on the line above it. The row does not fail the build while it fails, and fails the test when it passes. See [Known Issues](https://github.com/nchaugen/tabletest/blob/main/USERGUIDE.md#known-issues)
### Changed
- The parse error for an unquoted `|` inside a list, set or map now names the pipe and says to quote the value
### Fixed
- A `@TypeConverter` method that returns `Object` now converts the values of `Object` parameters, also inside collections such as `Map<String, Object>`. Before, it was ignored. See [Converting Values of Type Object](https://github.com/nchaugen/tabletest/blob/main/USERGUIDE.md#converting-values-of-type-object)
- When a `@TypeConverter` method returns `null`, the test now gets `null`. Before, the built-in conversion took over. If your converter relied on that, parse the value in the converter
- A set in the column of a `Collection` parameter, such as `Collection<String>`, now reaches the test as one set. Before, the conversion failed

## [1.2.3] - 2026-12-08
### Changed
- Uses tabletest-parser 1.3.0 (was 1.2.1), which brings the control-character fix below
### Fixed
- Control characters such as vertical tab now count as whitespace everywhere, not only when trimming a value: a comment line can be indented with one, and one before or after a quoted value or a list no longer turns the cell into text or a parse error
- A missing `@TableTest(resource = ...)` file now fails with a `TableTestException` naming the file and where it was searched, instead of a raw `NullPointerException`
### Documented
- The iteration order of a `List`, `Set`, or `Map` parameter is the order written in the cell — stated in USERGUIDE.md and published as a specification rule

## [1.2.2] - 2026-07-18
### Changed
- When both a `@TypeConverter`-annotated method and non-annotated candidates match a target type, the annotated method is now selected instead of failing with "multiple type converters found"
- Collection parameters must be declared using the interface types `List`, `Set`, or `Map`; concrete types like `TreeSet` or `ArrayList` now fail with a clear error instead of expanding value sets into scalars or failing obscurely at test invocation (custom converters can still produce concrete collection types)
- Duplicate map keys (e.g. `[a: 1, a: 2]`) now fail with a parse error naming the key, instead of silently keeping the last value; quoted and unquoted spellings of the same key count as duplicates
### Fixed
- An empty value set (`{}`) for an expandable parameter now fails with an error naming the column, instead of silently generating zero test invocations for the row
- Very long cell values and comment lines (roughly 15k characters and up) no longer crash parsing with `StackOverflowError`
- A blank header cell now fails with a parse error naming the column, instead of a `NullPointerException`
- A table input that is empty or holds only blank lines and comments now fails with `TableTestParseException` instead of `IllegalArgumentException`
- Table rows with missing or extra cells now fail with an error naming the offending row, instead of silently shifting values to the wrong parameters or misreading the first cell as a scenario name
- Type converter cycles (e.g. a public static method in the test class taking and returning the same type) now fail with a clear error instead of crashing the test with `StackOverflowError`
- The `@TypeConverter` deprecation warning is only emitted for methods actually selected as converters, once per method, instead of for every public static single-parameter method (including `main`) on every conversion
- Cyclic meta-annotations on a parameter no longer crash `@ConvertWith` detection with `StackOverflowError`
- Conversion failure messages now separate the searched converter locations with commas; also fixed a typo in the parameter-count error message

## [1.2.1] - 2026-03-12
### Added
- Quoted map keys: map keys can now be single or double quoted, enabling keys containing whitespace, colons, commas, brackets, and other special characters (e.g. `["key with spaces": value]`)

## [1.2.0] - 2026-03-10
### Added
- Array parameter support: list syntax `[a, b, c]` now converts to array types, e.g. `String[]`, `int[]`, `Map<K,V>[]`, nested arrays. Thanks to @AlexeyKuznetsov-DD for the contribution!

## [1.1.0] - 2026-03-08
### Changed
- Minimum Java version lowered from 21 to 8
- `@TableTest` value parameter accepts a string array to support Java versions without text blocks
### Added
- Java 8 compatibility tests in CI
### Upgrading from 1.0.0
This release is **source compatible** but **binary incompatible** with 1.0.0.

- **A clean rebuild is required**: run `mvn clean test` or `gradle clean test` after upgrading
- Upgrading without a clean rebuild (e.g. `mvn test` alone) will fail with `AnnotationTypeMismatchException`
- Recompiling without cleaning (e.g. `mvn compile test`) is also insufficient — Maven's incremental compiler does not detect annotation return type changes
- **Kotlin projects are not affected**: the Kotlin incremental compiler handles the annotation change automatically

## [1.0.0] - 2026-02-15
### Changed
- BREAKING CHANGE: Artefacts now published to Maven Central with group id `org.tabletest`
- BREAKING CHANGE: TableTest annotations moved to package `org.tabletest.junit`. Please update imports.
- BREAKING CHANGE: `@FactorySources` annotation replaced with `@TypeConverterSources` in new package
- Old annotations in package `io.github.nchaugen.tabletest.junit` now deprecated (still works but will be removed in a future release)
### Added
- `@TypeConverter` annotation for tagging custom converter methods (formerly refered to as "factory methods")

## [0.5.8] - 2025-12-15
### Fixed
- Sets retain order through conversion
- Restored compatibility for JUnit 5.11-5.12
### Removed
- Reporting functionality moved to [TableTest-Reporter](https://github.com/nchaugen/tabletest-reporter)

## [0.5.7] - 2025-12-09
### Fixed
- Reverted accidental usage of JUnit MediaType moved in JUnit 5.14 to restore compatibility with JUnit 5.12 upwards

## [0.5.6] - 2025-12-09
### Added
- Publishing to YAML format by default
- Role `scenario` added to cells in report scenario column
- Role `expectation` added to cells in report columns where header name ends in `?`
- Using `@DisplayName` as test and table title in reports
- Added `@Description` annotation for test and table descriptions in reports
### Fixed
- Preventing table values from being misinterpreted as markup when rendered to AsciiDoc
- Including explicit whitespace in reports

## [0.5.5] - 2025-11-12
### Added
- Configurable styling of lists and sets in AsciiDoc format
### Fixed
- Detects `@ConvertWith` parameter annotation when used in custom composed annotations
- Published AsciiDoc files now uses `.adoc` extension instead of `.asciidoc`
- Corrected AsciiDoc rendering of collections containing an empty collection

## [0.5.4] - 2025-11-03
### Added
- Configurable publishing of tables to TableTest, Markdown and AsciiDoc formats
### Changed
- Set and maps conserve insertion order
- Improved error message for table parse failures

## [0.5.3] - 2025-10-26
### Added
- Unsuccessful parsing of table fails the test with TableTestParseException pointing to the problematic section

## [0.5.2] - 2025-09-14
### Changed
- Empty quoted values no longer convert to `null` for non-string types
### Fixed
- Support for factory methods returning primitive type

## [0.5.1] - 2025-08-20
### Added
- Inherited factory methods are now found and used (for Java-based tests, inheritance of static methods not supported in Kotlin) 
- Compatibility tests for build systems (Maven, Gradle) and frameworks (JUnit, Quarkus, SpringBoot)
### Changed
- Easier install as dependent JUnit modules are no longer packaged with TableTest distribution
- TableTestException now of type ParameterResolutionException
- Improved user guide on value conversion topic

## [0.5.0] - 2025-06-21
### Added
- Descriptive error messages
- Allow test method parameters provided by ParameterResolvers (TestInfo, TestReporter, etc.)
- Unique test invocation display names when using value sets
- Explicit scenario name column with `@Scenario` annotated parameter can be in any position
### Changed
- Bumped JUnit dependency to 5.13.1
- More concise README.md, moved details to USERGUIDE.md


## [0.4.0] - 2025-06-10
### Added
- TableTest will search classes listed in new annotation `@FactorySources` for factory methods
- For `@Nested` test classes, TableTest will search enclosing test classes for factory methods 
- Blank cell converts to `null` also for String types
### Fixed
- Explicit leading and trailing whitespace in a quoted string is no longer removed
- More robust analysis of parameterized target types


## [0.3.1] - 2025-06-03
### Added
- Searching Kotlin test file for top-level converter functions
### Fixed
- Collection types passed to tests are no longer mutable
- An empty value set will translate to `null` to avoid row to be unintentionally ignored


## [0.3.0] - 2025-06-01
### Added
- Blank cells and empty quoted values convert to `null` for non-String types
- Support for custom type conversion methods in test class


## [0.2.1] - 2025-05-25
### Added
- Compatibility with JUnit Jupiter versions 5.11.0 and higher


## [0.2.0] - 2025-05-22
### Added
- Support for the first column being a scenario name
- Support for set values in tables
- Support for expanding set values to one test per value
- Support for loading table from external file


## [0.1.0] - 2025-05-11
### Added
- `@TableTest` annotation to declare parameterized test with multiline string input in TableTest Format
- Automatic conversion of column values to method parameter types
- Table parser for multiline strings with pipe-separated columns
- Header row for descriptive column names
- Support for simple values (quoted, unquoted)
- Support for lists with comma-separated elements
- Support for maps with key-value pairs
- Support for nested collections (lists of maps, maps of lists)
- Comment support with // prefix for documentation
- Empty line support for better formatting
