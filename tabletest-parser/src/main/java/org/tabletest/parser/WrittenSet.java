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
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A set as written in a cell: each element in the order written, with a repeated element kept.
 *
 * <p>{@link TableParser#parse(String, boolean)} returns a set in this form when it keeps quotes.
 * That mode is for a formatter, which must keep the author's text. Without kept quotes a set
 * is a {@link java.util.Set} that holds each value once.
 */
public final class WrittenSet {

    private final List<Object> elements;

    /**
     * Creates a set as written.
     *
     * @param elements the elements as written, in order
     * @throws NullPointerException if an element is null
     */
    public WrittenSet(List<?> elements) {
        if (elements.stream().anyMatch(Objects::isNull)) {
            throw new NullPointerException("A written set cannot hold a null element: " + elements);
        }
        this.elements = Collections.unmodifiableList(new ArrayList<>(elements));
    }

    /**
     * Returns the elements as written, in order, repeats included.
     *
     * @return an unmodifiable list of the elements
     */
    public List<Object> elements() {
        return elements;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof WrittenSet && elements.equals(((WrittenSet) other).elements);
    }

    @Override
    public int hashCode() {
        return Objects.hash(elements);
    }

    @Override
    public String toString() {
        return "WrittenSet" + elements;
    }
}
