package com.example.ytmp3

import org.junit.Assert.assertEquals
import org.junit.Test

class NewestOnlyTest {
    @Test fun dropsOldest() {
        val n = NewestOnly<String>(2)
        assertEquals(emptyList<String>(), n.push("a"))
        assertEquals(emptyList<String>(), n.push("b"))
        assertEquals(listOf("a"), n.push("c"))
    }

    @Test fun sameItemBecomesNewest() {
        val n = NewestOnly<String>(2)
        n.push("a"); n.push("b")
        // 読み込みは区切りごとに同じ曲を引くので、今の曲を追い出さない
        assertEquals(emptyList<String>(), n.push("a"))
        assertEquals(listOf("b"), n.push("c"))
    }
}
