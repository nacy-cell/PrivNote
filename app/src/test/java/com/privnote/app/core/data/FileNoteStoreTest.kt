package com.privnote.app.core.data

import com.privnote.app.core.model.Note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileNoteStoreTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun store() = FileNoteStore(File(temp.root, "files"))

    @Test
    fun createWritesMarkdownWithFrontMatter() {
        val store = store()
        val note = store.create(
            title = "周会纪要",
            body = "# 周会\n\n- [ ] 任务",
            folder = "工作/会议",
            tags = listOf("工作"),
            now = 1_700_000_000_000L,
        )
        val file = File(store.notesDir, "工作/会议/周会纪要.md")
        assertTrue(file.isFile)
        val raw = file.readText()
        assertTrue(raw.contains("id: ${note.meta.id}"))
        assertTrue(raw.contains("tags: [工作]"))
        assertTrue(raw.contains("# 周会"))
        val scanned = store.scan().single()
        assertEquals(note.meta.id, scanned.meta.id)
        assertEquals("周会纪要", scanned.meta.title)
        assertEquals("工作/会议", scanned.meta.folder)
        assertEquals("周会\n\n- [ ] 任务", scanned.content.replace("# ", ""))
        assertEquals(1_700_000_000_000L, scanned.meta.createdAt)
    }

    @Test
    fun createsUniqueFileNames() {
        val store = store()
        val first = store.create(title = "笔记", body = "one")
        val second = store.create(title = "笔记", body = "two")
        assertEquals("笔记.md", first.meta.fileName)
        assertEquals("笔记 2.md", second.meta.fileName)
        assertEquals(2, store.scan().size)
    }

    @Test
    fun saveUpdatesContentAndMetadata() {
        val store = store()
        val created = store.create(title = "测试", body = "初始", now = 1_700_000_000_000L)
        val saved = store.save(created.copy(content = "# 新标题\n\n更新后的内容"), now = 1_700_000_060_000L)
        val reread = store.read(saved.meta.relPath)!!
        assertEquals("# 新标题\n\n更新后的内容", reread.content)
        assertTrue(reread.meta.excerpt.contains("更新后的内容"))
        assertEquals(1_700_000_060_000L, reread.meta.updatedAt)
        assertEquals(saved.meta.id, reread.meta.id)
    }

    @Test
    fun relocateMovesFolderAndRenamesFile() {
        val store = store()
        val note = store.create(title = "A", body = "content", now = 1_700_000_000_000L)
        val moved = store.relocate(note, newFolder = "工作/子目录", newTitle = "B", now = 1_700_000_100_000L)
        assertEquals("工作/子目录", moved.meta.folder)
        assertEquals("B.md", moved.meta.fileName)
        assertFalse(File(store.notesDir, "A.md").exists())
        assertTrue(File(store.notesDir, "工作/子目录/B.md").isFile)
        val scanned = store.scan().single()
        assertEquals("B", scanned.meta.title)
        assertEquals("content", scanned.content)
    }

    @Test
    fun relocateToSamePlaceKeepsFileName() {
        val store = store()
        val note = store.create(title = "A", body = "content")
        val saved = store.relocate(note, newFolder = "", newTitle = "A")
        assertEquals("A.md", saved.meta.fileName)
        assertEquals(1, store.scan().size)
    }

    @Test
    fun relocateAvoidsNameCollisionInTargetFolder() {
        val store = store()
        val first = store.create(title = "B", body = "existing")
        val second = store.create(title = "A", body = "moving")
        val moved = store.relocate(second, newFolder = "", newTitle = "B")
        assertEquals("B 2.md", moved.meta.fileName)
        assertEquals(2, store.scan().size)
        assertEquals(first.meta.id, store.scan().first { it.meta.fileName == "B.md" }.meta.id)
    }

    @Test
    fun relocateKeepsCollisionSuffixWhenTitleUnchanged() {
        val store = store()
        store.create(title = "笔记", body = "one")
        val second = store.create(title = "笔记", body = "two")
        assertEquals("笔记 2.md", second.meta.fileName)
        val saved = store.relocate(second.copy(content = "updated"), newFolder = "", newTitle = "笔记")
        assertEquals("笔记 2.md", saved.meta.fileName)
        assertTrue(File(store.notesDir, "笔记 2.md").isFile)
        assertFalse(File(store.notesDir, "笔记 3.md").exists())
        assertEquals("updated", store.read(saved.meta.relPath)!!.content)
        assertEquals(2, store.scan().size)
    }

    @Test
    fun relocateRenamesWhenTitleChanges() {
        val store = store()
        val first = store.create(title = "笔记", body = "one")
        store.create(title = "笔记", body = "two")
        val renamed = store.relocate(first.copy(content = "changed"), newFolder = "", newTitle = "会议")
        assertEquals("会议.md", renamed.meta.fileName)
        assertTrue(File(store.notesDir, "会议.md").isFile)
        assertFalse(File(store.notesDir, "笔记.md").exists())
    }

    @Test
    fun relocateMovesNoteIntoFolderKeepingItsFileName() {
        val store = store()
        val note = store.create(title = "A", body = "root")
        val moved = store.relocate(note, newFolder = "工作", newTitle = "A")
        assertEquals("工作", moved.meta.folder)
        assertEquals("A.md", moved.meta.fileName)
        assertTrue(File(store.notesDir, "工作/A.md").isFile)
        store.create(title = "A", body = "in folder", folder = "工作")
        val another = store.create(title = "A", body = "second root")
        val movedAgain = store.relocate(another, newFolder = "工作", newTitle = "A")
        assertEquals("A 3.md", movedAgain.meta.fileName)
    }

    @Test
    fun trashRestoreAndDelete() {
        val store = store()
        val note = store.create(title = "回收测试", body = "内容", folder = "资料", tags = listOf("t"))
        val trashed = store.trash(note, now = 1_700_000_200_000L)
        assertTrue(store.scan().isEmpty())
        val trashList = store.listTrash()
        assertEquals(1, trashList.size)
        assertEquals("资料", trashList.single().folder)
        assertEquals("回收测试", trashList.single().title)
        assertEquals(trashed.trashPath, trashList.single().trashPath)
        val restored = store.restore(trashed.trashPath, now = 1_700_000_300_000L)!!
        assertEquals("内容", restored.content)
        assertEquals("资料", restored.meta.folder)
        assertEquals(listOf("t"), restored.meta.tags)
        assertTrue(store.listTrash().isEmpty())
        assertEquals(1, store.scan().size)
        val trashedAgain = store.trash(restored)
        assertTrue(store.deleteForever(trashedAgain.trashPath))
        assertTrue(store.listTrash().isEmpty())
    }

    @Test
    fun trashHandlesRepeatedDeletionOfSameName() {
        val store = store()
        val first = store.create(title = "同名", body = "one")
        store.trash(first)
        val second = store.create(title = "同名", body = "two")
        store.trash(second)
        assertEquals(2, store.listTrash().size)
    }

    @Test
    fun draftsAreTrackedAndClearable() {
        val store = store()
        val note = store.create(title = "草稿", body = "original", now = 1_700_000_000_000L)
        assertNull(store.readDraft(note.meta.id))
        assertFalse(store.hasNewerDraft(note))
        store.saveDraft(note.meta.id, "unsaved text")
        assertEquals("unsaved text", store.readDraft(note.meta.id))
        File(store.draftsDir, "${note.meta.id}.md").setLastModified(1_700_000_500_000L)
        assertTrue(store.hasNewerDraft(note))
        store.clearDraft(note.meta.id)
        assertNull(store.readDraft(note.meta.id))
        assertFalse(store.hasNewerDraft(note))
    }

    @Test
    fun rejectsPathTraversal() {
        val store = store()
        val outside = File(temp.root, "secret.md")
        outside.writeText("secret")
        assertNull(store.read("../secret.md"))
        assertFalse(store.deleteForever("../secret.md"))
        assertFalse(store.deleteForever("../../secret.md"))
        assertTrue(outside.exists())
    }

    @Test
    fun scansPlainMarkdownWithoutFrontMatter() {
        val store = store()
        File(store.notesDir, "导入笔记.md").writeText("# 导入标题\n\n正文内容")
        val scanned: Note = store.scan().single()
        assertEquals("导入标题", scanned.meta.title)
        assertEquals("导入笔记.md", scanned.meta.fileName)
        assertEquals("导入标题\n\n正文内容", scanned.content.removePrefix("# "))
        assertNotNull(scanned.meta.id)
        assertEquals(scanned.meta.id, store.scan().single().meta.id)
    }

    @Test
    fun sanitizesTitlesAndFolders() {
        val store = store()
        val note = store.create(title = "a/b:c*?", body = "", folder = "../工作/./会议")
        assertEquals("a b c.md", note.meta.fileName)
        assertTrue(File(store.notesDir, "工作/会议/a b c.md").isFile)
        val saved = store.save(note.copy(content = "x"))
        assertEquals("工作/会议", saved.meta.folder)
    }

    @Test
    fun readKeepsFolderWhenRootPathIsNotCanonical() {
        val parent = File(temp.root, "parent")
        File(parent, "inner").mkdirs()
        val store = FileNoteStore(File(parent, "inner/../files"))
        val created = store.create(title = "路径", body = "内容")
        val read = store.read(created.meta.relPath)!!
        assertEquals("", read.meta.folder)
        assertEquals("路径.md", read.meta.fileName)
        assertEquals(created.meta.id, read.meta.id)
        val trashed = store.trash(read)
        assertTrue(trashed.trashPath.isNotBlank())
        assertTrue(store.scan().isEmpty())
    }

    @Test
    fun foldersCanBeListedCreatedRenamedAndDeleted() {
        val store = store()
        assertTrue(store.listFolders().isEmpty())
        assertEquals("工作/会议", store.createFolder("工作/会议"))
        val note = store.create(title = "周报", body = "内容", folder = "工作")
        assertEquals(listOf("工作", "工作/会议"), store.listFolders())
        store.createFolder("归档")
        val collision = runCatching { store.renameFolder("工作", "归档") }
        assertTrue(collision.isFailure)
        assertEquals("项目", store.renameFolder("工作", "项目"))
        assertEquals(listOf("归档", "项目", "项目/会议"), store.listFolders())
        val moved = store.scan().single()
        assertEquals("项目", moved.meta.folder)
        assertEquals("周报", moved.meta.title)
        assertEquals("内容", moved.content)
        assertEquals(note.meta.id, moved.meta.id)
        store.deleteFolder("项目")
        assertTrue(store.listFolders().none { it.startsWith("项目") })
        assertTrue(store.scan().isEmpty())
        store.deleteFolder("归档")
        assertTrue(store.listFolders().isEmpty())
    }

    @Test
    fun inMemoryFolderNamesAreSanitized() {
        val store = store()
        assertEquals("a b/c", store.createFolder(" a:b / c "))
        assertTrue(File(store.notesDir, "a b/c").isDirectory)
        assertTrue(runCatching { store.createFolder("///") }.isFailure)
        assertTrue(runCatching { store.renameFolder("a b/c", "  ") }.isFailure)
    }

    @Test
    fun attachmentsAreSavedUnderNoteDirectoryWithUniqueNames() {
        val store = store()
        val first = store.saveAttachment("note-1", "照片.png", byteArrayOf(1, 2, 3))
        val second = store.saveAttachment("note-1", "照片.png", byteArrayOf(4, 5))
        assertEquals("attachments/note-1/照片.png", first)
        assertEquals("attachments/note-1/照片 2.png", second)
        assertTrue(File(store.root, first).readBytes().contentEquals(byteArrayOf(1, 2, 3)))
        assertTrue(File(store.root, second).readBytes().contentEquals(byteArrayOf(4, 5)))
    }

    @Test
    fun attachmentNamesAreSanitized() {
        val store = store()
        val path = store.saveAttachment("note-1", "../evil:name?.JPG", byteArrayOf(1))
        assertEquals("attachments/note-1/evil name.jpg", path)
        assertFalse(File(store.root, "../evil").exists())
        val noExt = store.saveAttachment("note-1", "noext", byteArrayOf(1))
        assertEquals("attachments/note-1/noext.png", noExt)
    }

    @Test
    fun purgeExpiredTrashKeepsRecentNotes() {
        val store = store()
        val now = 1_800_000_000_000L
        val old = store.create(title = "旧笔记", body = "old", folder = "资料")
        val oldTrashed = store.trash(old, now = now - 40L * 24 * 60 * 60 * 1000)
        val recent = store.create(title = "新笔记", body = "new", folder = "资料")
        store.trash(recent, now = now - 5L * 24 * 60 * 60 * 1000)
        assertEquals(2, store.listTrash().size)
        val removed = store.purgeExpiredTrash(retentionDays = 30, now = now)
        assertEquals(1, removed)
        val remaining = store.listTrash().single()
        assertEquals("新笔记", remaining.title)
        assertFalse(File(store.trashDir, oldTrashed.trashPath).exists())
    }

    @Test
    fun historySnapshotsAreThrottledAndReadable() {
        val store = store()
        val t0 = 1_700_000_000_000L
        val note = store.create(title = "历史", body = "v1", now = t0)
        assertTrue(store.saveHistorySnapshot(note, now = t0))
        assertFalse(store.saveHistorySnapshot(note.copy(content = "v2"), now = t0 + 60_000))
        assertTrue(store.saveHistorySnapshot(note.copy(content = "v2"), now = t0 + 6 * 60_000))
        val entries = store.listHistoryEntries(note.meta.id)
        assertEquals(2, entries.size)
        assertEquals(t0 + 360_000, entries.first().timestamp)
        assertEquals("v2", store.readHistorySnapshot(note.meta.id, entries.first().fileName))
        assertEquals("v1", store.readHistorySnapshot(note.meta.id, entries.last().fileName))
        assertNull(store.readHistorySnapshot(note.meta.id, "../evil.md"))
        assertTrue(store.saveHistorySnapshot(note.copy(content = "v3"), now = t0 + 361_000, force = true))
        assertEquals(3, store.listHistoryEntries(note.meta.id).size)
    }

    @Test
    fun historyKeepsLatestThirtyAndRecentDaily() {
        val store = store()
        val note = store.create(title = "保留", body = "content", now = 1_700_000_000_000L)
        val day = 24L * 60 * 60 * 1000
        val base = (1_800_000_000_000L / day) * day + day / 2
        val yesterday = base - day
        assertTrue(store.saveHistorySnapshot(note, now = yesterday, minIntervalMs = 0))
        for (i in 0..30) {
            assertTrue(store.saveHistorySnapshot(note, now = base + i * 60_000, minIntervalMs = 0))
        }
        val entries = store.listHistoryEntries(note.meta.id)
        assertEquals(31, entries.size)
        val stamps = entries.map { it.timestamp }.toSet()
        assertTrue(stamps.contains(yesterday))
        assertFalse(stamps.contains(base))
        assertTrue(stamps.contains(base + 30 * 60_000))
    }
}
