package com.privnote.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.privnote.app.core.settings.AppSettings
import com.privnote.app.core.settings.AppSettingsRepository
import com.privnote.app.core.settings.LockManager
import com.privnote.app.feature.lock.LockScreen
import com.privnote.app.ui.navigation.PrivNoteNavHost
import com.privnote.app.ui.theme.PrivNoteTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var settingsRepository: AppSettingsRepository

    @Inject
    lateinit var lockManager: LockManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch { lockManager.initialize() }
        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            val locked by lockManager.locked.collectAsStateWithLifecycle()
            val initialized by lockManager.initialized.collectAsStateWithLifecycle()
            LaunchedEffect(settings.screenshotBlocked) {
                if (settings.screenshotBlocked) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
            PrivNoteTheme(settings) {
                when {
                    !initialized -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                    )
                    locked -> LockScreen(onUnlock = lockManager::unlock)
                    else -> PrivNoteNavHost()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        lockManager.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        lockManager.onAppBackgrounded()
    }
}
