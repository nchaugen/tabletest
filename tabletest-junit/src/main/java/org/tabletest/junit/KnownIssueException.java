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

import org.opentest4j.TestAbortedException;
import org.tabletest.parser.KnownIssue;

/**
 * The failure of a test case whose row is marked as a known issue. JUnit reports the case as
 * aborted, which most tools show as skipped.
 * <p>
 * The message is the reason that the marker gives, or the message of the failure when it gives
 * none. The cause is the failure.
 */
public final class KnownIssueException extends TestAbortedException {

    KnownIssueException(KnownIssue knownIssue, Throwable failure) {
        super(knownIssue.reason().orElseGet(() -> messageOf(failure)), failure);
    }

    private static String messageOf(Throwable failure) {
        return failure.getMessage() == null ? failure.toString() : failure.getMessage();
    }
}
