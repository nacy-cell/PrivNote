package com.privnote.app.core.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsStore by preferencesDataStore(name = "settings")

@Singleton
class AppSettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val store get() = context.settingsStore

    val settings: Flow<AppSettings> = store.data.map { prefs ->
        AppSettings(
            themeMode = prefs[THEME_MODE]?.let { name ->
                runCatching { ThemeMode.valueOf(name) }.getOrNull()
            } ?: ThemeMode.System,
            dynamicColor = prefs[DYNAMIC_COLOR] ?: true,
            fontSizeSp = (prefs[FONT_SIZE] ?: 16).coerceIn(13, 22),
            lineHeightSp = (prefs[LINE_HEIGHT] ?: 26).coerceIn(20, 34),
            appLockEnabled = prefs[APP_LOCK_ENABLED] ?: false,
            screenshotBlocked = prefs[SCREENSHOT_BLOCKED] ?: false,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        store.edit { it[DYNAMIC_COLOR] = enabled }
    }

    suspend fun setFontSize(sizeSp: Int) {
        store.edit { it[FONT_SIZE] = sizeSp.coerceIn(13, 22) }
    }

    suspend fun setLineHeight(heightSp: Int) {
        store.edit { it[LINE_HEIGHT] = heightSp.coerceIn(20, 34) }
    }

    suspend fun setScreenshotBlocked(enabled: Boolean) {
        store.edit { it[SCREENSHOT_BLOCKED] = enabled }
    }

    suspend fun setPin(pin: String) {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash(pin, salt)
        store.edit {
            it[PIN_SALT] = salt
            it[PIN_HASH] = hash
            it[APP_LOCK_ENABLED] = true
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val prefs = store.data.first()
        val salt = prefs[PIN_SALT] ?: return false
        val hash = prefs[PIN_HASH] ?: return false
        return PinHasher.verify(pin, salt, hash)
    }

    suspend fun disableAppLock(pin: String): Boolean {
        if (!verifyPin(pin)) return false
        store.edit {
            it[APP_LOCK_ENABLED] = false
            it.remove(PIN_HASH)
            it.remove(PIN_SALT)
        }
        return true
    }

    companion object {
        private val THEME_MODE = stringPreferencesKey("theme_mode")
        private val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        private val FONT_SIZE = intPreferencesKey("font_size_sp")
        private val LINE_HEIGHT = intPreferencesKey("line_height_sp")
        private val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        private val SCREENSHOT_BLOCKED = booleanPreferencesKey("screenshot_blocked")
        private val PIN_SALT = stringPreferencesKey("pin_salt")
        private val PIN_HASH = stringPreferencesKey("pin_hash")
    }
}
