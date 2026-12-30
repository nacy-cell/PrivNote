package com.privnote.app.core.settings

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LockManager @Inject constructor(
    private val settingsRepository: AppSettingsRepository,
) {
    private val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private val _initialized = MutableStateFlow(false)
    val initialized: StateFlow<Boolean> = _initialized.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var lockJob: Job? = null

    suspend fun initialize() {
        val enabled = settingsRepository.settings.first().appLockEnabled
        _locked.value = enabled
        _initialized.value = true
    }

    fun onAppBackgrounded() {
        if (_locked.value) return
        lockJob?.cancel()
        lockJob = scope.launch {
            delay(LOCK_DELAY_MS)
            val enabled = runCatching { settingsRepository.settings.first().appLockEnabled }.getOrDefault(false)
            if (enabled && !_locked.value) {
                _locked.value = true
            }
        }
    }

    fun onAppForegrounded() {
        lockJob?.cancel()
        lockJob = null
    }

    suspend fun unlock(pin: String): Boolean {
        if (!settingsRepository.verifyPin(pin)) return false
        _locked.value = false
        return true
    }

    companion object {
        private const val LOCK_DELAY_MS = 30_000L
    }
}
