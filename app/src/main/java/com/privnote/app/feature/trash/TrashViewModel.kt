package com.privnote.app.feature.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.privnote.app.core.data.NoteRepository
import com.privnote.app.core.model.TrashedNote
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TrashViewModel @Inject constructor(
    private val repository: NoteRepository,
) : ViewModel() {
    private val _items = MutableStateFlow<List<TrashedNote>>(emptyList())
    val items: StateFlow<List<TrashedNote>> = _items.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _items.value = runCatching { repository.listTrash() }.getOrDefault(emptyList())
        }
    }

    fun restore(item: TrashedNote) {
        viewModelScope.launch {
            runCatching { repository.restore(item.trashPath) }
            refresh()
        }
    }

    fun deleteForever(item: TrashedNote) {
        viewModelScope.launch {
            runCatching { repository.deleteForever(item.trashPath) }
            refresh()
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            runCatching { repository.emptyTrash() }
            refresh()
        }
    }
}
