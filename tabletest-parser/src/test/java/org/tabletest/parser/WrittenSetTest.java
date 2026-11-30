package org.tabletest.parser;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertThrows;

class WrittenSetTest {

    @Test
    void shouldRejectANullElement() {
        assertThrows(NullPointerException.class, () -> new WrittenSet(Arrays.asList("a", null)));
    }
}
