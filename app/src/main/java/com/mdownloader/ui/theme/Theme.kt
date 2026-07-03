package com.mdownloader.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView

private val DarkColorScheme =
  darkColorScheme(
    primary = AccentCyan,
    onPrimary = BackgroundPrimary,
    secondary = AccentCyan,
    onSecondary = BackgroundPrimary,
    background = BackgroundPrimary,
    onBackground = TextWhite,
    surface = CardBackground,
    onSurface = TextLightGrey,
    surfaceVariant = CardBackground,
    onSurfaceVariant = TextLightGrey,
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true, // Force Dark Theme
  dynamicColor: Boolean = false, // Disable dynamic colors based on wallpaper
  content: @Composable () -> Unit,
) {
  val colorScheme = DarkColorScheme

  // Optional: Set status bar color
  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as Activity).window
      window.statusBarColor = colorScheme.background.toArgb()
    }
  }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
