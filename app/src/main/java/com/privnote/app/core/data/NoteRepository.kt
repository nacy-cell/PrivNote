package com.privnote.app.core.data

import com.privnote.app.core.model.Note
import com.privnote.app.core.model.TrashedNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class LoadedNote(
    val note: Note,
    val draftRecovered: Boolean,
)

@Singleton
class NoteRepository @Inject constructor(
    private val store: FileNoteStore,
    private val dao: NoteDao,
) {
    val notes: Flow<List<NoteEntity>> = dao.observeAll()

    suspend fun syncFromDisk() = withContext(Dispatchers.IO) {
        val entities = store.scan().map { it.meta.toEntity() }
        dao.replaceAll(entities)
    }

    suspend fun create(
        title: String = FileNoteStore.DEFAULT_TITLE,
        body: String = "",
        folder: String = "",
        tags: List<String> = emptyList(),
    ): Note = withContext(Dispatchers.IO) {
        val note = store.create(title = title, body = body, folder = folder, tags = tags)
        dao.upsert(note.meta.toEntity())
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
        val cleanFolder = FileNames.sanitizeFolder(note.meta.folder)
        val desiredFileName = FileNames.fileNameFor(note.meta.title)
        val needsRelocate = cleanFolder != note.meta.folder ||
            desiredFileName != note.meta.fileName ||
            !File(store.notesDir, note.meta.relPath).isFile
        val saved = if (needsRelocate) {
            store.relocate(note, cleanFolder, note.meta.title)
        } else {
            store.save(note)
        }
        store.clearDraft(saved.meta.id)
        dao.upsert(saved.meta.toEntity())
        saved
    }

    suspend fun saveDraft(id: String, body: String) = withContext(Dispatchers.IO) {
        store.saveDraft(id, body)
    }

    suspend fun clearDraft(id: String) = withContext(Dispatchers.IO) {
        store.clearDraft(id)
    }

    suspend fun setPinned(id: String, pinned: Boolean) = withContext(Dispatchers.IO) {
        val note = load(id) ?: return@withContext
        val saved = store.save(note.copy(meta = note.meta.copy(pinned = pinned)))
        dao.upsert(saved.meta.toEntity())
    }

    suspend fun trash(id: String) = withContext(Dispatchers.IO) {
        val entity = dao.getById(id)
        val note = if (entity != null) store.read(entity.relPath) else null
        if (note != null) store.trash(note) else store.clearDraft(id)
        dao.deleteById(id)
    }

    suspend fun listTrash(): List<TrashedNote> = withContext(Dispatchers.IO) {
        store.listTrash()
    }

    suspend fun restore(trashPath: String) = withContext(Dispatchers.IO) {
        val restored = store.restore(trashPath) ?: throw IOException("无法恢复：$trashPath")
        dao.upsert(restored.meta.toEntity())
    }

    suspend fun deleteForever(trashPath: String) = withContext(Dispatchers.IO) {
        store.deleteForever(trashPath)
    }

    suspend fun emptyTrash() = withContext(Dispatchers.IO) {
        store.emptyTrash()
    }
}
