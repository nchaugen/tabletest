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

import org.junit.jupiter.params.provider.Arguments;
import org.tabletest.parser.KnownIssue;

import java.util.Optional;

/**
 * One invocation of a test method: the arguments it gets, and what its table row says of it.
 */
final class TestCase {

    private final Arguments arguments;
    private final int row;
    private final KnownIssue knownIssue;
    private final boolean sharesRow;

    /**
     * @param arguments  the arguments of the invocation
     * @param row        the position of the data row in its table, from 1
     * @param knownIssue the known issue that the row states, if any
     * @param sharesRow  whether the value sets of the row give more cases than this one
     */
    TestCase(Arguments arguments, int row, Optional<KnownIssue> knownIssue, boolean sharesRow) {
        this.arguments = arguments;
        this.row = row;
        this.knownIssue = knownIssue.orElse(null);
        this.sharesRow = sharesRow;
    }

    Arguments arguments() {
        return arguments;
    }

    int row() {
        return row;
    }

    Optional<KnownIssue> knownIssue() {
        return Optional.ofNullable(knownIssue);
    }

    boolean sharesRow() {
        return sharesRow;
    }
}
