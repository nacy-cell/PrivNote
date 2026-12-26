package com.privnote.app.core.search

object SnippetBuilder {
    private val whitespace = Regex("\\s+")

    fun build(content: String, terms: List<String>, maxLength: Int = 90): String {
        val text = content.replace(whitespace, " ").trim()
        if (text.isEmpty()) return ""
        val lowerText = text.lowercase()
        val firstIndex = terms.mapNotNull { term ->
            if (term.isEmpty()) null else lowerText.indexOf(term.lowercase()).takeIf { it >= 0 }
        }.minOrNull()
        if (firstIndex == null) {
            return if (text.length <= maxLength) text else text.take(maxLength).trimEnd() + "…"
        }
        val rawStart = (firstIndex - maxLength / 3).coerceAtLeast(0)
        val end = (rawStart + maxLength).coerceAtMost(text.length)
        val start = if (end == text.length) (end - maxLength).coerceAtLeast(0) else rawStart
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < text.length) "…" else ""
        return prefix + text.substring(start, end) + suffix
    }
}
