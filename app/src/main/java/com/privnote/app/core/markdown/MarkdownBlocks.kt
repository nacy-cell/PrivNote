package com.privnote.app.core.markdown

data class MarkdownBlock(
    val start: Int,
    val end: Int,
    val startLine: Int,
    val raw: String,
)

object MarkdownBlocks {
    fun split(markdown: String): List<MarkdownBlock> {
        if (markdown.isEmpty()) return emptyList()
        val document = MarkdownParser.parse(markdown)
        val result = mutableListOf<MarkdownBlock>()
        for (node in document.children()) {
            val spans = node.sourceSpans
            if (spans.isEmpty()) continue
            val start = spans.minOf { it.inputIndex }.coerceIn(0, markdown.length)
            var end = spans.maxOf { it.inputIndex + it.length }.coerceIn(start, markdown.length)
            while (end > start && markdown[end - 1] == '\n') end--
            if (end <= start) continue
            result.add(
                MarkdownBlock(
                    start = start,
                    end = end,
                    startLine = spans.minOf { it.lineIndex },
                    raw = markdown.substring(start, end),
                ),
            )
        }
        return result
    }

    fun replaceBlock(base: String, block: MarkdownBlock, newRaw: String): String {
        if (block.start < 0 || block.end < block.start || block.end > base.length) return base
        return base.replaceRange(block.start, block.end, newRaw)
    }
}
