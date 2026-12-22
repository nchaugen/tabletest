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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static java.util.Collections.emptyList;
import static java.util.Collections.unmodifiableList;
import static java.util.stream.Collectors.toList;

/**
 * Immutable representation of a table row with cell values.
 */
public class Row {
    private final List<Object> values;
    private final List<String> headers;
    private final KnownIssue knownIssue;

    public Row(List<Object> values, List<String> headers) {
        this(values, headers, null);
    }

    private Row(List<Object> values, List<String> headers, KnownIssue knownIssue) {
        this.values = unmodifiableList(new ArrayList<>(values));
        this.headers = unmodifiableList(new ArrayList<>(headers));
        this.knownIssue = knownIssue;
    }

    public Row(List<Object> values) {
        this(values, emptyList());
    }

    public List<Object> values() {
        return values;
    }

    public List<String> headers() {
        return headers;
    }

    /**
     * Returns the known issue that the line above this row states.
     *
     * @return the known issue, or empty when the row has no marker
     */
    public Optional<KnownIssue> knownIssue() {
        return Optional.ofNullable(knownIssue);
    }

    /**
     * Returns the number of values in this row.
     *
     * @return value count
     */
    public int valueCount() {
        return values.size();
    }

    /**
     * Conditionally removes the first value in the row returned.
     *
     * @param test boolean condition to test
     * @return new row with first value removed if test is false, otherwise this row is returned.
     */
    public Row skipFirstUnless(boolean test) {
        return test ? this : skipFirst();
    }

    /**
     * Conditionally removes the first value in the row returned.
     *
     * @param test boolean condition to test
     * @return new row with first value removed if test is true, otherwise this row is returned.
     */
    public Row skipFirstIf(boolean test) {
        return test ? skipFirst() : this;
    }

    private Row skipFirst() {
        return new Row(
            values.stream().skip(1).collect(toList()),
            headers.stream().skip(1).collect(toList()),
            knownIssue
        );
    }

    /**
     * Maps each value with its index to a new value.
     *
     * @param <T> result type
     * @param mapper function taking (index, value) and returning transformed value
     * @return stream of transformed values
     */
    public <T> Stream<T> mapIndexed(BiFunction<Integer, Object, T> mapper) {
        return IntStream.range(0, values.size())
            .mapToObj(i -> mapper.apply(i, values.get(i)));
    }

    /**
     * Gets value at specified index.
     *
     * @param index zero-based index
     * @return value
     * @throws IndexOutOfBoundsException if index is invalid
     */
    public Object value(int index) {
        return values.get(index);
    }

    public Row withHeaders(List<String> headers) {
        return new Row(values, headers, knownIssue);
    }

    Row withKnownIssue(Optional<KnownIssue> knownIssue) {
        return new Row(values, headers, knownIssue.orElse(null));
    }

    public String header(int index) {
        if (headers.isEmpty() || index < 0 || index >= headers.size()) {
            throw new IndexOutOfBoundsException("Invalid header index: " + index);
        }
        return headers.get(index);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof Row)) return false;
        Row other = (Row) obj;
        return values.equals(other.values)
            && headers.equals(other.headers)
            && Objects.equals(knownIssue, other.knownIssue);
    }

    @Override
    public int hashCode() {
        return Objects.hash(values, headers, knownIssue);
    }

    @Override
    public String toString() {
        return "Row[values=" + values + ", headers=" + headers + ", knownIssue=" + knownIssue + "]";
    }
}
