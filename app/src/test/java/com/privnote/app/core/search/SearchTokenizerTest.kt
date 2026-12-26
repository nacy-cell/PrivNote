package com.privnote.app.core.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTokenizerTest {
    @Test
    fun tokenizesChineseBigramsAndUnigrams() {
        assertEquals("面 面试 试", SearchTokenizer.tokenize("面试"))
    }

    @Test
    fun tokenizesLatinWordsLowercase() {
        assertEquals("hello world_1", SearchTokenizer.tokenize("Hello, WORLD_1!"))
    }

    @Test
    fun tokenizesMixedText() {
        assertEquals("kotlin 笔 笔记 记", SearchTokenizer.tokenize("Kotlin笔记"))
    }

    @Test
    fun buildsAndMatchQuery() {
        val query = SearchTokenizer.matchQuery("面试 准备")
        assertEquals("\"面\" AND \"面试\" AND \"试\" AND \"准\" AND \"准备\" AND \"备\"", query)
    }

    @Test
    fun punctuationOnlyQueryReturnsNull() {
        assertNull(SearchTokenizer.matchQuery("！！？"))
    }

    @Test
    fun snippetFocusesOnFirstMatchingTerm() {
        val content = "第一段内容。\n\n" + "无关文字".repeat(40) + "这里提到了面试准备的细节安排。" + "结尾".repeat(40)
        val snippet = SnippetBuilder.build(content, listOf("面试"))
        assertTrue(snippet.contains("面试"))
        assertTrue(snippet.startsWith("…"))
        assertTrue(snippet.endsWith("…"))
        assertTrue(snippet.length <= 95)
    }

    @Test
    fun snippetReturnsShortTextAsIs() {
        assertEquals("短文本 内容", SnippetBuilder.build("短文本\n\n内容", listOf("不存在")))
        assertEquals("", SnippetBuilder.build("   \n ", listOf("x")))
    }
}
