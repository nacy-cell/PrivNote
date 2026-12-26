package com.privnote.app.core.search

object SearchTokenizer {
    private val runPattern = Regex("[A-Za-z0-9_]+|[\\u3400-\\u4dbf\\u4e00-\\u9fff\\uf900-\\ufaff]+")

    fun isCjk(ch: Char): Boolean =
        ch in '\u3400'..'\u4dbf' || ch in '\u4e00'..'\u9fff' || ch in '\uf900'..'\ufaff'

    fun tokenize(text: String): String {
        val result = StringBuilder()
        for (match in runPattern.findAll(text.lowercase())) {
            val run = match.value
            if (isCjk(run.first())) {
                for (i in run.indices) {
                    result.append(run[i]).append(' ')
                    if (i + 1 < run.length) {
                        result.append(run[i]).append(run[i + 1]).append(' ')
                    }
                }
            } else {
                result.append(run).append(' ')
            }
        }
        return result.toString().trim()
    }

    fun matchQuery(raw: String): String? {
        val tokens = tokenize(raw).split(' ').filter { it.isNotBlank() }.distinct()
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" AND ") { "\"$it\"" }
    }
}
