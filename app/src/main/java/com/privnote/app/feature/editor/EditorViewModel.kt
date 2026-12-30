package com.privnote.app.feature.editor

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.privnote.app.core.data.FileNames
import com.privnote.app.core.data.FileNoteStore
import com.privnote.app.core.data.LinkTarget
import com.privnote.app.core.data.NoteExportFormat
import com.privnote.app.core.data.NoteRepository
import com.privnote.app.core.model.Note
import com.privnote.app.core.model.NoteHistoryEntry
import com.privnote.app.core.model.NoteText
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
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
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject

enum class EditorMode { Live, Preview, Edit, Split }

data class HistoryPreview(val fileName: String, val content: String)

sealed interface LinkAction {
    data class OpenNote(val noteId: String) : LinkAction
    data class OpenExternal(val url: String) : LinkAction
    data class Missing(val destination: String) : LinkAction
}

data class EditorUiState(
    val loaded: Boolean = false,
    val missing: Boolean = false,
    val deleted: Boolean = false,
    val noteId: String = "",
    val title: String = "",
    val content: String = "",
    val tags: List<String> = emptyList(),
    val folder: String = "",
    val folders: List<String> = emptyList(),
    val pinned: Boolean = false,
    val mode: EditorMode = EditorMode.Preview,
    val words: Int = 0,
    val saved: Boolean = true,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val pendingImage: String? = null,
    val linkAction: LinkAction? = null,
    val focusLine: Int = -1,
    val highlightTerms: List<String> = emptyList(),
    val historyEntries: List<NoteHistoryEntry> = emptyList(),
    val historyPreview: HistoryPreview? = null,
    val draftRecovered: Boolean = false,
    val message: String? = null,
)

private val taskMarker = Regex("^(\\s*(?:[-*+]|\\d+\\.)\\s+)\\[([ xX])\\]")

@HiltViewModel
class EditorViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: NoteRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val noteId: String = checkNotNull(savedStateHandle["noteId"])
    private val startEdit: Boolean = savedStateHandle["edit"] ?: false
    private val startLine: Int = savedStateHandle["line"] ?: -1
    private val startHighlight: List<String> = (savedStateHandle.get<String>("highlight") ?: "")
        .split('\u001F')
        .filter { it.isNotBlank() }
    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()
    private val saveMutex = Mutex()
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var note: Note? = null
    private var draftJob: Job? = null
    private var saveJob: Job? = null
    private var deleting = false
    private val history = EditHistory()
    private var composing = false

    init {
        viewModelScope.launch {
            repository.folders.collect { folders ->
                _state.update { it.copy(folders = folders) }
            }
        }
        viewModelScope.launch {
            runCatching { repository.refreshFolders() }
        }
        viewModelScope.launch {
            val loaded = runCatching { repository.loadForEditing(noteId) }.getOrNull()
            if (loaded == null) {
                _state.update { it.copy(loaded = true, missing = true) }
                return@launch
            }
            note = loaded.note
            _state.update {
                it.copy(
                    loaded = true,
                    noteId = loaded.note.meta.id,
                    title = loaded.note.meta.title,
                    content = loaded.note.content,
                    tags = loaded.note.meta.tags,
                    folder = loaded.note.meta.folder,
                    pinned = loaded.note.meta.pinned,
                    mode = if (startEdit) EditorMode.Edit else EditorMode.Live,
                    focusLine = startLine,
                    highlightTerms = startHighlight,
                    words = NoteText.wordCount(loaded.note.content),
                    saved = !loaded.draftRecovered,
                    draftRecovered = loaded.draftRecovered,
                )
            }
            if (loaded.draftRecovered) scheduleSave()
        }
    }

    fun onTitleChange(value: String) {
        if (value == _state.value.title) return
        _state.update { it.copy(title = value, saved = false) }
        scheduleSave()
    }

    fun onContentChange(value: String, composing: Boolean = false) {
        val current = _state.value.content
        if (value == current) return
        val wasComposing = this.composing
        if (!wasComposing) {
            history.record(current, value, System.currentTimeMillis())
        }
        if (wasComposing && !composing) {
            history.breakCoalescing()
        }
        this.composing = composing
        applyContent(value)
    }

    fun undo() {
        if (deleting) return
        composing = false
        val restored = history.undo(_state.value.content) ?: return
        applyContent(restored)
    }

    fun redo() {
        if (deleting) return
        composing = false
        val restored = history.redo(_state.value.content) ?: return
        applyContent(restored)
    }

    fun setMode(mode: EditorMode) {
        _state.update { it.copy(mode = mode) }
    }

    fun toggleTask(lineIndex: Int) {
        val current = _state.value.content
        val lines = current.split('\n').toMutableList()
        if (lineIndex !in lines.indices) return
        val line = lines[lineIndex]
        val match = taskMarker.find(line) ?: return
        val markerStart = match.range.first + match.groupValues[1].length
        val replacement = if (match.groupValues[2] == " ") "x" else " "
        lines[lineIndex] = line.substring(0, markerStart) + "[$replacement]" + line.substring(match.range.last + 1)
        composing = false
        onContentChange(lines.joinToString("\n"))
    }

    private fun applyContent(value: String) {
        _state.update {
            it.copy(
                content = value,
                words = NoteText.wordCount(value),
                saved = false,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
            )
        }
        scheduleSave()
    }

    fun dismissDraftRecovered() {
        _state.update { it.copy(draftRecovered = false) }
    }

    fun importImage(uri: Uri) {
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { storeImage(uri) }
            }
            result.onSuccess { path ->
                _state.update { it.copy(pendingImage = path) }
            }.onFailure { error ->
                _state.update { it.copy(message = error.message ?: "插入图片失败") }
            }
        }
    }

    fun consumePendingImage() {
        _state.update { it.copy(pendingImage = null) }
    }

    fun onLinkClick(destination: String) {
        viewModelScope.launch {
            val folder = _state.value.folder
            val target = runCatching { repository.resolveLink(destination, folder) }.getOrNull()
            val action = when (target) {
                is LinkTarget.Note -> LinkAction.OpenNote(target.id)
                is LinkTarget.External -> LinkAction.OpenExternal(target.url)
                is LinkTarget.Missing, null -> LinkAction.Missing(destination)
            }
            _state.update { it.copy(linkAction = action) }
        }
    }

    fun consumeLinkAction() {
        _state.update { it.copy(linkAction = null) }
    }

    fun loadHistory() {
        viewModelScope.launch {
            val entries = runCatching { repository.listHistory(noteId) }.getOrDefault(emptyList())
            _state.update { it.copy(historyEntries = entries) }
        }
    }

    fun previewHistory(fileName: String) {
        viewModelScope.launch {
            val content = runCatching { repository.readHistory(noteId, fileName) }.getOrNull()
            if (content == null) {
                _state.update { it.copy(message = "无法读取该历史版本") }
            } else {
                _state.update { it.copy(historyPreview = HistoryPreview(fileName, content)) }
            }
        }
    }

    fun dismissHistoryPreview() {
        _state.update { it.copy(historyPreview = null) }
    }

    fun restoreHistory(fileName: String) {
        viewModelScope.launch {
            val result = runCatching { repository.restoreHistory(noteId, fileName) }
            val saved = result.getOrNull()
            if (saved == null) {
                _state.update {
                    it.copy(message = "恢复失败：${result.exceptionOrNull()?.message ?: "版本不存在"}")
                }
                return@launch
            }
            note = saved
            composing = false
            history.breakCoalescing()
            val entries = runCatching { repository.listHistory(noteId) }.getOrDefault(emptyList())
            _state.update {
                it.copy(
                    content = saved.content,
                    words = NoteText.wordCount(saved.content),
                    saved = true,
                    canUndo = history.canUndo,
                    canRedo = history.canRedo,
                    historyEntries = entries,
                    historyPreview = null,
                    message = "已恢复历史版本",
                )
            }
        }
    }

    fun exportNote(uri: Uri, format: NoteExportFormat) {
        viewModelScope.launch {
            val message = runCatching {
                val bytes = repository.exportNote(noteId, format) ?: error("笔记不存在")
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("无法写入所选文件")
                }
                "已导出为 .${format.extension}"
            }.getOrElse { "导出失败：${it.message ?: "未知错误"}" }
            _state.update { it.copy(message = message) }
        }
    }

    private suspend fun storeImage(uri: Uri): String {
        val resolver = context.contentResolver
        val displayName = queryDisplayName(uri) ?: uri.lastPathSegment ?: "image"
        val baseName = displayName.substringAfterLast('/').substringAfterLast('\\')
        val fileName = if (baseName.contains('.')) baseName else "$baseName.${extensionFor(resolver.getType(uri), baseName)}"
        val input = resolver.openInputStream(uri) ?: throw IOException("无法读取所选图片")
        val bytes = input.use { readBounded(it) }
        return repository.saveAttachment(noteId, fileName, bytes)
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    private fun extensionFor(mime: String?, name: String): String {
        val fromMime = when (mime?.lowercase()) {
            "image/jpeg", "image/jpg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "image/bmp", "image/x-ms-bmp" -> "bmp"
            "image/heic" -> "heic"
            "image/heif" -> "heif"
            else -> null
        }
        if (fromMime != null) return fromMime
        val extension = name.substringAfterLast('.', "").lowercase().filter { it.isLetterOrDigit() }
        return extension.ifEmpty { "png" }
    }

    private fun readBounded(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_IMAGE_BYTES) throw IOException("图片过大，上限 20MB")
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    fun setPinned(pinned: Boolean) {
        _state.update { it.copy(pinned = pinned, saved = false) }
        scheduleSave()
    }

    fun setFolder(folder: String) {
        _state.update { it.copy(folder = folder, saved = false) }
        scheduleSave()
    }

    fun createFolder(path: String) {
        viewModelScope.launch {
            runCatching { repository.createFolder(path) }
                .onFailure { _state.update { it.copy(message = it.message ?: "无法创建文件夹") } }
        }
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
            if (deleting) return@launch
            persist()
            deleting = true
            draftJob?.cancel()
            saveJob?.cancel()
            val result = runCatching { repository.trash(noteId) }
            if (result.isSuccess) {
                _state.update { it.copy(deleted = true) }
            } else {
                deleting = false
                _state.update { it.copy(message = result.exceptionOrNull()?.message ?: "删除失败") }
            }
        }
    }

    fun dismissMessage() {
        _state.update { it.copy(message = null) }
    }

    fun flush() {
        if (deleting || note == null || !hasUnsavedChanges()) return
        persistScope.launch { persist() }
    }

    private fun scheduleSave() {
        if (deleting) return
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
            current.meta.folder != FileNames.sanitizeFolder(s.folder) ||
            current.meta.pinned != s.pinned
    }

    private suspend fun persist() {
        saveMutex.withLock {
            if (deleting) return
            val current = note ?: return
            draftJob?.cancel()
            if (!hasUnsavedChanges()) {
                _state.update { it.copy(saved = true) }
                return
            }
            val snapshot = _state.value
            val updated = current.copy(
                meta = current.meta.copy(
                    title = snapshot.title.ifBlank { FileNoteStore.DEFAULT_TITLE },
                    folder = FileNames.sanitizeFolder(snapshot.folder),
                    tags = snapshot.tags,
                    pinned = snapshot.pinned,
                ),
                content = snapshot.content,
            )
            val saved = runCatching { repository.save(updated) }.getOrNull() ?: return
            note = saved
            val unsaved = hasUnsavedChanges()
            _state.update { state ->
                state.copy(
                    saved = !unsaved,
                    folder = if (state.folder == snapshot.folder) saved.meta.folder else state.folder,
                )
            }
        }
    }

    companion object {
        private const val MAX_IMAGE_BYTES = 20 * 1024 * 1024
    }
}
