package com.privnote.app.core.settings

enum class ThemeMode { System, Light, Dark, Black }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
    val fontSizeSp: Int = 16,
    val lineHeightSp: Int = 26,
    val appLockEnabled: Boolean = false,
    val screenshotBlocked: Boolean = false,
)
