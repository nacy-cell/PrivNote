package com.privnote.app.core.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class NoteHtmlExporterTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun rendersSelfContainedHtmlWithInlineStylesAndImages() {
        val store = FileNoteStore(File(temp.root, "files"))
        val note = store.create(
            title = "导出 <测试>",
            body = listOf(
                "# 标题",
                "",
                "**粗体** 和 ~~删除~~",
                "",
                "- [x] 完成",
                "- [ ] 待办",
                "",
                "| A | B |",
                "| --- | --- |",
                "| 1 | 2 |",
                "",
                "```kotlin",
                "val x = 1",
                "```",
                "",
                "![pic](pic.png)",
            ).joinToString("\n"),
            folder = "工作",
        )
        store.saveAttachment(note.meta.id, "pic.png", byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))
        val html = NoteHtmlExporter(store).render(note)
        assertTrue(html.contains("<!DOCTYPE html>"))
        assertTrue(html.contains("<title>导出 &lt;测试&gt;</title>"))
        assertTrue(html.contains("<h1>标题</h1>"))
        assertTrue(html.contains("<strong>粗体</strong>"))
        assertTrue(html.contains("<del>删除</del>"))
        assertTrue(html.contains("type=\"checkbox\""))
        assertTrue(html.contains("<table>"))
        assertTrue(html.contains("<pre><code class=\"language-kotlin\">"))
        assertTrue(html.contains("data:image/png;base64,"))
        assertTrue(html.contains("<style>"))
    }

    @Test
    fun escapesRawHtmlInNoteBody() {
        val store = FileNoteStore(File(temp.root, "files"))
        val note = store.create(title = "xss", body = "<script>alert(1)</script>\n\nhello")
        val html = NoteHtmlExporter(store).render(note)
        assertFalse(html.contains("<script>alert(1)</script>"))
        assertTrue(html.contains("&lt;script&gt;"))
    }

    @Test
    fun keepsExternalImageSourceUnchanged() {
        val store = FileNoteStore(File(temp.root, "files"))
        val note = store.create(title = "外链", body = "![x](https://example.com/a.png)")
        val html = NoteHtmlExporter(store).render(note)
        assertTrue(html.contains("https://example.com/a.png"))
    }
}
