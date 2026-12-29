package com.example.ytmp3

import org.junit.Assert.assertEquals
import org.junit.Test

class ChangelogTest {
    private fun names(vararg items: Pair<String, List<String>>) = Changelog.collapse(items.toList()).map { it.first }

    @Test fun writtenStableHidesItsDevVersions() {
        assertEquals(listOf("10.72.0", "10.71.0", "10.70.1"), names(
            "10.72.0" to listOf("🎉", "a", "b"), "10.71.2" to listOf("a"), "10.71.1" to listOf("b"),
            "10.71.0" to listOf("🎉"), "10.70.1" to listOf("c")))
    }

    @Test fun devOnlyIsKept() {
        assertEquals(listOf("10.71.2", "10.71.1"), names("10.71.2" to listOf("a", "x"), "10.71.1" to listOf("b")))
    }
}
