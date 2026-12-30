package com.privnote.app.feature.notes

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.privnote.app.core.ai.SemanticIndexManager
import com.privnote.app.core.data.ArchiveImportResult
import com.privnote.app.core.data.ImportConflictStrategy
import com.privnote.app.core.data.NoteEntity
import com.privnote.app.core.data.NoteRepository
import com.privnote.app.core.data.NoteTemplate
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
    val folderCounts: Map<String, Int> = emptyMap(),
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

    val uiState: StateFlow<NotesUiState> =
        combine(repository.notes, repository.folders, filter) { notes, folders, selected ->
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
            val counts = mutableMapOf<String, Int>()
            for (note in notes) {
                if (note.folder.isEmpty()) continue
                var prefix = ""
                for (segment in note.folder.split('/')) {
                    prefix = if (prefix.isEmpty()) segment else "$prefix/$segment"
                    counts[prefix] = (counts[prefix] ?: 0) + 1
                }
            }
            NotesUiState(
                notes = visible,
                folders = folders,
                folderCounts = counts,
                tags = tags,
                filter = effective,
                loading = false,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState())

    init {
        viewModelScope.launch {
            runCatching { repository.purgeExpiredTrash() }
            runCatching { repository.syncFromDisk() }
            runCatching { semanticIndex.syncAll() }
        }
    }

    fun setFilter(value: NoteFilter) {
        filter.value = value
    }

    fun togglePinned(id: String, pinned: Boolean) {
        viewModelScope.launch {
            runCatching { repository.setPinned(id, !pinned) }
                .onFailure { _message.value = it.message ?: "操作失败" }
        }
    }

    fun moveNote(id: String, folder: String) {
        viewModelScope.launch {
            runCatching { repository.moveToFolder(id, folder) }
                .onSuccess {
                    _message.value = if (folder.isBlank()) "已移动到根目录" else "已移动到 $folder"
                }
                .onFailure { _message.value = it.message ?: "移动失败" }
        }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch {
            runCatching { repository.trash(id) }
                .onSuccess { _message.value = "已移入回收站" }
                .onFailure { _message.value = it.message ?: "删除失败" }
        }
    }

    fun createFolder(path: String, onResult: (String?) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { repository.createFolder(path) }
                .onSuccess {
                    _message.value = "已创建文件夹 $it"
                    onResult(it)
                }
                .onFailure {
                    _message.value = it.message ?: "无法创建文件夹"
                    onResult(null)
                }
        }
    }

    fun renameFolder(path: String, newName: String) {
        viewModelScope.launch {
            runCatching { repository.renameFolder(path, newName) }
                .onSuccess { target ->
                    _message.value = "已重命名为 ${target.substringAfterLast('/')}"
                    val selected = filter.value
                    if (selected is NoteFilter.Folder) {
                        val old = selected.path
                        val updated = when {
                            old == path -> target
                            old.startsWith("$path/") -> target + old.removePrefix(path)
                            else -> null
                        }
                        if (updated != null) filter.value = NoteFilter.Folder(updated)
                    }
                }
                .onFailure { _message.value = it.message ?: "重命名失败" }
        }
    }

    fun deleteFolder(path: String) {
        viewModelScope.launch {
            runCatching { repository.deleteFolder(path) }
                .onSuccess { count ->
                    _message.value = if (count > 0) {
                        "已删除文件夹，$count 篇笔记已移入回收站"
                    } else {
                        "已删除文件夹"
                    }
                    val selected = filter.value
                    if (selected is NoteFilter.Folder &&
                        (selected.path == path || selected.path.startsWith("$path/"))
                    ) {
                        filter.value = NoteFilter.All
                    }
                }
                .onFailure { _message.value = it.message ?: "删除文件夹失败" }
        }
    }

    fun createNote(onCreated: (String) -> Unit) {
        val folder = (uiState.value.filter as? NoteFilter.Folder)?.path.orEmpty()
        viewModelScope.launch {
            runCatching { repository.create(folder = folder) }
                .onSuccess { onCreated(it.meta.id) }
                .onFailure { _message.value = it.message ?: "无法创建笔记" }
        }
    }

    fun createFromTemplate(template: NoteTemplate, onCreated: (String) -> Unit) {
        val folder = (uiState.value.filter as? NoteFilter.Folder)?.path.orEmpty()
        viewModelScope.launch {
            runCatching { repository.create(title = template.title, body = template.body, folder = folder) }
                .onSuccess { onCreated(it.meta.id) }
                .onFailure { _message.value = it.message ?: "无法从模板创建笔记" }
        }
    }

    fun openDailyNote(onOpened: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { repository.openOrCreateDailyNote(java.time.LocalDate.now()) }
                .onSuccess { onOpened(it.note.meta.id) }
                .onFailure { _message.value = it.message ?: "无法打开今日笔记" }
        }
    }

    fun importFrom(uri: Uri, conflict: ImportConflictStrategy = ImportConflictStrategy.KeepBoth) {
        val folder = (uiState.value.filter as? NoteFilter.Folder)?.path.orEmpty()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("无法读取所选文件")
                    val imported = repository.importArchive(bytes, folder, conflict)
                    importSummary(imported)
                }.getOrElse { "导入失败：${it.message ?: "未知错误"}" }
            }
            _message.value = result
        }
    }

    private fun importSummary(result: ArchiveImportResult): String {
        if (result.imported == 0 && result.skippedDuplicates == 0) {
            return if (result.skipped > 0) {
                "没有可导入的 Markdown 内容，跳过 ${result.skipped} 项"
            } else {
                "没有可导入的 Markdown 内容"
            }
        }
        val parts = mutableListOf<String>()
        when {
            result.created > 0 && result.updated > 0 -> parts.add("新增 ${result.created} 篇，更新 ${result.updated} 篇")
            result.created > 0 -> parts.add("已导入 ${result.created} 篇笔记")
            result.updated > 0 -> parts.add("已更新 ${result.updated} 篇笔记")
        }
        if (result.skippedDuplicates > 0) parts.add("跳过 ${result.skippedDuplicates} 篇重复笔记")
        if (result.assets > 0) parts.add("含 ${result.assets} 个附件")
        if (result.skipped > 0) parts.add("跳过 ${result.skipped} 项")
        return parts.joinToString("，")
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
