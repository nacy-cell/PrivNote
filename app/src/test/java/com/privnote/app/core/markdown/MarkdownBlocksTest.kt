package com.privnote.app.core.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownBlocksTest {
    private val content = listOf(
        "# Title",
        "",
        "first paragraph",
        "line two",
        "",
        "- item a",
        "- item b",
        "",
        "```kotlin",
        "val x = 1",
        "```",
        "",
        "| A | B |",
        "| --- | --- |",
        "| 1 | 2 |",
        "",
    ).joinToString("\n")

    @Test
    fun splitsTopLevelBlocksWithRawSourceAndStartLines() {
        val blocks = MarkdownBlocks.split(content)
        assertEquals(5, blocks.size)
        assertEquals(listOf(0, 2, 5, 8, 12), blocks.map { it.startLine })
        assertEquals("# Title", blocks[0].raw)
        assertEquals("first paragraph\nline two", blocks[1].raw)
        assertEquals("- item a\n- item b", blocks[2].raw)
        assertEquals("```kotlin\nval x = 1\n```", blocks[3].raw)
        assertTrue(blocks[4].raw.startsWith("| A | B |"))
        assertTrue(blocks[4].raw.endsWith("| 1 | 2 |"))
        for (block in blocks) {
            assertEquals(block.raw, content.substring(block.start, block.end))
        }
    }

    @Test
    fun replaceBlockRewritesOnlyTargetBlock() {
        val blocks = MarkdownBlocks.split(content)
        val before = content.substring(0, blocks[1].start)
        val after = content.substring(blocks[1].end)
        val updated = MarkdownBlocks.replaceBlock(content, blocks[1], "changed")
        assertEquals(before + "changed" + after, updated)
        val resplit = MarkdownBlocks.split(updated)
        assertEquals("# Title", resplit[0].raw)
        assertEquals("changed", resplit[1].raw)
        assertEquals("- item a\n- item b", resplit[2].raw)
    }

    @Test
    fun emptyMarkdownHasNoBlocks() {
        assertTrue(MarkdownBlocks.split("").isEmpty())
        assertTrue(MarkdownBlocks.split("   ").isEmpty())
    }
}
