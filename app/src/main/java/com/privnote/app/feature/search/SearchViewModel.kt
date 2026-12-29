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

data class SearchUiState(
    val results: List<SearchResult> = emptyList(),
    val searching: Boolean = false,
    val semanticAvailable: Boolean = true,
    val filterLabels: List<String> = emptyList(),
)

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: NoteRepository,
) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private val trigger = MutableStateFlow("")

    init {
        viewModelScope.launch {
            trigger.debounce(200).collectLatest { raw ->
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) {
                    _state.value = SearchUiState(semanticAvailable = _state.value.semanticAvailable)
                    return@collectLatest
                }
                _state.value = SearchUiState(searching = true, semanticAvailable = _state.value.semanticAvailable)
                val outcome = runCatching { repository.searchAll(trimmed) }.getOrNull()
                _state.value = if (outcome == null) {
                    SearchUiState(searching = false, semanticAvailable = _state.value.semanticAvailable)
                } else {
                    SearchUiState(
                        results = outcome.results,
                        searching = false,
                        semanticAvailable = outcome.semanticAvailable,
                        filterLabels = outcome.filterLabels,
                    )
                }
            }
        }
    }

    fun onQueryChange(value: String) {
        _query.value = value
        trigger.value = value
        if (value.isBlank()) _state.value = SearchUiState(semanticAvailable = _state.value.semanticAvailable)
    }
}
