package com.privnote.app.feature.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.privnote.app.core.data.FileNoteStore
import com.privnote.app.core.data.NoteRepository
import com.privnote.app.core.model.Note
import com.privnote.app.core.model.NoteText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

enum class EditorMode { Edit, Split, Preview }

data class EditorUiState(
    val loaded: Boolean = false,
    val missing: Boolean = false,
    val deleted: Boolean = false,
    val title: String = "",
    val content: String = "",
    val tags: List<String> = emptyList(),
    val folder: String = "",
    val pinned: Boolean = false,
    val mode: EditorMode = EditorMode.Edit,
    val words: Int = 0,
    val saved: Boolean = true,
    val draftRecovered: Boolean = false,
)

@HiltViewModel
class EditorViewModel @Inject constructor(
    private val repository: NoteRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val noteId: String = checkNotNull(savedStateHandle["noteId"])
    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()
    private val saveMutex = Mutex()
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var note: Note? = null
    private var draftJob: Job? = null
    private var saveJob: Job? = null

    init {
        viewModelScope.launch {
            val loaded = runCatching { repository.loadForEditing(noteId) }.getOrNull()
            if (loaded == null) {
                _state.update { it.copy(loaded = true, missing = true) }
                return@launch
            }
            note = loaded.note
            _state.value = EditorUiState(
                loaded = true,
                title = loaded.note.meta.title,
                content = loaded.note.content,
                tags = loaded.note.meta.tags,
                folder = loaded.note.meta.folder,
                pinned = loaded.note.meta.pinned,
                words = NoteText.wordCount(loaded.note.content),
                saved = !loaded.draftRecovered,
                draftRecovered = loaded.draftRecovered,
            )
            if (loaded.draftRecovered) scheduleSave()
        }
    }

    fun onTitleChange(value: String) {
        _state.update { it.copy(title = value, saved = false) }
        scheduleSave()
    }

    fun onContentChange(value: String) {
        _state.update { it.copy(content = value, words = NoteText.wordCount(value), saved = false) }
        scheduleSave()
    }

    fun cycleMode() {
        _state.update {
            it.copy(
                mode = when (it.mode) {
                    EditorMode.Edit -> EditorMode.Split
                    EditorMode.Split -> EditorMode.Preview
                    EditorMode.Preview -> EditorMode.Edit
                },
            )
        }
    }

    fun dismissDraftRecovered() {
        _state.update { it.copy(draftRecovered = false) }
    }

    fun setPinned(pinned: Boolean) {
        _state.update { it.copy(pinned = pinned, saved = false) }
        scheduleSave()
    }

    fun setFolder(folder: String) {
        _state.update { it.copy(folder = folder, saved = false) }
        scheduleSave()
    }

    fun setTags(raw: String) {
        val tags = raw.split(',', '，', ' ', '\n')
            .map { it.trim().trimStart('#') }
            .filter { it.isNotEmpty() }
            .distinct()
        _state.update { it.copy(tags = tags, saved = false) }
        scheduleSave()
    }

    fun delete() {
        viewModelScope.launch {
            persist()
            repository.trash(noteId)
            _state.update { it.copy(deleted = true) }
        }
    }

    fun flush() {
        if (note == null || !hasUnsavedChanges()) return
        persistScope.launch { persist() }
    }

    private fun scheduleSave() {
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            delay(250)
            runCatching { repository.saveDraft(noteId, _state.value.content) }
        }
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(800)
            persist()
        }
    }

    private fun hasUnsavedChanges(): Boolean {
        val current = note ?: return false
        val s = _state.value
        return current.content != s.content ||
            current.meta.title != s.title.ifBlank { FileNoteStore.DEFAULT_TITLE } ||
            current.meta.tags != s.tags ||
            current.meta.folder != s.folder ||
            current.meta.pinned != s.pinned
    }

    private suspend fun persist() {
        saveMutex.withLock {
            val current = note ?: return
            if (!hasUnsavedChanges()) {
                _state.update { it.copy(saved = true) }
                return
            }
            draftJob?.cancel()
            val snapshot = _state.value
            val updated = current.copy(
                meta = current.meta.copy(
                    title = snapshot.title.ifBlank { FileNoteStore.DEFAULT_TITLE },
                    folder = snapshot.folder,
                    tags = snapshot.tags,
                    pinned = snapshot.pinned,
                ),
                content = snapshot.content,
            )
            val saved = runCatching { repository.save(updated) }.getOrNull() ?: return
            note = saved
            val unsaved = hasUnsavedChanges()
            _state.update { it.copy(saved = !unsaved) }
        }
    }
}
