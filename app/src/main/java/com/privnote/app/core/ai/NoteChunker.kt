package com.privnote.app.core.ai

data class TextChunk(
    val headingPath: String,
    val startLine: Int,
    val endLine: Int,
    val text: String,
    val embedText: String,
)

object NoteChunker {
    private val headingPattern = Regex("^(#{1,6})\\s+(.+?)\\s*#*\\s*$")

    private data class Block(val text: String, val startLine: Int, val endLine: Int)

    private class Section(val headingPath: String) {
        val blocks = mutableListOf<Block>()
    }

    fun split(content: String, maxChars: Int = 360, overlapChars: Int = 50): List<TextChunk> {
        val lines = content.split('\n')
        val headings = arrayOfNulls<String>(7)
        val sections = mutableListOf<Section>()
        var current = Section("")
        sections.add(current)
        val paragraph = StringBuilder()
        var paragraphStart = -1
        var inFence = false

        fun flushParagraph(endLine: Int) {
            if (paragraph.isNotBlank()) {
                current.blocks.add(Block(paragraph.toString().trim(), paragraphStart, endLine))
            }
            paragraph.clear()
            paragraphStart = -1
        }

        fun currentPath(): String = (1..6).mapNotNull { headings[it] }.joinToString(" > ")

        for ((index, line) in lines.withIndex()) {
            val trimmed = line.trim()
            if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) inFence = !inFence
            if (!inFence) {
                val match = headingPattern.matchEntire(trimmed)
                if (match != null) {
                    flushParagraph(index - 1)
                    val level = match.groupValues[1].length
                    headings[level] = match.groupValues[2]
                    for (deeper in level + 1..6) headings[deeper] = null
                    current = Section(currentPath())
                    sections.add(current)
                    continue
                }
            }
            if (trimmed.isEmpty() && !inFence) {
                flushParagraph(index - 1)
                continue
            }
            if (paragraph.isEmpty()) paragraphStart = index
            if (paragraph.isNotEmpty()) paragraph.append('\n')
            paragraph.append(line)
        }
        flushParagraph(lines.size - 1)

        val chunks = mutableListOf<TextChunk>()
        for (section in sections) {
            val blocks = section.blocks.filter { it.text.isNotBlank() }
            if (blocks.isEmpty()) continue
            val buffer = StringBuilder()
            var startLine = blocks.first().startLine
            var endLine = blocks.first().endLine
            fun flush() {
                val text = buffer.toString().trim()
                if (text.isNotEmpty()) {
                    val embed = if (section.headingPath.isEmpty()) text else section.headingPath + "\n" + text
                    chunks.add(TextChunk(section.headingPath, startLine, endLine, text, embed))
                }
                buffer.clear()
            }
            for (block in blocks) {
                if (block.text.length > maxChars) {
                    if (buffer.isNotEmpty()) flush()
                    chunks.addAll(splitLongBlock(block, section.headingPath, maxChars, overlapChars))
                    continue
                }
                if (buffer.isNotEmpty() && buffer.length + 2 + block.text.length > maxChars) flush()
                if (buffer.isEmpty()) startLine = block.startLine else buffer.append("\n\n")
                buffer.append(block.text)
                endLine = block.endLine
            }
            if (buffer.isNotEmpty()) flush()
        }
        return chunks
    }

    private fun splitLongBlock(
        block: Block,
        headingPath: String,
        maxChars: Int,
        overlapChars: Int,
    ): List<TextChunk> {
        val text = block.text
        val result = mutableListOf<TextChunk>()
        var start = 0
        while (start < text.length) {
            val end = (start + maxChars).coerceAtMost(text.length)
            val piece = text.substring(start, end).trim()
            if (piece.isNotEmpty()) {
                val embed = if (headingPath.isEmpty()) piece else headingPath + "\n" + piece
                result.add(TextChunk(headingPath, block.startLine, block.endLine, piece, embed))
            }
            if (end >= text.length) break
            start = (end - overlapChars).coerceAtLeast(start + 1)
        }
        return result
    }
}
