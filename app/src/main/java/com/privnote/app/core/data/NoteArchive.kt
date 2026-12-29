package com.privnote.app.core.data

import com.privnote.app.core.model.Note
import com.privnote.app.core.model.NoteText
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class ImportConflictStrategy { Skip, Overwrite, KeepBoth }

data class ArchiveImportResult(
    val notes: List<Note>,
    val created: Int,
    val updated: Int,
    val skippedDuplicates: Int,
    val assets: Int,
    val skipped: Int,
) {
    val imported: Int
        get() = created + updated
}

private class ImportOutcome {
    val notes = mutableListOf<Note>()
    var created = 0
    var updated = 0
    var skippedDuplicates = 0
    var assets = 0
    var skipped = 0

    fun toResult() = ArchiveImportResult(
        notes = notes,
        created = created,
        updated = updated,
        skippedDuplicates = skippedDuplicates,
        assets = assets,
        skipped = skipped,
    )
}

private class ImportState(
    private val byId: MutableMap<String, Note>,
    private val byPath: MutableMap<String, Note>,
) {
    fun find(id: String?, relPath: String): Note? =
        id?.let { byId[it] } ?: byPath[relPath.lowercase(Locale.ROOT)]

    fun containsId(id: String): Boolean = id in byId

    fun add(note: Note) {
        byId[note.meta.id] = note
        byPath[note.meta.relPath.lowercase(Locale.ROOT)] = note
    }

    fun remove(note: Note) {
        if (byId[note.meta.id]?.meta?.id == note.meta.id) byId.remove(note.meta.id)
        val key = note.meta.relPath.lowercase(Locale.ROOT)
        if (byPath[key]?.meta?.id == note.meta.id) byPath.remove(key)
    }

    companion object {
        fun load(store: FileNoteStore): ImportState {
            val notes = store.scan()
            return ImportState(
                byId = notes.associateBy { it.meta.id }.toMutableMap(),
                byPath = notes.associateBy { it.meta.relPath.lowercase(Locale.ROOT) }.toMutableMap(),
            )
        }
    }
}

class NoteArchive(private val store: FileNoteStore) {
    fun exportMarkdown(note: Note): String {
        val front = FrontMatter(
            id = note.meta.id,
            title = note.meta.title,
            created = note.meta.createdAt,
            tags = note.meta.tags,
            pinned = note.meta.pinned,
        )
        return FrontMatterCodec.render(front, note.content)
    }

    fun exportZip(notes: List<Note>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            val written = mutableSetOf<String>()
            for (note in notes) {
                writeZipText(zip, note.meta.relPath, exportMarkdown(note), written)
                for ((entryName, file) in collectAssets(note)) {
                    if (!written.add(entryName)) continue
                    zip.putNextEntry(ZipEntry(entryName))
                    FileInputStream(file).use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
        return out.toByteArray()
    }

    fun import(
        bytes: ByteArray,
        folder: String = "",
        conflict: ImportConflictStrategy = ImportConflictStrategy.KeepBoth,
    ): ArchiveImportResult {
        if (bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            return importZip(bytes, folder, conflict)
        }
        val text = bytes.toString(Charsets.UTF_8)
        if (text.isBlank()) return ArchiveImportResult(emptyList(), 0, 0, 0, 0, 1)
        val outcome = ImportOutcome()
        val state = ImportState.load(store)
        importMarkdown(state, text, "导入的笔记", folder, conflict, outcome)
        return outcome.toResult()
    }

    private fun importZip(bytes: ByteArray, folder: String, conflict: ImportConflictStrategy): ArchiveImportResult {
        val outcome = ImportOutcome()
        val state = ImportState.load(store)
        var markdownBytes = 0L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entries = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                entries++
                if (entries > MAX_ENTRIES) {
                    outcome.skipped++
                    continue
                }
                val name = entry.name.replace('\\', '/')
                if (!isSafeEntryName(name) || name.startsWith("__MACOSX/")) {
                    outcome.skipped++
                    continue
                }
                if (!isMarkdownName(name)) {
                    if (!isImageName(name)) outcome.skipped++
                    continue
                }
                val content = readEntry(zip, MAX_MARKDOWN_BYTES)
                if (content == null) {
                    outcome.skipped++
                    continue
                }
                markdownBytes += content.size
                if (markdownBytes > MAX_TOTAL_BYTES) {
                    outcome.skipped++
                    continue
                }
                val text = content.toString(Charsets.UTF_8)
                val dir = name.substringBeforeLast('/', "").trim('/')
                val stem = name.substringAfterLast('/').substringBeforeLast('.').ifBlank { "导入的笔记" }
                val targetFolder = FileNames.sanitizeFolder(
                    listOf(folder, dir).filter { it.isNotBlank() }.joinToString("/"),
                )
                importMarkdown(state, text, stem, targetFolder, conflict, outcome)
            }
        }
        if (outcome.created + outcome.updated == 0) return outcome.toResult()
        var totalBytes = markdownBytes
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entries = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                entries++
                if (entries > MAX_ENTRIES) break
                val name = entry.name.replace('\\', '/')
                if (!isSafeEntryName(name) || name.startsWith("__MACOSX/") || !isImageName(name)) continue
                val content = readEntry(zip, MAX_ASSET_BYTES)
                if (content == null) {
                    outcome.skipped++
                    continue
                }
                totalBytes += content.size
                if (totalBytes > MAX_TOTAL_BYTES) {
                    outcome.skipped++
                    continue
                }
                val written = if (name.startsWith("attachments/")) {
                    store.importAttachmentEntry(name, content)
                } else {
                    store.importNoteAsset(folder, name, content)
                }
                if (written) outcome.assets++ else outcome.skipped++
            }
        }
        return outcome.toResult()
    }

    private fun importMarkdown(
        state: ImportState,
        raw: String,
        fallbackTitle: String,
        folder: String,
        conflict: ImportConflictStrategy,
        outcome: ImportOutcome,
    ) {
        val parsed = FrontMatterCodec.parse(raw)
        val front = parsed.frontMatter
        val title = front?.title?.takeIf { it.isNotBlank() }
            ?: NoteText.fallbackTitle(parsed.body, fallbackTitle)
        val cleanTitle = title.ifBlank { FileNoteStore.DEFAULT_TITLE }
        val cleanFolder = FileNames.sanitizeFolder(folder)
        val relPath = if (cleanFolder.isEmpty()) {
            FileNames.fileNameFor(cleanTitle)
        } else {
            "$cleanFolder/${FileNames.fileNameFor(cleanTitle)}"
        }
        val incomingId = front?.id?.takeIf { it.isNotBlank() }
        val existing = state.find(incomingId, relPath)
        val tags = front?.tags.orEmpty()
        val pinned = front?.pinned ?: false
        when {
            existing != null && conflict == ImportConflictStrategy.Skip -> {
                outcome.skippedDuplicates++
            }
            existing != null && conflict == ImportConflictStrategy.Overwrite -> {
                val updated = store.relocate(
                    existing.copy(meta = existing.meta.copy(tags = tags, pinned = pinned), content = parsed.body),
                    newFolder = cleanFolder,
                    newTitle = cleanTitle,
                )
                state.remove(existing)
                state.add(updated)
                outcome.notes.add(updated)
                outcome.updated++
            }
            else -> {
                val createId = incomingId?.takeIf { !state.containsId(it) }
                val created = store.create(
                    title = cleanTitle,
                    body = parsed.body,
                    folder = cleanFolder,
                    tags = tags,
                    pinned = pinned,
                    id = createId,
                )
                state.add(created)
                outcome.notes.add(created)
                outcome.created++
            }
        }
    }

    private fun collectAssets(note: Note): List<Pair<String, File>> {
        val assets = mutableListOf<Pair<String, File>>()
        val attachmentDir = File(store.attachmentsDir, note.meta.id)
        if (attachmentDir.isDirectory) {
            attachmentDir.walkTopDown()
                .filter { it.isFile }
                .forEach { file ->
                    val rel = file.relativeTo(store.attachmentsDir).invariantSeparatorsPath
                    assets.add("attachments/$rel" to file)
                }
        }
        for (destination in imageDestinations(note.content)) {
            val file = store.resolveLocalReference(note, destination) ?: continue
            val entryName = zipPathForStoreFile(file) ?: continue
            assets.add(entryName to file)
        }
        return assets
    }

    private fun zipPathForStoreFile(file: File): String? {
        val attachments = store.attachmentsDir.canonicalFile
        val notes = store.notesDir.canonicalFile
        return when {
            file.path.startsWith(attachments.path + File.separator) ->
                "attachments/" + file.relativeTo(attachments).invariantSeparatorsPath
            file.path.startsWith(notes.path + File.separator) ->
                file.relativeTo(notes).invariantSeparatorsPath
            else -> null
        }
    }

    private fun imageDestinations(content: String): List<String> {
        val results = mutableListOf<String>()
        var index = 0
        while (true) {
            val start = content.indexOf("![", index)
            if (start < 0) break
            val altEnd = content.indexOf("](", start + 2)
            if (altEnd < 0) break
            var pos = altEnd + 2
            while (pos < content.length && content[pos] == ' ') pos++
            val end = content.indexOf(')', pos)
            if (end < 0) break
            val raw = content.substring(pos, end).trim()
            val destination = raw.substringBefore(' ').trim().removeSurrounding("<", ">")
            if (destination.isNotEmpty()) results.add(destination)
            index = end + 1
        }
        return results
    }

    private fun writeZipText(zip: ZipOutputStream, name: String, text: String, written: MutableSet<String>) {
        if (!written.add(name)) return
        zip.putNextEntry(ZipEntry(name))
        zip.write(text.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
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

    private fun isMarkdownName(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return lower.endsWith(".md") || lower.endsWith(".markdown") || lower.endsWith(".txt")
    }

    private fun isImageName(name: String): Boolean {
        val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return extension in IMAGE_EXTENSIONS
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
        private const val MAX_MARKDOWN_BYTES = 2 * 1024 * 1024
        private const val MAX_ASSET_BYTES = 20 * 1024 * 1024
        private const val MAX_TOTAL_BYTES = 100L * 1024 * 1024
        private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
    }
}
