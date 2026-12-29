package com.privnote.app.core.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeHighlighterTest {
    private fun highlighted(code: String, language: String?): List<Pair<String, CodeHighlighter.Kind>> =
        CodeHighlighter.highlight(code, language).map { code.substring(it.start, it.end) to it.kind }

    @Test
    fun highlightsKotlinTokens() {
        val code = "fun main() {\n    val n = 42\n    // note\n    println(\"hi\")\n}"
        val spans = highlighted(code, "kotlin")
        assertTrue(spans.contains("fun" to CodeHighlighter.Kind.Keyword))
        assertTrue(spans.contains("val" to CodeHighlighter.Kind.Keyword))
        assertTrue(spans.contains("42" to CodeHighlighter.Kind.Number))
        assertTrue(spans.contains("// note" to CodeHighlighter.Kind.Comment))
        assertTrue(spans.contains("\"hi\"" to CodeHighlighter.Kind.String))
    }

    @Test
    fun treatsHashCommentsOnlyForHashLanguages() {
        val python = "# comment\nx = 1"
        assertTrue(highlighted(python, "python").contains("# comment" to CodeHighlighter.Kind.Comment))
        val kotlin = "# not a comment"
        assertTrue(highlighted(kotlin, "kotlin").none { it.second == CodeHighlighter.Kind.Comment })
    }

    @Test
    fun ignoresCommentMarkersInsideStrings() {
        val code = "val url = \"https://example.com\" // real"
        val spans = highlighted(code, "kotlin")
        assertTrue(spans.contains("\"https://example.com\"" to CodeHighlighter.Kind.String))
        assertTrue(spans.contains("// real" to CodeHighlighter.Kind.Comment))
    }

    @Test
    fun supportsTripleQuotedAndBlockComments() {
        val python = "x = \"\"\"line1\nline2\"\"\""
        assertTrue(highlighted(python, "python").contains("\"\"\"line1\nline2\"\"\"" to CodeHighlighter.Kind.String))
        val html = "<!-- note --><b>1</b>"
        assertTrue(highlighted(html, "html").contains("<!-- note -->" to CodeHighlighter.Kind.Comment))
    }

    @Test
    fun sqlKeywordsAreCaseInsensitive() {
        val spans = highlighted("SELECT * FROM t", "sql")
        assertTrue(spans.contains("SELECT" to CodeHighlighter.Kind.Keyword))
        assertTrue(spans.contains("FROM" to CodeHighlighter.Kind.Keyword))
    }

    @Test
    fun unknownLanguageProducesNoSpans() {
        assertEquals(emptyList<CodeHighlighter.Span>(), CodeHighlighter.highlight("val x = 1", null))
        assertEquals(emptyList<CodeHighlighter.Span>(), CodeHighlighter.highlight("val x = 1", ""))
        assertEquals(emptyList<CodeHighlighter.Span>(), CodeHighlighter.highlight("val x = 1", "brainfuck"))
    }

    @Test
    fun handlesHexAndDecimalNumbers() {
        val spans = highlighted("val a = 0xFF; val b = 3.14e2f", "kotlin")
        assertTrue(spans.contains("0xFF" to CodeHighlighter.Kind.Number))
        assertTrue(spans.contains("3.14e2f" to CodeHighlighter.Kind.Number))
    }
}
