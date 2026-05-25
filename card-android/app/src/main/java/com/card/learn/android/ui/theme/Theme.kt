package com.card.learn.android.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF667eea),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8E0FF),
    onPrimaryContainer = Color(0xFF1F0061),
    secondary = Color(0xFF764ba2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDDCFF),
    onSecondaryContainer = Color(0xFF2D004F),
    tertiary = Color(0xFF67C23A),
    onTertiary = Color.White,
    background = Color(0xFFF5F7FA),
    onBackground = Color(0xFF303133),
    surface = Color.White,
    onSurface = Color(0xFF303133),
    surfaceVariant = Color(0xFFF5F5F5),
    onSurfaceVariant = Color(0xFF606266),
    error = Color(0xFFF56C6C),
    onError = Color.White,
    outline = Color(0xFFDCDFE6)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF667eea),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4A5AC7),
    onPrimaryContainer = Color(0xFFE8E0FF),
    secondary = Color(0xFF764ba2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF5A3A86),
    onSecondaryContainer = Color(0xFFEDDCFF),
    tertiary = Color(0xFF67C23A),
    onTertiary = Color.White,
    background = Color(0xFF1A1A1A),
    onBackground = Color(0xFFE0E0E0),
    surface = Color(0xFF2D2D2D),
    onSurface = Color(0xFFE0E0E0),
    surfaceVariant = Color(0xFF3D3D3D),
    onSurfaceVariant = Color(0xFFB0B0B0),
    error = Color(0xFFF56C6C),
    onError = Color.White,
    outline = Color(0xFF505050)
)

@Composable
fun CardLearnTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.primary.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
