package com.privnote.app.core.search

import com.privnote.app.core.model.SearchResult

object SearchFusion {
    private const val RRF_K = 60.0

    fun fuse(
        keyword: List<SearchResult>,
        semantic: List<SearchResult>,
        limit: Int,
    ): List<SearchResult> {
        if (keyword.isEmpty() && semantic.isEmpty()) return emptyList()
        val scores = LinkedHashMap<String, Double>()
        val keywordById = keyword.associateBy { it.id }
        val semanticById = semantic.associateBy { it.id }
        keyword.forEachIndexed { rank, result ->
            scores[result.id] = (scores[result.id] ?: 0.0) + 1.0 / (RRF_K + rank + 1)
        }
        semantic.forEachIndexed { rank, result ->
            scores[result.id] = (scores[result.id] ?: 0.0) + 1.0 / (RRF_K + rank + 1)
        }
        return scores.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Double>> { it.value }
                    .thenByDescending { entry ->
                        (keywordById[entry.key] ?: semanticById[entry.key])?.updatedAt ?: 0L
                    },
            )
            .take(limit)
            .map { entry ->
                val keywordResult = keywordById[entry.key]
                val semanticResult = semanticById[entry.key]
                when {
                    keywordResult != null && semanticResult != null -> merge(keywordResult, semanticResult)
                    keywordResult != null -> keywordResult
                    else -> semanticResult!!
                }
            }
    }

    private fun merge(keyword: SearchResult, semantic: SearchResult): SearchResult {
        val useKeywordSnippet = keyword.snippet.isNotBlank()
        return keyword.copy(
            snippet = if (useKeywordSnippet) keyword.snippet else semantic.snippet,
            highlightTerms = if (useKeywordSnippet) keyword.highlightTerms else semantic.highlightTerms,
            matchedLine = if (keyword.matchedLine >= 0) keyword.matchedLine else semantic.matchedLine,
        )
    }
}
