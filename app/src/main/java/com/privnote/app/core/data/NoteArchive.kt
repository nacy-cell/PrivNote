package com.privnote.app.core.data

import com.privnote.app.core.model.Note
import com.privnote.app.core.model.NoteText
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ArchiveImportResult(
    val notes: List<Note>,
    val skipped: Int,
) {
    val imported: Int
        get() = notes.size
}

class NoteArchive(private val store: FileNoteStore) {
    fun exportZip(notes: List<Note>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for (note in notes) {
                zip.putNextEntry(ZipEntry(note.meta.relPath))
                val front = FrontMatter(
                    id = note.meta.id,
                    title = note.meta.title,
                    created = note.meta.createdAt,
                    tags = note.meta.tags,
                    pinned = note.meta.pinned,
                )
                zip.write(FrontMatterCodec.render(front, note.content).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    fun import(bytes: ByteArray, folder: String = ""): ArchiveImportResult {
        if (bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            return importZip(bytes, folder)
        }
        val text = bytes.toString(Charsets.UTF_8)
        if (text.isBlank()) return ArchiveImportResult(emptyList(), 1)
        return ArchiveImportResult(listOf(createFromMarkdown(text, "导入的笔记", folder)), 0)
    }

    private fun importZip(bytes: ByteArray, folder: String): ArchiveImportResult {
        val created = mutableListOf<Note>()
        var skipped = 0
        var entryCount = 0
        var totalBytes = 0L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                entryCount++
                if (entryCount > MAX_ENTRIES) {
                    skipped++
                    continue
                }
                val name = entry.name.replace('\\', '/')
                if (!isSafeEntryName(name) || name.startsWith("__MACOSX/")) {
                    skipped++
                    continue
                }
                val lower = name.lowercase()
                if (!lower.endsWith(".md") && !lower.endsWith(".markdown") && !lower.endsWith(".txt")) {
                    skipped++
                    continue
                }
                val content = readEntry(zip, MAX_ENTRY_BYTES)
                if (content == null) {
                    skipped++
                    continue
                }
                totalBytes += content.size
                if (totalBytes > MAX_TOTAL_BYTES) {
                    skipped++
                    continue
                }
                val text = content.toString(Charsets.UTF_8)
                val dir = name.substringBeforeLast('/', "").trim('/')
                val stem = name.substringAfterLast('/').substringBeforeLast('.').ifBlank { "导入的笔记" }
                val targetFolder = listOf(folder, dir).filter { it.isNotBlank() }.joinToString("/")
                created.add(createFromMarkdown(text, stem, targetFolder))
            }
        }
        return ArchiveImportResult(created, skipped)
    }

    private fun createFromMarkdown(raw: String, fallbackTitle: String, folder: String): Note {
        val parsed = FrontMatterCodec.parse(raw)
        val front = parsed.frontMatter
        val title = front?.title?.takeIf { it.isNotBlank() }
            ?: NoteText.fallbackTitle(parsed.body, fallbackTitle)
        return store.create(
            title = title,
            body = parsed.body,
            folder = folder,
            tags = front?.tags.orEmpty(),
            pinned = front?.pinned ?: false,
        )
    }

    private fun readEntry(zip: ZipInputStream, limit: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = zip.read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun isSafeEntryName(name: String): Boolean {
        if (name.isBlank() || name.startsWith("/") || name.contains(':')) return false
        val parts = name.split('/')
        if (parts.any { it == ".." || it == "." || it.isBlank() }) return false
        if (parts.any { it.startsWith(".") }) return false
        return true
    }

    companion object {
        private const val MAX_ENTRIES = 2000
        private const val MAX_ENTRY_BYTES = 2 * 1024 * 1024
        private const val MAX_TOTAL_BYTES = 50L * 1024 * 1024
    }
}
