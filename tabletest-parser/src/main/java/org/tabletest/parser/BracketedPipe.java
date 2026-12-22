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

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Finds an unquoted pipe between the opening and the closing bracket of a list, set or map, where
 * the pipe ends the cell before the collection is complete.
 */
final class BracketedPipe {

    private BracketedPipe() {
    }

    /**
     * @param text the text that did not parse, from the start of a cell
     * @return true if the text starts with a collection that has an unquoted pipe inside it
     */
    static boolean isIn(String text) {
        Deque<Character> open = new ArrayDeque<>();
        boolean hasPipe = false;
        char previous = 0;
        for (int i = 0; i < text.length(); i++) {
            char current = text.charAt(i);
            if (startsQuote(current, previous)) {
                int end = text.indexOf(current, i + 1);
                if (end < 0) return false;
                i = end;
            } else if (current == '[' || current == '{') {
                open.push(current);
            } else if (current == ']' || current == '}') {
                if (open.isEmpty() || open.pop() != (current == ']' ? '[' : '{')) return false;
            } else if (current == '|') {
                hasPipe = true;
            }
            if (open.isEmpty()) return hasPipe && i > 0;
            if (current > ' ') previous = current;
        }
        return false;
    }

    /** A quote inside an unquoted value, such as an apostrophe, is an ordinary character. */
    private static boolean startsQuote(char current, char previous) {
        return (current == '\'' || current == '"') && "[{,:".indexOf(previous) >= 0;
    }
}
