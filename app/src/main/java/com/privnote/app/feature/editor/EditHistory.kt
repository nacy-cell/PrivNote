package com.privnote.app.feature.editor

import kotlin.math.abs

class EditHistory(
    private val maxEntries: Int = 200,
    private val coalesceWindowMs: Long = 1000L,
) {
    private val undoStack = ArrayDeque<String>()
    private val redoStack = ArrayDeque<String>()
    private var lastEditAt = 0L
    private var lastEditPosition = -1
    private var lastEditSingleChar = false

    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    val canRedo: Boolean
        get() = redoStack.isNotEmpty()

    fun record(previous: String, current: String, now: Long) {
        if (previous == current) return
        val diff = diff(previous, current) ?: return
        redoStack.clear()
        val merge = diff.singleChar &&
            lastEditSingleChar &&
            now - lastEditAt <= coalesceWindowMs &&
            now >= lastEditAt &&
            abs(diff.position - lastEditPosition) <= 1
        if (!merge) {
            undoStack.addLast(previous)
            while (undoStack.size > maxEntries) undoStack.removeFirst()
        }
        lastEditAt = now
        lastEditSingleChar = diff.singleChar
        lastEditPosition = diff.position
    }

    fun breakCoalescing() {
        lastEditAt = 0L
        lastEditPosition = -1
        lastEditSingleChar = false
    }

    fun undo(current: String): String? {
        val previous = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(current)
        breakCoalescing()
        return previous
    }

    fun redo(current: String): String? {
        val next = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(current)
        while (undoStack.size > maxEntries) undoStack.removeFirst()
        breakCoalescing()
        return next
    }

    private data class Diff(val position: Int, val singleChar: Boolean)

    private fun diff(previous: String, current: String): Diff? {
        val limit = minOf(previous.length, current.length)
        var prefix = 0
        while (prefix < limit && previous[prefix] == current[prefix]) prefix++
        var suffix = 0
        while (suffix < limit - prefix &&
            previous[previous.length - 1 - suffix] == current[current.length - 1 - suffix]
        ) {
            suffix++
        }
        val removed = previous.length - prefix - suffix
        val inserted = current.length - prefix - suffix
        if (removed == 0 && inserted == 0) return null
        val singleChar = (removed == 0 && inserted == 1) || (removed == 1 && inserted == 0)
        return Diff(prefix, singleChar)
    }
}
