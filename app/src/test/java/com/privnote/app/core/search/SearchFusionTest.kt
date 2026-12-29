package com.privnote.app.core.search

import com.privnote.app.core.model.SearchResult
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchFusionTest {
    private fun result(
        id: String,
        updatedAt: Long = 0L,
        snippet: String = "snippet-$id",
        line: Int = -1,
        terms: List<String> = emptyList(),
    ) = SearchResult(
        id = id,
        title = "Title $id",
        folder = "",
        tags = emptyList(),
        updatedAt = updatedAt,
        snippet = snippet,
        highlightTerms = terms,
        titleMatched = false,
        matchedLine = line,
    )

    @Test
    fun returnsKeywordResultsWhenNoSemantic() {
        val keyword = listOf(result("a"), result("b"))
        assertEquals(listOf("a", "b"), SearchFusion.fuse(keyword, emptyList(), 10).map { it.id })
    }

    @Test
    fun returnsSemanticResultsWhenNoKeyword() {
        val semantic = listOf(result("c"), result("d"))
        assertEquals(listOf("c", "d"), SearchFusion.fuse(emptyList(), semantic, 10).map { it.id })
    }

    @Test
    fun fusesByReciprocalRank() {
        val keyword = listOf(result("a", snippet = "kA"), result("b", snippet = "kB", line = 3))
        val semantic = listOf(result("b", snippet = "sB", line = 9), result("c", snippet = "sC"))
        val fused = SearchFusion.fuse(keyword, semantic, 10)
        assertEquals(listOf("b", "a", "c"), fused.map { it.id })
        val b = fused.first { it.id == "b" }
        assertEquals("kB", b.snippet)
        assertEquals(3, b.matchedLine)
    }

    @Test
    fun mergeFallsBackToSemanticMatchedLine() {
        val keyword = listOf(result("a", snippet = "kA", line = -1))
        val semantic = listOf(result("a", snippet = "sA", line = 7))
        val fused = SearchFusion.fuse(keyword, semantic, 10).single()
        assertEquals("kA", fused.snippet)
        assertEquals(7, fused.matchedLine)
    }

    @Test
    fun respectsLimit() {
        val keyword = listOf(result("a"), result("b"), result("c"))
        assertEquals(2, SearchFusion.fuse(keyword, emptyList(), 2).size)
    }

    @Test
    fun emptyInputsReturnEmpty() {
        assertEquals(emptyList<SearchResult>(), SearchFusion.fuse(emptyList(), emptyList(), 10))
    }
}
