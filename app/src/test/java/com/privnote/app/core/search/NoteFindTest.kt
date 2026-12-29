package com.privnote.app.core.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteFindTest {
    @Test
    fun findsMatchesCaseInsensitivelyWithLines() {
        val content = "Hello world\nsecond hello\n\nHELLO end"
        val matches = NoteFind.matches(content, "hello")
        assertEquals(3, matches.size)
        assertEquals(listOf(0, 1, 3), matches.map { it.line })
        assertEquals("Hello", content.substring(matches[0].start, matches[0].end))
        assertEquals("HELLO", content.substring(matches[2].start, matches[2].end))
    }

    @Test
    fun findsChineseSubstrings() {
        val content = "第一行\n这里提到机器学习，机器学习很有趣。"
        val matches = NoteFind.matches(content, "机器学习")
        assertEquals(2, matches.size)
        assertEquals(listOf(1, 1), matches.map { it.line })
        assertEquals("机器学习", content.substring(matches[0].start, matches[0].end))
    }

    @Test
    fun blankQueryOrNoMatchReturnsEmpty() {
        assertTrue(NoteFind.matches("abc", "").isEmpty())
        assertTrue(NoteFind.matches("abc", "   ").isEmpty())
        assertTrue(NoteFind.matches("abc", "xyz").isEmpty())
    }

    @Test
    fun matchesDoNotOverlap() {
        val matches = NoteFind.matches("aaaa", "aa")
        assertEquals(2, matches.size)
        assertEquals(0, matches[0].start)
        assertEquals(2, matches[1].start)
    }
}
