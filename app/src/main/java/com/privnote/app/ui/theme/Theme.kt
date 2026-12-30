package com.privnote.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.privnote.app.core.settings.AppSettings
import com.privnote.app.core.settings.ThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F6E5A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA6F2D9),
    onPrimaryContainer = Color(0xFF002117),
    secondary = Color(0xFF4B635A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDE8DC),
    onSecondaryContainer = Color(0xFF082018),
    surface = Color(0xFFF6FBF7),
    onSurface = Color(0xFF171D1A),
    surfaceVariant = Color(0xFFDBE5DF),
    onSurfaceVariant = Color(0xFF3F4945),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AD5BD),
    onPrimary = Color(0xFF00382C),
    primaryContainer = Color(0xFF005142),
    onPrimaryContainer = Color(0xFFA6F2D9),
    secondary = Color(0xFFB2CCC0),
    onSecondary = Color(0xFF1E352D),
    secondaryContainer = Color(0xFF344C43),
    onSecondaryContainer = Color(0xFFCDE8DC),
    surface = Color(0xFF0F1512),
    onSurface = Color(0xFFDEE4E0),
    surfaceVariant = Color(0xFF3F4945),
    onSurfaceVariant = Color(0xFFBFC9C3),
)

private val BlackColors = darkColorScheme(
    primary = Color(0xFF8AD5BD),
    onPrimary = Color(0xFF00382C),
    primaryContainer = Color(0xFF005142),
    onPrimaryContainer = Color(0xFFA6F2D9),
    secondary = Color(0xFFB2CCC0),
    onSecondary = Color(0xFF1E352D),
    secondaryContainer = Color(0xFF344C43),
    onSecondaryContainer = Color(0xFFCDE8DC),
    tertiary = Color(0xFFD9C3F5),
    onTertiary = Color(0xFF38285A),
    tertiaryContainer = Color(0xFF4A3D66),
    onTertiaryContainer = Color(0xFFEBDDFF),
    background = Color.Black,
    surface = Color.Black,
    onSurface = Color(0xFFE6E6E6),
    surfaceVariant = Color(0xFF1F1F22),
    onSurfaceVariant = Color(0xFFB5B5BA),
    outlineVariant = Color(0xFF3A3A3E),
)

@Composable
fun PrivNoteTheme(
    settings: AppSettings = AppSettings(),
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (settings.themeMode) {
        ThemeMode.System -> systemDark
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
        ThemeMode.Black -> true
    }
    val blackTheme = settings.themeMode == ThemeMode.Black
    val colorScheme = when {
        blackTheme -> BlackColors
        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    val base = Typography()
    val typography = base.copy(
        bodyLarge = base.bodyLarge.copy(
            fontSize = settings.fontSizeSp.sp,
            lineHeight = settings.lineHeightSp.sp,
        ),
        bodyMedium = base.bodyMedium.copy(
            fontSize = (settings.fontSizeSp - 1).coerceAtLeast(12).sp,
            lineHeight = (settings.lineHeightSp - 4).coerceAtLeast(16).sp,
        ),
    )
    MaterialTheme(colorScheme = colorScheme, typography = typography, content = content)
}
