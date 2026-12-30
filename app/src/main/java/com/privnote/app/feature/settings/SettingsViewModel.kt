package com.privnote.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.privnote.app.core.ai.SemanticIndexManager
import com.privnote.app.core.settings.AppSettings
import com.privnote.app.core.settings.AppSettingsRepository
import com.privnote.app.core.settings.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: AppSettingsRepository,
    private val semanticIndex: SemanticIndexManager,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val semanticAvailable: Boolean = semanticIndex.isAvailable()

    private val _rebuilding = MutableStateFlow(false)
    val rebuilding: StateFlow<Boolean> = _rebuilding.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { repository.setDynamicColor(enabled) }
    }

    fun setFontSize(sizeSp: Int) {
        viewModelScope.launch { repository.setFontSize(sizeSp) }
    }

    fun setLineHeight(heightSp: Int) {
        viewModelScope.launch { repository.setLineHeight(heightSp) }
    }

    fun setScreenshotBlocked(enabled: Boolean) {
        viewModelScope.launch { repository.setScreenshotBlocked(enabled) }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            runCatching { repository.setPin(pin) }
                .onSuccess { _message.value = "应用锁已开启" }
                .onFailure { _message.value = "设置失败：${it.message ?: "未知错误"}" }
        }
    }

    fun disableAppLock(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = runCatching { repository.disableAppLock(pin) }.getOrDefault(false)
            if (!success) _message.value = "PIN 错误，无法关闭应用锁"
            onResult(success)
        }
    }

    fun rebuildSemanticIndex() {
        if (_rebuilding.value) return
        viewModelScope.launch {
            _rebuilding.value = true
            val result = runCatching { semanticIndex.rebuildAll() }
            _rebuilding.value = false
            _message.value = result.fold(
                { "语义索引已重建" },
                { "重建失败：${it.message ?: "未知错误"}" },
            )
        }
    }

    fun consumeMessage() {
        _message.value = null
    }
}
