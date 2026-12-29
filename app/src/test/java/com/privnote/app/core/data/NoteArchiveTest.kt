package com.privnote.app.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class NoteArchiveTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun zipOf(vararg entries: Pair<String, String>): ByteArray =
        zipOfBytes(*entries.map { it.first to it.second.toByteArray(Charsets.UTF_8) }.toTypedArray())

    private fun zipOfBytes(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, content) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun zipEntryNames(bytes: ByteArray): Set<String> {
        val names = mutableSetOf<String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                names.add(entry.name)
            }
        }
        return names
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
        assertEquals(2, result.skipped)
        assertEquals(1, result.assets)
        assertTrue(File(store.notesDir, "导入/image.png").isFile)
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

    @Test
    fun exportIncludesReferencedAttachmentsAndReimportRestoresThem() {
        val source = FileNoteStore(File(temp.root, "source"))
        val note = source.create(title = "图片笔记", body = "![pic](pic.png)", folder = "相册")
        val attachment = source.saveAttachment(note.meta.id, "pic.png", byteArrayOf(1, 2, 3))
        val bytes = NoteArchive(source).exportZip(listOf(note))
        val entries = zipEntryNames(bytes)
        assertTrue(entries.contains("相册/图片笔记.md"))
        assertTrue(entries.contains(attachment))
        val target = FileNoteStore(File(temp.root, "target"))
        val result = NoteArchive(target).import(bytes)
        assertEquals(1, result.created)
        assertEquals(1, result.assets)
        val imported = target.scan().single()
        assertEquals(note.meta.id, imported.meta.id)
        assertEquals("![pic](pic.png)", imported.content)
        assertTrue(File(target.attachmentsDir, "${note.meta.id}/pic.png").isFile)
    }

    @Test
    fun exportsRelativeImagesFromNotesFolders() {
        val source = FileNoteStore(File(temp.root, "source"))
        val note = source.create(title = "A", body = "![img](img/p.png)", folder = "工作")
        val image = File(source.notesDir, "工作/img/p.png")
        image.parentFile?.mkdirs()
        image.writeBytes(byteArrayOf(9, 8, 7))
        val bytes = NoteArchive(source).exportZip(listOf(note))
        val entries = zipEntryNames(bytes)
        assertTrue(entries.contains("工作/A.md"))
        assertTrue(entries.contains("工作/img/p.png"))
        val target = FileNoteStore(File(temp.root, "target"))
        val result = NoteArchive(target).import(bytes)
        assertEquals(1, result.created)
        assertEquals(1, result.assets)
        val imported = target.scan().single()
        assertEquals("工作", imported.meta.folder)
        assertTrue(File(target.notesDir, "工作/img/p.png").isFile)
        assertEquals("A", imported.meta.title)
    }

    @Test
    fun importsRelativeImagesPreservingLayout() {
        val store = FileNoteStore(File(temp.root, "files"))
        val bytes = zipOf(
            "工作/a.md" to "# 笔记 A\n\n![img](img/p.png)",
            "工作/img/p.png" to "fake-png",
        )
        val result = NoteArchive(store).import(bytes, folder = "导入")
        assertEquals(1, result.created)
        assertEquals(1, result.assets)
        assertEquals(0, result.skipped)
        val note = store.scan().single()
        assertEquals("导入/工作", note.meta.folder)
        assertTrue(File(store.notesDir, "导入/工作/img/p.png").isFile)
        val folders = store.listFolders()
        assertTrue(folders.contains("导入/工作"))
        assertFalse(folders.contains("导入/工作/img"))
    }

    @Test
    fun importsAttachmentEntriesFromZip() {
        val store = FileNoteStore(File(temp.root, "files"))
        val bytes = zipOf(
            "a.md" to "# Note\n\n![p](attachments/abc/p.png)",
            "attachments/abc/p.png" to "png-bytes",
        )
        val result = NoteArchive(store).import(bytes)
        assertEquals(1, result.created)
        assertEquals(1, result.assets)
        assertTrue(File(store.attachmentsDir, "abc/p.png").isFile)
    }

    @Test
    fun skipStrategyKeepsExistingNote() {
        val store = FileNoteStore(File(temp.root, "files"))
        val existing = store.create(title = "重复", body = "old", folder = "工作")
        val incoming = "---\ntitle: 重复\n---\n\nnew".toByteArray(Charsets.UTF_8)
        val result = NoteArchive(store).import(incoming, folder = "工作", conflict = ImportConflictStrategy.Skip)
        assertEquals(0, result.imported)
        assertEquals(1, result.skippedDuplicates)
        val note = store.scan().single()
        assertEquals(existing.meta.id, note.meta.id)
        assertEquals("old", note.content)
    }

    @Test
    fun overwriteStrategyReplacesExistingNote() {
        val store = FileNoteStore(File(temp.root, "files"))
        val existing = store.create(title = "重复", body = "old", folder = "工作")
        val incoming = "---\ntitle: 重复\ntags: [新]\npinned: true\n---\n\nnew".toByteArray(Charsets.UTF_8)
        val result = NoteArchive(store).import(incoming, folder = "工作", conflict = ImportConflictStrategy.Overwrite)
        assertEquals(0, result.created)
        assertEquals(1, result.updated)
        val note = store.scan().single()
        assertEquals(existing.meta.id, note.meta.id)
        assertEquals("new", note.content)
        assertEquals(listOf("新"), note.meta.tags)
        assertTrue(note.meta.pinned)
    }

    @Test
    fun overwriteMatchesByFrontMatterId() {
        val store = FileNoteStore(File(temp.root, "files"))
        val existing = store.create(title = "旧标题", body = "old", folder = "工作")
        val incoming = "---\nid: ${existing.meta.id}\ntitle: 新标题\n---\n\nnew".toByteArray(Charsets.UTF_8)
        val result = NoteArchive(store).import(incoming, folder = "归档", conflict = ImportConflictStrategy.Overwrite)
        assertEquals(1, result.updated)
        val note = store.scan().single()
        assertEquals(existing.meta.id, note.meta.id)
        assertEquals("新标题", note.meta.title)
        assertEquals("归档", note.meta.folder)
        assertEquals("new", note.content)
        assertFalse(File(store.notesDir, "工作/旧标题.md").exists())
    }

    @Test
    fun keepBothStrategyCreatesSecondNote() {
        val store = FileNoteStore(File(temp.root, "files"))
        val existing = store.create(title = "重复", body = "old", folder = "工作")
        val incoming = "---\ntitle: 重复\n---\n\nnew".toByteArray(Charsets.UTF_8)
        val result = NoteArchive(store).import(incoming, folder = "工作", conflict = ImportConflictStrategy.KeepBoth)
        assertEquals(1, result.created)
        assertEquals(0, result.skippedDuplicates)
        val notes = store.scan()
        assertEquals(2, notes.size)
        assertEquals("重复 2.md", notes.first { it.meta.id != existing.meta.id }.meta.fileName)
        assertEquals("old", notes.first { it.meta.id == existing.meta.id }.content)
    }

    @Test
    fun importPreservesFrontMatterIdWhenFree() {
        val store = FileNoteStore(File(temp.root, "files"))
        val incoming = "---\nid: custom-id-1\ntitle: 带ID\n---\n\nbody".toByteArray(Charsets.UTF_8)
        val result = NoteArchive(store).import(incoming)
        assertEquals(1, result.created)
        assertEquals("custom-id-1", store.scan().single().meta.id)
    }
}
