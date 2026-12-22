package org.tabletest.junit.converting.custom

import org.junit.jupiter.api.Assertions.assertEquals
import org.tabletest.junit.TableTest
import org.tabletest.junit.TypeConverter
import java.time.LocalDate

class KotlinObjectConverterTest {

    companion object {
        @JvmStatic
        @TypeConverter
        fun toAny(value: String): Any? = when (value) {
            "<null>" -> null
            "<today>" -> LocalDate.of(2025, 6, 7)
            else -> value
        }
    }

    @TableTest(
        """
        Any     | Map                           | List
        <today> | [name: Ada, left: [at: <null>]] | [x, <null>, <today>]
        """
    )
    fun converts_each_value_of_type_any(any: Any, map: Map<String, Any?>, list: List<Any?>) {
        val today = LocalDate.of(2025, 6, 7)
        assertEquals(today, any)
        assertEquals(mapOf("name" to "Ada", "left" to mapOf("at" to null)), map)
        assertEquals(listOf("x", null, today), list)
    }
}
