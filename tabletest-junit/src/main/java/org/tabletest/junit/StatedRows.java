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
import org.junit.jupiter.api.extension.ExtensionContext.Store;

/**
 * States the table row of a test case for other JUnit extensions, in the store of the test method.
 * <p>
 * The namespace, the keys and the type of the values are a contract with those extensions, and the
 * user guide has them. They are plain names and {@code Integer} values, because an extension can
 * run in another class loader and then has its own copy of each TableTest class.
 */
final class StatedRows {

    private static final Namespace NAMESPACE = Namespace.create("org.tabletest");
    private static final String ROW_KEY = "row:";
    private static final String CASES_OF_ROW_KEY = "row-cases:";

    private final Store store;

    private StatedRows(Store store) {
        this.store = store;
    }

    static StatedRows of(ExtensionContext methodContext) {
        return new StatedRows(methodContext.getStore(NAMESPACE));
    }

    /**
     * @param invocationNumber the number that JUnit gives the invocation of the test case, from 1
     * @param row              the position of the data row in its table, from 1
     * @param casesOfRow       the number of test cases that the row gives
     */
    void state(int invocationNumber, int row, int casesOfRow) {
        store.put(ROW_KEY + invocationNumber, row);
        store.put(CASES_OF_ROW_KEY + invocationNumber, casesOfRow);
    }
}
