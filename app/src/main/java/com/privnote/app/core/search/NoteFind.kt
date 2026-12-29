package com.privnote.app.core.search

data class FindMatch(val start: Int, val end: Int, val line: Int)

object NoteFind {
    fun matches(content: String, query: String): List<FindMatch> {
        val term = query.trim()
        if (term.isEmpty()) return emptyList()
        val result = mutableListOf<FindMatch>()
        var index = content.indexOf(term, 0, ignoreCase = true)
        while (index >= 0) {
            result.add(FindMatch(index, index + term.length, lineOf(content, index)))
            index = content.indexOf(term, index + term.length, ignoreCase = true)
        }
        return result
    }

    private fun lineOf(content: String, index: Int): Int {
        var line = 0
        for (i in 0 until index.coerceAtMost(content.length)) {
            if (content[i] == '\n') line++
        }
        return line
    }
}
