package com.limpiafotos.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2C2C31),
    onSurfaceVariant = Color(0xFFA8A8AE),
    surfaceContainer = Color(0xFF17171A),
    surfaceContainerHigh = Color(0xFF26262B),
    surfaceContainerHighest = Color(0xFF1C1C20),
    secondaryContainer = Color(0xFF2C2C31),
    onSecondaryContainer = Color.White,
    outline = Color(0xFF4A4A50),
)

private val LightScheme = lightColorScheme(
    primary = Color.Black,
    onPrimary = Color.White,
    background = Color(0xFFF2F2F4),
    onBackground = Color.Black,
    surface = Color(0xFFF2F2F4),
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFE2E2E6),
    onSurfaceVariant = Color(0xFF5E5E66),
    surfaceContainer = Color(0xFFF7F7F9),
    surfaceContainerHigh = Color(0xFFFAFAFB),
    surfaceContainerHighest = Color.White,
    secondaryContainer = Color(0xFFE6E6EA),
    onSecondaryContainer = Color.Black,
    outline = Color(0xFFBDBDC4),
)

/** Tema minimalista en blanco y negro que sigue el modo oscuro del sistema. */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkScheme else LightScheme,
        content = content,
    )
}
