package com.privnote.app.feature.notes

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.privnote.app.core.ai.SemanticIndexManager
import com.privnote.app.core.data.NoteEntity
import com.privnote.app.core.data.NoteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface NoteFilter {
    data object All : NoteFilter
    data object Pinned : NoteFilter
    data class Folder(val path: String) : NoteFilter
    data class Tag(val name: String) : NoteFilter
}

data class NotesUiState(
    val notes: List<NoteEntity> = emptyList(),
    val folders: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val filter: NoteFilter = NoteFilter.All,
    val loading: Boolean = true,
)

@HiltViewModel
class NotesViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: NoteRepository,
    private val semanticIndex: SemanticIndexManager,
) : ViewModel() {
    private val filter = MutableStateFlow<NoteFilter>(NoteFilter.All)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val uiState: StateFlow<NotesUiState> = combine(repository.notes, filter) { notes, selected ->
        val folders = notes.map { it.folder }.filter { it.isNotEmpty() }.distinct().sorted()
        val tags = notes.flatMap { it.tags }.distinct().sorted()
        val effective = when (selected) {
            is NoteFilter.Folder -> if (selected.path in folders) selected else NoteFilter.All
            is NoteFilter.Tag -> if (selected.name in tags) selected else NoteFilter.All
            else -> selected
        }
        val visible = when (effective) {
            NoteFilter.All -> notes
            NoteFilter.Pinned -> notes.filter { it.pinned }
            is NoteFilter.Folder -> notes.filter { it.folder == effective.path }
            is NoteFilter.Tag -> notes.filter { it.tags.contains(effective.name) }
        }
        NotesUiState(
            notes = visible,
            folders = folders,
            tags = tags,
            filter = effective,
            loading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState())

    init {
        viewModelScope.launch {
            runCatching { repository.syncFromDisk() }
            runCatching { semanticIndex.syncAll() }
        }
    }

    fun setFilter(value: NoteFilter) {
        filter.value = value
    }

    fun togglePinned(id: String, pinned: Boolean) {
        viewModelScope.launch { repository.setPinned(id, !pinned) }
    }

    fun createNote(onCreated: (String) -> Unit) {
        val folder = (uiState.value.filter as? NoteFilter.Folder)?.path.orEmpty()
        viewModelScope.launch {
            val note = repository.create(folder = folder)
            onCreated(note.meta.id)
        }
    }

    fun importFrom(uri: Uri) {
        val folder = (uiState.value.filter as? NoteFilter.Folder)?.path.orEmpty()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("无法读取所选文件")
                    val imported = repository.importArchive(bytes, folder)
                    if (imported.imported == 0) {
                        "没有可导入的 Markdown 内容"
                    } else {
                        val suffix = if (imported.skipped > 0) "，跳过 ${imported.skipped} 项" else ""
                        "已导入 ${imported.imported} 篇笔记$suffix"
                    }
                }.getOrElse { "导入失败：${it.message ?: "未知错误"}" }
            }
            _message.value = result
        }
    }

    fun exportTo(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = repository.exportAllZip()
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("无法写入所选文件")
                    "已导出为 Zip 备份"
                }.getOrElse { "导出失败：${it.message ?: "未知错误"}" }
            }
            _message.value = result
        }
    }

    fun consumeMessage() {
        _message.value = null
    }
}
