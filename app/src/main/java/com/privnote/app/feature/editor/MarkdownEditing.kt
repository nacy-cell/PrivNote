package com.privnote.app.feature.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

object MarkdownEditing {
    fun wrap(field: TextFieldValue, prefix: String, suffix: String, placeholder: String): TextFieldValue {
        val text = field.text
        val start = field.selection.min
        val end = field.selection.max
        return if (start == end) {
            val inserted = prefix + placeholder + suffix
            val newText = text.replaceRange(start, end, inserted)
            TextFieldValue(newText, TextRange(start + prefix.length + placeholder.length))
        } else {
            val selected = text.substring(start, end)
            val newText = text.replaceRange(start, end, prefix + selected + suffix)
            TextFieldValue(newText, TextRange(start + prefix.length, start + prefix.length + selected.length))
        }
    }

    fun toggleLinePrefix(field: TextFieldValue, prefix: String): TextFieldValue {
        val text = field.text
        val selectionStart = field.selection.min
        val lineStart = if (selectionStart == 0) {
            0
        } else {
            val newline = text.lastIndexOf('\n', selectionStart - 1)
            if (newline < 0) 0 else newline + 1
        }
        val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
        val line = text.substring(lineStart, lineEnd)
        return if (line.startsWith(prefix)) {
            val newText = text.removeRange(lineStart, lineStart + prefix.length)
            val removedBeforeCursor = minOf(prefix.length, selectionStart - lineStart)
            TextFieldValue(newText, TextRange((selectionStart - removedBeforeCursor).coerceAtLeast(0)))
        } else {
            val newText = text.substring(0, lineStart) + prefix + text.substring(lineStart)
            TextFieldValue(newText, TextRange(selectionStart + prefix.length))
        }
    }

    fun insertBlock(field: TextFieldValue, block: String, cursorInBlock: Int = block.length): TextFieldValue {
        val text = field.text
        val start = field.selection.min.coerceIn(0, text.length)
        val end = field.selection.max.coerceIn(0, text.length)
        val before = text.substring(0, start)
        val after = text.substring(end)
        val leading = when {
            before.isEmpty() || before.endsWith("\n\n") -> ""
            before.endsWith("\n") -> "\n"
            else -> "\n\n"
        }
        val trailing = when {
            after.isEmpty() || after.startsWith("\n\n") -> ""
            after.startsWith("\n") -> "\n"
            else -> "\n\n"
        }
        val inserted = leading + block + trailing
        val cursor = start + leading.length + cursorInBlock.coerceIn(0, block.length)
        return TextFieldValue(before + inserted + after, TextRange(cursor))
    }

    fun insertTable(field: TextFieldValue): TextFieldValue {
        val table = "| 列1 | 列2 |\n| --- | --- |\n|  |  |"
        val result = insertBlock(field, table, cursorInBlock = 2)
        val start = result.selection.start
        return result.copy(selection = TextRange(start, start + 2))
    }

    fun insertCodeBlock(field: TextFieldValue): TextFieldValue {
        return insertBlock(field, "```\n\n```", cursorInBlock = 4)
    }
}
