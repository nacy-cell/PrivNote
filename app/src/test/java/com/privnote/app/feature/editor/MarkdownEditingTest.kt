package com.privnote.app.feature.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownEditingTest {
    @Test
    fun wrapInsertsPlaceholderAtCursor() {
        val field = TextFieldValue("hello world", TextRange(6))
        val result = MarkdownEditing.wrap(field, "**", "**", "加粗文字")
        assertEquals("hello **加粗文字**world", result.text)
        assertEquals(TextRange(6 + 2 + 4), result.selection)
    }

    @Test
    fun wrapWrapsSelectedText() {
        val field = TextFieldValue("hello world", TextRange(6, 11))
        val result = MarkdownEditing.wrap(field, "*", "*", "斜体")
        assertEquals("hello *world*", result.text)
        assertEquals(TextRange(7, 12), result.selection)
    }

    @Test
    fun toggleLinePrefixAddsAndRemoves() {
        val field = TextFieldValue("line one\nline two", TextRange(11))
        val added = MarkdownEditing.toggleLinePrefix(field, "- ")
        assertEquals("line one\n- line two", added.text)
        assertEquals(TextRange(13), added.selection)
        val removed = MarkdownEditing.toggleLinePrefix(added, "- ")
        assertEquals("line one\nline two", removed.text)
        assertEquals(TextRange(11), removed.selection)
    }

    @Test
    fun toggleLinePrefixWorksAtDocumentStart() {
        val field = TextFieldValue("title", TextRange(0))
        val result = MarkdownEditing.toggleLinePrefix(field, "## ")
        assertEquals("## title", result.text)
        assertEquals(TextRange(3), result.selection)
    }
}
