package com.privnote.app

import android.app.Application
import com.privnote.app.core.ai.EmbeddingService
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class PrivNoteApp : Application() {
    @Inject
    lateinit var embeddingService: EmbeddingService

    private val releaseScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            releaseScope.launch { embeddingService.release() }
        }
    }
}
