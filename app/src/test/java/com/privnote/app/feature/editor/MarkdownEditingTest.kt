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

    @Test
    fun insertBlockIntoEmptyDocument() {
        val field = TextFieldValue("", TextRange(0))
        val result = MarkdownEditing.insertBlock(field, "![a](attachments/id/a.png)")
        assertEquals("![a](attachments/id/a.png)", result.text)
        assertEquals(TextRange(result.text.length), result.selection)
    }

    @Test
    fun insertBlockSeparatesFromSurroundingText() {
        val field = TextFieldValue("beforeafter", TextRange(6))
        val result = MarkdownEditing.insertBlock(field, "![a](a.png)")
        assertEquals("before\n\n![a](a.png)\n\nafter", result.text)
        assertEquals(TextRange(6 + 2 + "![a](a.png)".length), result.selection)
    }

    @Test
    fun insertBlockKeepsExistingNewlines() {
        val field = TextFieldValue("line\n", TextRange(5))
        val result = MarkdownEditing.insertBlock(field, "![a](a.png)")
        assertEquals("line\n\n![a](a.png)", result.text)
    }

    @Test
    fun insertBlockPlacesCursorInsideBlock() {
        val block = "```\n\n```"
        val field = TextFieldValue("", TextRange(0))
        val result = MarkdownEditing.insertBlock(field, block, cursorInBlock = 4)
        assertEquals(block, result.text)
        assertEquals(TextRange(4), result.selection)
    }

    @Test
    fun insertTableSelectsFirstCellPlaceholder() {
        val field = TextFieldValue("intro", TextRange(5))
        val result = MarkdownEditing.insertTable(field)
        assertEquals("intro\n\n| 列1 | 列2 |\n| --- | --- |\n|  |  |", result.text)
        assertEquals("列1", result.text.substring(result.selection.min, result.selection.max))
    }

    @Test
    fun insertCodeBlockPlacesCursorBetweenFences() {
        val field = TextFieldValue("", TextRange(0))
        val result = MarkdownEditing.insertCodeBlock(field)
        assertEquals("```\n\n```", result.text)
        assertEquals(TextRange(4), result.selection)
    }
}
