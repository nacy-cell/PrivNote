package com.privnote.app.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.privnote.app.core.data.NoteRepository
import com.privnote.app.core.model.SearchResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: NoteRepository,
) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _results = MutableStateFlow<List<SearchResult>>(emptyList())
    val results: StateFlow<List<SearchResult>> = _results.asStateFlow()

    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    private val trigger = MutableStateFlow("")

    init {
        viewModelScope.launch {
            trigger.debounce(200).collectLatest { raw ->
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) {
                    _results.value = emptyList()
                    _searching.value = false
                    return@collectLatest
                }
                _searching.value = true
                _results.value = runCatching { repository.search(trimmed) }.getOrDefault(emptyList())
                _searching.value = false
            }
        }
    }

    fun onQueryChange(value: String) {
        _query.value = value
        trigger.value = value
        if (value.isBlank()) _results.value = emptyList()
    }
}
