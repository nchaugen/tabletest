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

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The statement that a data row fails because of a fault that is known, as the comment line
 * {@code // @known-issue: reason} above the row makes it.
 */
public final class KnownIssue {

    private static final Pattern MARKER =
        Pattern.compile("//[\\x00-\\x20]*@known-issue(?![^:\\x00-\\x20]):?(.*)", Pattern.DOTALL);

    private final String reason;

    private KnownIssue(String reason) {
        this.reason = reason;
    }

    /** The known issue that a line of a table states, or empty when the line is not a marker. */
    static Optional<KnownIssue> statedBy(String line) {
        Matcher marker = MARKER.matcher(line.trim());
        return marker.matches() ? Optional.of(new KnownIssue(marker.group(1).trim())) : Optional.empty();
    }

    /** Why the row fails, or empty when the marker does not say. */
    public Optional<String> reason() {
        return reason.isEmpty() ? Optional.empty() : Optional.of(reason);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof KnownIssue && reason.equals(((KnownIssue) other).reason);
    }

    @Override
    public int hashCode() {
        return Objects.hash(reason);
    }

    @Override
    public String toString() {
        return "KnownIssue[reason=" + reason + "]";
    }
}
