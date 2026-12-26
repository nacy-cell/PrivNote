package com.privnote.app.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class NoteArchiveTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun zipOf(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, content) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test
    fun exportsAndReimportsNotesWithMetadata() {
        val source = FileNoteStore(File(temp.root, "source"))
        val archive = NoteArchive(source)
        val note = source.create(
            title = "周会纪要",
            body = "# 周会\n\n- [ ] 任务",
            folder = "工作",
            tags = listOf("会议", "待办"),
            pinned = true,
        )
        val bytes = archive.exportZip(listOf(note))

        val target = FileNoteStore(File(temp.root, "target"))
        val result = NoteArchive(target).import(bytes)
        assertEquals(1, result.imported)
        assertEquals(0, result.skipped)
        val imported = target.scan().single()
        assertEquals("周会纪要", imported.meta.title)
        assertEquals("工作", imported.meta.folder)
        assertEquals(listOf("会议", "待办"), imported.meta.tags)
        assertTrue(imported.meta.pinned)
        assertEquals("# 周会\n\n- [ ] 任务", imported.content)
    }

    @Test
    fun importsZipWithNestedFoldersAndSkipsUnsafeEntries() {
        val store = FileNoteStore(File(temp.root, "files"))
        val bytes = zipOf(
            "资料/读书笔记.md" to "# 读书笔记\n\n正文",
            "README.md" to "---\ntitle: 根目录标题\ntags: [导入]\n---\n\n内容",
            "../evil.md" to "evil",
            "__MACOSX/._junk.md" to "junk",
            "image.png" to "not markdown",
        )
        val result = NoteArchive(store).import(bytes, folder = "导入")
        assertEquals(2, result.imported)
        assertEquals(3, result.skipped)
        assertFalse(File(store.root, "evil.md").exists())
        val notes = store.scan().associateBy { it.meta.title }
        assertTrue(notes.containsKey("读书笔记"))
        assertEquals("导入/资料", notes.getValue("读书笔记").meta.folder)
        assertTrue(notes.containsKey("根目录标题"))
        assertEquals("导入", notes.getValue("根目录标题").meta.folder)
        assertEquals(listOf("导入"), notes.getValue("根目录标题").meta.tags)
        assertEquals(2, result.notes.map { it.meta.id }.distinct().size)
    }

    @Test
    fun importsPlainMarkdownText() {
        val store = FileNoteStore(File(temp.root, "files"))
        val result = NoteArchive(store).import("# 导入标题\n\n正文".toByteArray(Charsets.UTF_8))
        assertEquals(1, result.imported)
        val note = store.scan().single()
        assertEquals("导入标题", note.meta.title)
        assertEquals("导入标题\n\n正文", note.content.removePrefix("# "))
    }

    @Test
    fun blankInputIsSkipped() {
        val store = FileNoteStore(File(temp.root, "files"))
        val result = NoteArchive(store).import("   \n".toByteArray(Charsets.UTF_8))
        assertEquals(0, result.imported)
        assertEquals(1, result.skipped)
    }
}
