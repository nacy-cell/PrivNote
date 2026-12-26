package com.privnote.app

import android.app.Application
import com.privnote.app.core.ai.EmbeddingService
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class PrivNoteApp : Application() {
    @Inject
    lateinit var embeddingService: EmbeddingService

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            embeddingService.release()
        }
    }
}
