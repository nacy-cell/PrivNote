package com.privnote.app.core.markdown

import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.task.list.items.TaskListItemMarker
import org.commonmark.node.BulletList
import org.commonmark.node.Heading
import org.commonmark.node.ListItem
import org.commonmark.node.Paragraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {
    @Test
    fun parsesHeadingsAndParagraphs() {
        val doc = MarkdownParser.parse("# 标题\n\n正文 **加粗** 与 `代码`")
        val children = doc.children()
        assertTrue(children[0] is Heading)
        assertEquals(1, (children[0] as Heading).level)
        assertTrue(children[1] is Paragraph)
    }

    @Test
    fun parsesTaskListItems() {
        val doc = MarkdownParser.parse("- [x] 已完成\n- [ ] 待办")
        val bullet = doc.children().filterIsInstance<BulletList>().single()
        val items = bullet.children().filterIsInstance<ListItem>()
        val firstMarker = items[0].firstChild as TaskListItemMarker
        val secondMarker = items[1].firstChild as TaskListItemMarker
        assertTrue(firstMarker.isChecked)
        assertEquals(false, secondMarker.isChecked)
    }

    @Test
    fun parsesGfmTables() {
        val doc = MarkdownParser.parse("| 列一 | 列二 |\n| --- | --- |\n| A | B |")
        assertTrue(doc.children().any { it is TableBlock })
    }

    @Test
    fun taskListItemsExposeSourceLineIndexes() {
        val doc = MarkdownParser.parse("- [x] 已完成\n- [ ] 待办")
        val items = doc.children().filterIsInstance<BulletList>().single()
            .children().filterIsInstance<ListItem>()
        assertEquals(0, items[0].sourceSpans.first().lineIndex)
        assertEquals(1, items[1].sourceSpans.first().lineIndex)
    }
}
