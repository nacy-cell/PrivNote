package com.privnote.app.core.data

import com.privnote.app.core.ai.SemanticIndexManager
import com.privnote.app.core.model.Note
import com.privnote.app.core.model.SearchResult
import com.privnote.app.core.model.TrashedNote
import com.privnote.app.core.search.SearchTokenizer
import com.privnote.app.core.search.SnippetBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class LoadedNote(
    val note: Note,
    val draftRecovered: Boolean,
)

data class SearchOutcome(
    val keyword: List<SearchResult>,
    val semantic: List<SearchResult>,
    val semanticAvailable: Boolean,
)

@Singleton
class NoteRepository @Inject constructor(
    private val store: FileNoteStore,
    private val dao: NoteDao,
    private val ftsDao: NoteFtsDao,
    private val semanticIndex: SemanticIndexManager,
) {
    private val archive = NoteArchive(store)
    private val htmlExporter = NoteHtmlExporter(store)
    private val _folders = MutableStateFlow<List<String>>(emptyList())
    val folders: StateFlow<List<String>> = _folders.asStateFlow()

    val notes: Flow<List<NoteEntity>> = dao.observeAll()

    suspend fun refreshFolders() = withContext(Dispatchers.IO) {
        _folders.value = store.listFolders()
    }

    suspend fun syncFromDisk() = withContext(Dispatchers.IO) {
        val notes = store.scan()
        dao.replaceAll(notes.map { it.meta.toEntity() })
        ftsDao.clear()
        notes.forEach { indexNote(it) }
        refreshFolders()
    }

    suspend fun create(
        title: String = FileNoteStore.DEFAULT_TITLE,
        body: String = "",
        folder: String = "",
        tags: List<String> = emptyList(),
    ): Note = withContext(Dispatchers.IO) {
        val note = store.create(title = title, body = body, folder = folder, tags = tags)
        dao.upsert(note.meta.toEntity())
        indexNote(note)
        semanticIndex.requestIndex(note.meta.id)
        refreshFolders()
        note
    }

    suspend fun load(id: String): Note? = withContext(Dispatchers.IO) {
        val entity = dao.getById(id) ?: return@withContext null
        val note = store.read(entity.relPath) ?: return@withContext null
        if (store.hasNewerDraft(note)) {
            val draft = store.readDraft(note.meta.id)
            if (draft != null) note.copy(content = draft) else note
        } else {
            note
        }
    }

    suspend fun loadForEditing(id: String): LoadedNote? = withContext(Dispatchers.IO) {
        val entity = dao.getById(id) ?: return@withContext null
        val note = store.read(entity.relPath) ?: return@withContext null
        if (store.hasNewerDraft(note)) {
            val draft = store.readDraft(note.meta.id)
            if (draft != null) return@withContext LoadedNote(note.copy(content = draft), draftRecovered = true)
        }
        LoadedNote(note, draftRecovered = false)
    }

    suspend fun save(note: Note): Note = withContext(Dispatchers.IO) {
        val entity = dao.getById(note.meta.id)
        val storedFolder = entity?.folder ?: note.meta.folder
        val storedFileName = entity?.fileName ?: note.meta.fileName
        val storedRelPath = entity?.relPath ?: note.meta.relPath
        val cleanFolder = FileNames.sanitizeFolder(note.meta.folder)
        val needsRelocate = cleanFolder != storedFolder ||
            !FileNames.isNameForTitle(storedFileName, note.meta.title) ||
            !File(store.notesDir, storedRelPath).isFile
        val saved = if (needsRelocate) {
            val storedNote = note.copy(
                meta = note.meta.copy(
                    folder = storedFolder,
                    fileName = storedFileName,
                ),
            )
            store.relocate(storedNote, cleanFolder, note.meta.title)
        } else {
            store.save(note)
        }
        store.clearDraft(saved.meta.id)
        dao.upsert(saved.meta.toEntity())
        indexNote(saved)
        semanticIndex.requestIndex(saved.meta.id)
        refreshFolders()
        saved
    }

    suspend fun saveDraft(id: String, body: String) = withContext(Dispatchers.IO) {
        store.saveDraft(id, body)
    }

    suspend fun clearDraft(id: String) = withContext(Dispatchers.IO) {
        store.clearDraft(id)
    }

    suspend fun setPinned(id: String, pinned: Boolean) = withContext(Dispatchers.IO) {
        val entity = dao.getById(id) ?: return@withContext
        val note = store.read(entity.relPath) ?: return@withContext
        val saved = store.save(note.copy(meta = note.meta.copy(pinned = pinned)))
        store.clearDraft(saved.meta.id)
        dao.upsert(saved.meta.toEntity())
    }

    suspend fun moveToFolder(id: String, folder: String) = withContext(Dispatchers.IO) {
        val entity = dao.getById(id) ?: return@withContext
        val note = store.read(entity.relPath) ?: return@withContext
        val clean = FileNames.sanitizeFolder(folder)
        if (clean == note.meta.folder) return@withContext
        val moved = store.relocate(note, clean, note.meta.title)
        dao.upsert(moved.meta.toEntity())
        semanticIndex.requestIndex(moved.meta.id)
        refreshFolders()
    }

    suspend fun createFolder(folder: String): String = withContext(Dispatchers.IO) {
        val clean = store.createFolder(folder)
        refreshFolders()
        clean
    }

    suspend fun renameFolder(folder: String, newName: String): String = withContext(Dispatchers.IO) {
        val target = store.renameFolder(folder, newName)
        syncFromDisk()
        target
    }

    suspend fun deleteFolder(folder: String): Int = withContext(Dispatchers.IO) {
        val clean = FileNames.sanitizeFolder(folder)
        if (clean.isEmpty()) return@withContext 0
        val targets = store.scan().filter { it.meta.folder == clean || it.meta.folder.startsWith("$clean/") }
        for (note in targets) {
            trashNote(note)
        }
        store.deleteFolder(clean)
        refreshFolders()
        targets.size
    }

    suspend fun trash(id: String) = withContext(Dispatchers.IO) {
        val entity = dao.getById(id)
        val note = if (entity != null) store.read(entity.relPath) else null
        if (note != null) {
            trashNote(note)
        } else {
            store.clearDraft(id)
            dao.deleteById(id)
            ftsDao.deleteByNoteId(id)
            semanticIndex.requestRemove(id)
        }
        refreshFolders()
    }

    private suspend fun trashNote(note: Note) {
        store.trash(note)
        dao.deleteById(note.meta.id)
        ftsDao.deleteByNoteId(note.meta.id)
        semanticIndex.requestRemove(note.meta.id)
    }

    suspend fun listTrash(): List<TrashedNote> = withContext(Dispatchers.IO) {
        store.listTrash()
    }

    suspend fun restore(trashPath: String) = withContext(Dispatchers.IO) {
        val restored = store.restore(trashPath) ?: throw IOException("无法恢复：$trashPath")
        dao.upsert(restored.meta.toEntity())
        indexNote(restored)
        semanticIndex.requestIndex(restored.meta.id)
        refreshFolders()
    }

    suspend fun deleteForever(trashPath: String) = withContext(Dispatchers.IO) {
        store.deleteForever(trashPath)
    }

    suspend fun emptyTrash() = withContext(Dispatchers.IO) {
        store.emptyTrash()
    }

    suspend fun exportAllZip(): ByteArray = withContext(Dispatchers.IO) {
        archive.exportZip(store.scan())
    }

    suspend fun exportNote(noteId: String, format: NoteExportFormat): ByteArray? = withContext(Dispatchers.IO) {
        val entity = dao.getById(noteId) ?: return@withContext null
        val note = store.read(entity.relPath) ?: return@withContext null
        when (format) {
            NoteExportFormat.Markdown -> archive.exportMarkdown(note).toByteArray(Charsets.UTF_8)
            NoteExportFormat.MarkdownZip -> archive.exportZip(listOf(note))
            NoteExportFormat.Html -> htmlExporter.render(note).toByteArray(Charsets.UTF_8)
        }
    }

    suspend fun saveAttachment(noteId: String, fileName: String, bytes: ByteArray): String =
        withContext(Dispatchers.IO) {
            store.saveAttachment(noteId, fileName, bytes)
        }

    suspend fun resolveLink(destination: String, currentFolder: String): LinkTarget = withContext(Dispatchers.IO) {
        when (val link = NoteLinkResolver.resolve(destination, currentFolder)) {
            is NoteLink.External -> LinkTarget.External(link.url)
            is NoteLink.Invalid -> LinkTarget.Missing(destination)
            is NoteLink.LocalNote -> {
                val entity = dao.getByPath(link.folder, link.fileName) ?: findLinkFallback(link.fileName, destination)
                if (entity != null) LinkTarget.Note(entity.id) else LinkTarget.Missing(destination)
            }
        }
    }

    private suspend fun findLinkFallback(fileName: String, destination: String): NoteEntity? {
        val all = dao.getAll()
        val byFileName = all.filter { it.fileName.equals(fileName, ignoreCase = true) }
        if (byFileName.size == 1) return byFileName.single()
        val stem = fileName.removeSuffix(".md")
        return all.firstOrNull {
            it.title.equals(destination, ignoreCase = true) || it.title.equals(stem, ignoreCase = true)
        }
    }

    suspend fun importArchive(
        bytes: ByteArray,
        folder: String = "",
        conflict: ImportConflictStrategy = ImportConflictStrategy.KeepBoth,
    ): ArchiveImportResult = withContext(Dispatchers.IO) {
        val result = archive.import(bytes, folder, conflict)
        for (note in result.notes) {
            dao.upsert(note.meta.toEntity())
            indexNote(note)
            semanticIndex.requestIndex(note.meta.id)
        }
        refreshFolders()
        result
    }

    suspend fun search(rawQuery: String, limit: Int = 50): List<SearchResult> = withContext(Dispatchers.IO) {
        val terms = rawQuery.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (terms.isEmpty()) return@withContext emptyList()
        val matchQuery = SearchTokenizer.matchQuery(rawQuery) ?: return@withContext emptyList()
        val ids = runCatching { ftsDao.searchIds(matchQuery, limit) }.getOrDefault(emptyList())
        if (ids.isEmpty()) return@withContext emptyList()
        val entities = dao.getByIds(ids).associateBy { it.id }
        ids.mapNotNull { id -> entities[id] }.map { entity ->
            val content = store.read(entity.relPath)?.content ?: ""
            SearchResult(
                id = entity.id,
                title = entity.title,
                folder = entity.folder,
                tags = entity.tags,
                updatedAt = entity.updatedAt,
                snippet = SnippetBuilder.build(content, terms),
                highlightTerms = terms,
                titleMatched = terms.any { entity.title.contains(it, ignoreCase = true) },
            )
        }.sortedWith(compareByDescending<SearchResult> { it.titleMatched }.thenByDescending { it.updatedAt })
    }

    suspend fun searchAll(rawQuery: String): SearchOutcome = withContext(Dispatchers.IO) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return@withContext SearchOutcome(emptyList(), emptyList(), semanticIndex.isAvailable())
        val keyword = runCatching { search(query) }.getOrDefault(emptyList())
        val semanticAvailable = semanticIndex.isAvailable()
        val semantic = if (semanticAvailable) {
            runCatching { buildSemanticResults(query) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        SearchOutcome(keyword = keyword, semantic = semantic, semanticAvailable = semanticAvailable)
    }

    private suspend fun buildSemanticResults(query: String): List<SearchResult> {
        val hits = semanticIndex.search(query)
        if (hits.isEmpty()) return emptyList()
        return hits.mapNotNull { hit ->
            val entity = dao.getById(hit.noteId) ?: return@mapNotNull null
            SearchResult(
                id = entity.id,
                title = entity.title,
                folder = entity.folder,
                tags = entity.tags,
                updatedAt = entity.updatedAt,
                snippet = SnippetBuilder.build(hit.chunk.text, emptyList()),
                highlightTerms = emptyList(),
                titleMatched = false,
            )
        }
    }

    private suspend fun indexNote(note: Note) {
        ftsDao.deleteByNoteId(note.meta.id)
        ftsDao.insert(
            NoteFtsEntity(
                noteId = note.meta.id,
                title = SearchTokenizer.tokenize(note.meta.title + " " + note.meta.tags.joinToString(" ")),
                body = SearchTokenizer.tokenize(note.content),
            ),
        )
    }
}
