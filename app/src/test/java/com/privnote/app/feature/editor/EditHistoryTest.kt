package com.privnote.app.feature.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditHistoryTest {
    @Test
    fun undoAndRedoRestoreSnapshots() {
        val history = EditHistory()
        history.record("a", "ab", 0)
        history.record("ab", "abc", 5000)
        assertEquals("ab", history.undo("abc"))
        assertEquals("a", history.undo("ab"))
        assertNull(history.undo("a"))
        assertEquals("ab", history.redo("a"))
        assertEquals("abc", history.redo("ab"))
        assertNull(history.redo("abc"))
    }

    @Test
    fun typingBurstCoalescesIntoOneEntry() {
        val history = EditHistory()
        history.record("", "h", 0)
        history.record("h", "he", 100)
        history.record("he", "hel", 200)
        history.record("hel", "hell", 300)
        assertEquals("", history.undo("hell"))
        assertFalse(history.canUndo)
    }

    @Test
    fun pauseSplitsTypingIntoEntries() {
        val history = EditHistory()
        history.record("", "a", 0)
        history.record("a", "ab", 2000)
        assertEquals("a", history.undo("ab"))
        assertEquals("", history.undo("a"))
    }

    @Test
    fun multiCharEditStartsNewEntry() {
        val history = EditHistory()
        history.record("hello", "hello **x**", 0)
        history.record("hello **x**", "hello **xy**", 100)
        assertEquals("hello **x**", history.undo("hello **xy**"))
        assertEquals("hello", history.undo("hello **x**"))
    }

    @Test
    fun newEditClearsRedo() {
        val history = EditHistory()
        history.record("a", "ab", 0)
        assertEquals("a", history.undo("ab"))
        assertTrue(history.canRedo)
        history.record("a", "ac", 2000)
        assertFalse(history.canRedo)
    }

    @Test
    fun breakCoalescingSplitsConsecutiveTyping() {
        val history = EditHistory()
        history.record("", "a", 0)
        history.breakCoalescing()
        history.record("a", "ab", 100)
        assertEquals("a", history.undo("ab"))
        assertEquals("", history.undo("a"))
    }

    @Test
    fun historyRespectsMaxEntries() {
        val history = EditHistory(maxEntries = 2)
        history.record("a", "b", 0)
        history.record("b", "c", 5000)
        history.record("c", "d", 10000)
        assertEquals("c", history.undo("d"))
        assertEquals("b", history.undo("c"))
        assertNull(history.undo("b"))
    }
}
