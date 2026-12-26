package com.privnote.app.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteChunkerTest {
    @Test
    fun splitsByHeadingsAndBuildsHeadingPath() {
        val content = "# 工作\n\n第一段内容。\n\n## 会议\n\n第二段内容。"
        val chunks = NoteChunker.split(content)
        assertEquals(2, chunks.size)
        assertEquals("工作", chunks[0].headingPath)
        assertEquals("第一段内容。", chunks[0].text)
        assertEquals("工作 > 会议", chunks[1].headingPath)
        assertTrue(chunks[1].embedText.startsWith("工作 > 会议"))
        assertTrue(chunks[1].embedText.contains("第二段内容。"))
    }

    @Test
    fun ignoresHeadingsInsideCodeFence() {
        val content = "# 标题\n\n```bash\n# 这不是标题\necho hi\n```"
        val chunks = NoteChunker.split(content)
        assertEquals(1, chunks.size)
        assertEquals("标题", chunks[0].headingPath)
        assertTrue(chunks[0].text.contains("# 这不是标题"))
    }

    @Test
    fun mergesShortBlocksUpToMaxChars() {
        val content = "第一段。\n\n第二段。\n\n第三段。"
        val chunks = NoteChunker.split(content, maxChars = 20)
        assertEquals(1, chunks.size)
        assertTrue(chunks[0].text.contains("第一段。"))
        assertTrue(chunks[0].text.contains("第三段。"))
    }

    @Test
    fun splitsLongBlockWithOverlap() {
        val content = "字".repeat(100)
        val chunks = NoteChunker.split(content, maxChars = 40, overlapChars = 10)
        assertTrue(chunks.size >= 3)
        assertTrue(chunks.all { it.text.length <= 40 })
    }

    @Test
    fun emptyContentProducesNoChunks() {
        assertTrue(NoteChunker.split("").isEmpty())
        assertTrue(NoteChunker.split("   \n\n  ").isEmpty())
        assertTrue(NoteChunker.split("# 只有标题").isEmpty())
    }

    @Test
    fun tracksLineNumbers() {
        val content = "# 标题\n\n第一段\n第二行\n\n第二段"
        val chunks = NoteChunker.split(content)
        assertEquals(1, chunks.size)
        assertEquals(2, chunks[0].startLine)
        assertEquals(5, chunks[0].endLine)
    }
}
