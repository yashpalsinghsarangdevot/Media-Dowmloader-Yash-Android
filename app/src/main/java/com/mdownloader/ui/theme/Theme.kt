package com.mdownloader.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme =
  darkColorScheme(
    primary = AccentCyan,
    onPrimary = Color(0xFF001F24),
    secondary = AccentCyanLight,
    onSecondary = Color(0xFF001F24),
    background = BackgroundPrimary,
    onBackground = TextWhite,
    surface = CardBackground,
    onSurface = TextWhite,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextLightGrey,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = Color(0xFF3D1619),
    onErrorContainer = Color(0xFFFFB4AB),
    outline = BorderWhite10,
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true,
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  MaterialTheme(colorScheme = DarkColorScheme, typography = Typography, content = content)
}
