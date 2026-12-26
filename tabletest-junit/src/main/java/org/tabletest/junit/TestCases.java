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
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Knows which table row each invocation of a test method comes from. The arguments provider adds
 * a case before JUnit runs it, and an extension finds it again by the number of the invocation.
 */
final class TestCases {

    private static final Namespace NAMESPACE = Namespace.create(TestCases.class);

    /** JUnit 5.11 gives an extension the invocation number only as the end of the unique id. */
    private static final Pattern INVOCATION = Pattern.compile("\\[test-template-invocation:#(\\d+)]$");

    private final List<TestCase> cases = new CopyOnWriteArrayList<>();
    private final StatedRows statedRows;

    private TestCases(StatedRows statedRows) {
        this.statedRows = statedRows;
    }

    /**
     * The cases of the test method that the context is for. A method with two tables, one of them
     * from the deprecated annotation, has the cases of both in one run, so they share the numbers.
     */
    static TestCases of(ExtensionContext methodContext) {
        return methodContext.getStore(NAMESPACE)
            .getOrComputeIfAbsent(
                TestCases.class, key -> new TestCases(StatedRows.of(methodContext)), TestCases.class
            );
    }

    synchronized void add(TestCase testCase) {
        cases.add(testCase);
    }

    /**
     * Adds a case whose number is known: no source of another kind gives cases before it. Other
     * extensions can then read its row.
     */
    synchronized void addWithStatedRow(TestCase testCase) {
        cases.add(testCase);
        statedRows.state(cases.size(), testCase.row(), testCase.casesOfRow());
    }

    /** The case that runs in an invocation context, or empty when it does not come from a table. */
    static Optional<TestCase> runningIn(ExtensionContext invocationContext) {
        Matcher invocation = INVOCATION.matcher(invocationContext.getUniqueId());
        TestCases testCases = invocationContext.getStore(NAMESPACE).get(TestCases.class, TestCases.class);
        return testCases != null && invocation.find()
            ? testCases.at(Integer.parseInt(invocation.group(1)))
            : Optional.empty();
    }

    private Optional<TestCase> at(int invocationNumber) {
        return invocationNumber <= cases.size() ? Optional.of(cases.get(invocationNumber - 1)) : Optional.empty();
    }
}
