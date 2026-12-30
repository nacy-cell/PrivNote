package com.privnote.app.core.data

import com.privnote.app.core.model.Note
import com.privnote.app.core.model.NoteHistoryEntry
import com.privnote.app.core.model.NoteMeta
import com.privnote.app.core.model.NoteText
import com.privnote.app.core.model.TrashedNote
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class FileNoteStore(root: File) {
    val root: File = root.canonicalFile
    val notesDir = File(this.root, "notes")
    val trashDir = File(this.root, "trash")
    val draftsDir = File(this.root, "drafts")
    val attachmentsDir = File(this.root, "attachments")
    val historyDir = File(this.root, "history")
    val templatesDir = File(this.root, "templates")

    init {
        listOf(notesDir, trashDir, draftsDir, attachmentsDir, historyDir, templatesDir).forEach { it.mkdirs() }
    }

    fun scan(): List<Note> {
        if (!notesDir.isDirectory) return emptyList()
        return notesDir.walkTopDown()
            .filter { it.isFile && it.isNoteFile() }
            .mapNotNull { readFile(it, notesDir) }
            .toList()
    }

    fun listFolders(): List<String> {
        if (!notesDir.isDirectory) return emptyList()
        return notesDir.walkTopDown()
            .filter { it.isDirectory && it != notesDir }
            .filter { dir ->
                val files = dir.walkTopDown().filter { it != dir && it.isFile }.toList()
                files.isEmpty() || files.any { it.isNoteFile() }
            }
            .map { it.relativeTo(notesDir).invariantSeparatorsPath }
            .filter { path -> path.isNotBlank() && path.split('/').none { it.startsWith(".") } }
            .distinct()
            .sorted()
            .toList()
    }

    fun createFolder(folder: String): String {
        val clean = FileNames.sanitizeFolder(folder)
        if (clean.isEmpty()) throw IOException("文件夹名称无效")
        dirFor(notesDir, clean)
        return clean
    }

    fun renameFolder(folder: String, newName: String): String {
        val clean = FileNames.sanitizeFolder(folder)
        if (clean.isEmpty()) throw IOException("文件夹不存在")
        if (newName.isBlank()) throw IOException("文件夹名称无效")
        val segment = FileNames.sanitizeSegment(newName)
        val parent = clean.substringBeforeLast('/', "")
        val target = if (parent.isEmpty()) segment else "$parent/$segment"
        if (target == clean) return clean
        val src = resolveInside(notesDir, clean)?.takeIf { it.isDirectory }
            ?: throw IOException("文件夹不存在")
        val dest = resolveInside(notesDir, target) ?: throw IOException("文件夹名称无效")
        if (dest.exists()) throw IOException("已存在同名文件夹")
        dest.parentFile?.mkdirs()
        moveFile(src, dest)
        return target
    }

    fun deleteFolder(folder: String) {
        val clean = FileNames.sanitizeFolder(folder)
        if (clean.isEmpty()) return
        val dir = resolveInside(notesDir, clean) ?: return
        if (dir.isDirectory) dir.deleteRecursively()
    }

    fun read(relPath: String): Note? {
        val file = resolveInside(notesDir, relPath) ?: return null
        return readFile(file, notesDir)
    }

    fun create(
        title: String = DEFAULT_TITLE,
        body: String = "",
        folder: String = "",
        tags: List<String> = emptyList(),
        pinned: Boolean = false,
        now: Long = System.currentTimeMillis(),
        id: String? = null,
    ): Note {
        val cleanTitle = title.ifBlank { DEFAULT_TITLE }
        val cleanFolder = FileNames.sanitizeFolder(folder)
        val dir = dirFor(notesDir, cleanFolder)
        val fileName = FileNames.uniqueFileName(dir, FileNames.fileNameFor(cleanTitle))
        val meta = NoteMeta(
            id = id?.trim()?.takeIf { it.isNotEmpty() } ?: Ids.newId(now),
            title = cleanTitle,
            folder = cleanFolder,
            tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            pinned = pinned,
            createdAt = now,
            updatedAt = now,
            excerpt = NoteText.excerpt(body),
            wordCount = NoteText.wordCount(body),
            fileName = fileName,
            contentHash = NoteText.hash(body),
        )
        val file = File(dir, fileName)
        writeAtomically(file, encode(meta, body))
        file.setLastModified(now)
        return Note(meta.copy(updatedAt = file.lastModified()), body)
    }

    fun save(note: Note, now: Long = System.currentTimeMillis()): Note {
        val file = resolveInside(notesDir, note.meta.relPath)
            ?: throw IOException("Invalid note path: ${note.meta.relPath}")
        writeAtomically(file, encode(note.meta, note.content))
        file.setLastModified(now)
        val updatedMeta = note.meta.copy(
            updatedAt = file.lastModified(),
            excerpt = NoteText.excerpt(note.content),
            wordCount = NoteText.wordCount(note.content),
            contentHash = NoteText.hash(note.content),
        )
        return Note(updatedMeta, note.content)
    }

    fun relocate(
        note: Note,
        newFolder: String,
        newTitle: String,
        now: Long = System.currentTimeMillis(),
    ): Note {
        val src = resolveInside(notesDir, note.meta.relPath)
            ?: throw IOException("Invalid note path: ${note.meta.relPath}")
        val cleanTitle = newTitle.ifBlank { DEFAULT_TITLE }
        val cleanFolder = FileNames.sanitizeFolder(newFolder)
        val destDir = dirFor(notesDir, cleanFolder)
        val desired = if (FileNames.isNameForTitle(note.meta.fileName, cleanTitle)) {
            note.meta.fileName
        } else {
            FileNames.fileNameFor(cleanTitle)
        }
        val sameDir = src.parentFile?.canonicalFile == destDir.canonicalFile
        val destName = if (sameDir && desired == src.name) desired else FileNames.uniqueFileName(destDir, desired)
        val newMeta = note.meta.copy(
            title = cleanTitle,
            folder = cleanFolder,
            fileName = destName,
            updatedAt = now,
            excerpt = NoteText.excerpt(note.content),
            wordCount = NoteText.wordCount(note.content),
            contentHash = NoteText.hash(note.content),
        )
        val dest = File(destDir, destName)
        writeAtomically(dest, encode(newMeta, note.content))
        dest.setLastModified(now)
        if (dest.canonicalPath != src.canonicalPath) {
            src.delete()
            pruneEmptyDirs(src.parentFile, notesDir)
        }
        return Note(newMeta.copy(updatedAt = dest.lastModified()), note.content)
    }

    fun trash(note: Note, now: Long = System.currentTimeMillis()): TrashedNote {
        val src = resolveInside(notesDir, note.meta.relPath)
            ?: throw IOException("Invalid note path: ${note.meta.relPath}")
        val desiredDir = dirFor(trashDir, note.meta.folder)
        val trashName = FileNames.uniqueFileName(desiredDir, note.meta.fileName)
        val dest = File(desiredDir, trashName)
        moveFile(src, dest)
        dest.setLastModified(now)
        pruneEmptyDirs(src.parentFile, notesDir)
        clearDraft(note.meta.id)
        val trashRelPath = dest.relativeTo(trashDir).invariantSeparatorsPath
        return TrashedNote(
            id = note.meta.id,
            title = note.meta.title,
            folder = note.meta.folder,
            fileName = note.meta.fileName,
            deletedAt = now,
            trashPath = trashRelPath,
        )
    }

    fun listTrash(): List<TrashedNote> {
        if (!trashDir.isDirectory) return emptyList()
        return trashDir.walkTopDown()
            .filter { it.isFile && it.isNoteFile() }
            .mapNotNull { file ->
                val note = readFile(file, trashDir) ?: return@mapNotNull null
                val rel = file.relativeTo(trashDir).invariantSeparatorsPath
                TrashedNote(
                    id = note.meta.id,
                    title = note.meta.title,
                    folder = note.meta.folder,
                    fileName = note.meta.fileName,
                    deletedAt = file.lastModified(),
                    trashPath = rel,
                )
            }
            .sortedByDescending { it.deletedAt }
            .toList()
    }

    fun restore(trashRelPath: String, now: Long = System.currentTimeMillis()): Note? {
        val src = resolveInside(trashDir, trashRelPath) ?: return null
        val note = readFile(src, trashDir) ?: return null
        val destDir = dirFor(notesDir, FileNames.sanitizeFolder(note.meta.folder))
        val desired = FileNames.fileNameFor(note.meta.title)
        val dest = File(destDir, FileNames.uniqueFileName(destDir, desired))
        moveFile(src, dest)
        dest.setLastModified(now)
        pruneEmptyDirs(src.parentFile, trashDir)
        return readFile(dest, notesDir)
    }

    fun deleteForever(trashRelPath: String): Boolean {
        val file = resolveInside(trashDir, trashRelPath) ?: return false
        val deleted = file.delete()
        pruneEmptyDirs(file.parentFile, trashDir)
        return deleted
    }

    fun emptyTrash() {
        trashDir.listFiles()?.forEach { it.deleteRecursively() }
    }

    fun purgeExpiredTrash(retentionDays: Int = TRASH_RETENTION_DAYS, now: Long = System.currentTimeMillis()): Int {
        if (!trashDir.isDirectory) return 0
        val cutoff = now - retentionDays * DAY_MILLIS
        val expired = trashDir.walkTopDown()
            .filter { it.isFile && it.isNoteFile() && it.lastModified() < cutoff }
            .toList()
        var removed = 0
        for (file in expired) {
            if (file.delete()) removed++
            pruneEmptyDirs(file.parentFile, trashDir)
        }
        return removed
    }

    fun saveHistorySnapshot(
        note: Note,
        now: Long = System.currentTimeMillis(),
        minIntervalMs: Long = HISTORY_INTERVAL_MS,
        force: Boolean = false,
    ): Boolean {
        val dir = File(historyDir, note.meta.id)
        val latest = listHistoryEntries(note.meta.id).maxOfOrNull { it.timestamp } ?: 0L
        if (!force && latest > 0 && now - latest < minIntervalMs) return false
        if (!dir.exists()) dir.mkdirs()
        var stamp = now
        while (File(dir, "$stamp.md").exists()) stamp++
        writeAtomically(File(dir, "$stamp.md"), note.content)
        pruneHistory(dir, now)
        return true
    }

    fun listHistoryEntries(noteId: String): List<NoteHistoryEntry> {
        val dir = File(historyDir, noteId)
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles().orEmpty()
            .filter { it.isFile && it.name.endsWith(".md") }
            .mapNotNull { file ->
                val stamp = file.name.removeSuffix(".md").toLongOrNull() ?: return@mapNotNull null
                NoteHistoryEntry(fileName = file.name, timestamp = stamp, sizeBytes = file.length())
            }
            .sortedByDescending { it.timestamp }
    }

    fun readHistorySnapshot(noteId: String, fileName: String): String? {
        if (fileName.contains('/') || fileName.contains('\\') || fileName.contains("..")) return null
        val file = File(File(historyDir, noteId), fileName)
        return if (file.isFile) runCatching { file.readText(Charsets.UTF_8) }.getOrNull() else null
    }

    fun clearHistory(noteId: String) {
        File(historyDir, noteId).deleteRecursively()
    }

    private fun pruneHistory(dir: File, now: Long) {
        val entries = dir.listFiles().orEmpty()
            .filter { it.isFile && it.name.endsWith(".md") }
            .mapNotNull { file -> file.name.removeSuffix(".md").toLongOrNull()?.let { it to file } }
            .sortedByDescending { it.first }
        if (entries.isEmpty()) return
        val keep = mutableSetOf<String>()
        entries.take(HISTORY_MAX_ENTRIES).forEach { keep.add(it.second.name) }
        val zone = ZoneId.systemDefault()
        val cutoffDay = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().minusDays(HISTORY_DAILY_DAYS - 1L)
        val seenDays = mutableSetOf<LocalDate>()
        for ((stamp, file) in entries) {
            val day = Instant.ofEpochMilli(stamp).atZone(zone).toLocalDate()
            if (day < cutoffDay) continue
            if (seenDays.add(day)) keep.add(file.name)
        }
        entries.filter { it.second.name !in keep }.forEach { it.second.delete() }
    }

    fun saveDraft(noteId: String, body: String) {
        writeAtomically(File(draftsDir, "$noteId.md"), body)
    }

    fun readDraft(noteId: String): String? {
        val file = File(draftsDir, "$noteId.md")
        if (!file.isFile) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    fun draftTimestamp(noteId: String): Long? {
        val file = File(draftsDir, "$noteId.md")
        return if (file.isFile) file.lastModified() else null
    }

    fun clearDraft(noteId: String) {
        File(draftsDir, "$noteId.md").delete()
    }

    fun hasNewerDraft(note: Note): Boolean {
        val timestamp = draftTimestamp(note.meta.id) ?: return false
        return timestamp > note.meta.updatedAt
    }

    fun createAttachmentDir(noteId: String): File = File(attachmentsDir, noteId).also { it.mkdirs() }

    fun saveAttachment(noteId: String, fileName: String, bytes: ByteArray): String {
        if (bytes.isEmpty()) throw IOException("图片内容为空")
        val dir = createAttachmentDir(noteId)
        val safeName = FileNames.attachmentFileName(fileName)
        val finalName = FileNames.uniqueName(dir, safeName)
        writeAtomically(File(dir, finalName), bytes)
        return "attachments/$noteId/$finalName"
    }

    fun importNoteAsset(folder: String, relativePath: String, bytes: ByteArray): Boolean {
        val normalized = relativePath.replace('\\', '/')
        val dir = normalized.substringBeforeLast('/', "")
        val fileName = normalized.substringAfterLast('/')
        if (fileName.isBlank()) return false
        val targetFolder = FileNames.sanitizeFolder(
            listOf(folder, dir).filter { it.isNotBlank() }.joinToString("/"),
        )
        val rel = if (targetFolder.isEmpty()) fileName else "$targetFolder/$fileName"
        val file = resolveInside(notesDir, rel) ?: return false
        writeAtomically(file, bytes)
        return true
    }

    fun importAttachmentEntry(relativePath: String, bytes: ByteArray): Boolean {
        val normalized = relativePath.replace('\\', '/')
        if (!normalized.startsWith("attachments/")) return false
        val inner = normalized.removePrefix("attachments/")
        val file = resolveInside(attachmentsDir, inner) ?: return false
        writeAtomically(file, bytes)
        return true
    }

    fun resolveLocalReference(note: Note, destination: String): File? {
        val path = destination.trim()
        if (path.isEmpty() || path.contains("://") || path.startsWith("data:")) return null
        val base = root.canonicalFile
        val prefix = base.path + File.separator
        return listOf(
            File(base, path),
            File(base, "notes/${note.meta.folder}/$path"),
            File(base, "notes/$path"),
            File(base, "attachments/${note.meta.id}/$path"),
        ).mapNotNull { runCatching { it.canonicalFile }.getOrNull() }
            .firstOrNull { it.isFile && it.path.startsWith(prefix) }
    }

    private fun readFile(file: File, baseDir: File): Note? {
        if (!file.isFile) return null
        val canonicalBase = runCatching { baseDir.canonicalFile }.getOrNull() ?: return null
        val canonicalFile = runCatching { file.canonicalFile }.getOrNull() ?: return null
        if (canonicalFile == canonicalBase) return null
        val relPath = canonicalFile.relativeTo(canonicalBase).invariantSeparatorsPath
        if (relPath.startsWith("..")) return null
        val raw = runCatching { canonicalFile.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        val parsed = FrontMatterCodec.parse(raw)
        val front = parsed.frontMatter
        val folder = canonicalFile.parentFile?.relativeTo(canonicalBase)?.invariantSeparatorsPath
            ?.let { if (it == "." || it == "") "" else it }
            ?: ""
        val title = front?.title?.takeIf { it.isNotBlank() }
            ?: NoteText.fallbackTitle(parsed.body, canonicalFile.name)
        val id = front?.id?.takeIf { it.isNotBlank() } ?: Ids.idForPath(relPath)
        val updatedAt = canonicalFile.lastModified()
        val meta = NoteMeta(
            id = id,
            title = title,
            folder = folder,
            tags = front?.tags.orEmpty(),
            pinned = front?.pinned ?: false,
            createdAt = front?.created ?: updatedAt,
            updatedAt = updatedAt,
            excerpt = NoteText.excerpt(parsed.body),
            wordCount = NoteText.wordCount(parsed.body),
            fileName = canonicalFile.name,
            contentHash = NoteText.hash(parsed.body),
        )
        return Note(meta, parsed.body)
    }

    private fun encode(meta: NoteMeta, body: String): String = FrontMatterCodec.render(
        FrontMatter(
            id = meta.id,
            title = meta.title,
            created = meta.createdAt,
            tags = meta.tags,
            pinned = meta.pinned,
        ),
        body,
    )

    private fun dirFor(base: File, folder: String): File {
        if (folder.isEmpty()) return base.also { it.mkdirs() }
        return File(base, folder).also { it.mkdirs() }
    }

    private fun resolveInside(base: File, relPath: String): File? {
        if (relPath.isBlank()) return null
        return runCatching {
            val baseCanon = base.canonicalFile
            val file = File(baseCanon, relPath).canonicalFile
            val prefix = baseCanon.path + File.separator
            if (file.path.startsWith(prefix)) file else null
        }.getOrNull()
    }

    private fun moveFile(src: File, dest: File) {
        dest.parentFile?.mkdirs()
        try {
            Files.move(src.toPath(), dest.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (ignored: IOException) {
            Files.move(src.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun writeAtomically(target: File, content: String) =
        writeAtomically(target, content.toByteArray(Charsets.UTF_8))

    private fun writeAtomically(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, ".${target.name}.${System.nanoTime()}.tmp")
        try {
            FileOutputStream(tmp).use { out ->
                out.write(bytes)
                out.flush()
                out.fd.sync()
            }
            try {
                Files.move(
                    tmp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (ignored: IOException) {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    private fun pruneEmptyDirs(dir: File?, stopAt: File) {
        var current = dir
        val stop = stopAt.canonicalFile
        while (current != null && current.canonicalFile != stop) {
            val children = current.listFiles()
            if (children != null && children.isEmpty()) {
                current.delete()
                current = current.parentFile
            } else {
                break
            }
        }
    }

    private fun File.isNoteFile(): Boolean =
        isFile && extension.equals("md", ignoreCase = true) && !name.startsWith(".")

    companion object {
        const val DEFAULT_TITLE = "未命名笔记"
        const val TRASH_RETENTION_DAYS = 30
        const val HISTORY_INTERVAL_MS = 5L * 60 * 1000
        const val HISTORY_MAX_ENTRIES = 30
        const val HISTORY_DAILY_DAYS = 7
        private const val DAY_MILLIS = 24L * 60 * 60 * 1000
    }
}
