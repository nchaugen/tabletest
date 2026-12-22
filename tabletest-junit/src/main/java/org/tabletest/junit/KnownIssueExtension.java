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

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestExecutionExceptionHandler;
import org.opentest4j.AssertionFailedError;
import org.opentest4j.TestAbortedException;
import org.tabletest.parser.KnownIssue;

import java.util.Optional;

/**
 * Decides the result of a test case whose row is marked as a known issue: a failure does not fail
 * the run, and a pass does.
 * <p>
 * It handles the exception and does not intercept the invocation, because an outer interceptor that
 * runs the method itself, as Quarkus has, skips the interceptors inside it.
 */
class KnownIssueExtension implements TestExecutionExceptionHandler, AfterEachCallback {

    @Override
    public void handleTestExecutionException(ExtensionContext context, Throwable failure) throws Throwable {
        Optional<KnownIssue> knownIssue = TestCases.runningIn(context).flatMap(TestCase::knownIssue);
        if (!knownIssue.isPresent() || failure instanceof TestAbortedException) {
            throw failure;
        }
        throw new KnownIssueException(knownIssue.get(), failure);
    }

    /** Refuses a pass here and not after the test method, because a teardown can still fail the case. */
    @Override
    public void afterEach(ExtensionContext context) {
        if (context.getExecutionException().isPresent()) {
            return;
        }
        TestCases.runningIn(context)
            .filter(testCase -> testCase.knownIssue().isPresent())
            .ifPresent(testCase -> {
                throw new AssertionFailedError(unexpectedPass(testCase));
            });
    }

    private static String unexpectedPass(TestCase testCase) {
        String advice = testCase.sharesRow()
            ? "This case passes, but its row is marked @known-issue. "
                + "Remove the marker, or move the passing values to a row of their own"
            : "This row passes, so remove its @known-issue marker";
        return advice + testCase.knownIssue().flatMap(KnownIssue::reason).map(reason -> ": " + reason).orElse("");
    }
}
