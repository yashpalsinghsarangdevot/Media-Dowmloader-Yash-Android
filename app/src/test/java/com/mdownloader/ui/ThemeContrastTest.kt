package com.mdownloader.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.mdownloader.ui.theme.DarkColorScheme
import com.mdownloader.ui.theme.DarkExtendedColors
import com.mdownloader.ui.theme.LightColorScheme
import com.mdownloader.ui.theme.LightExtendedColors
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = fg.luminance().toDouble()
        val l2 = bg.luminance().toDouble()
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun `DarkColorScheme meets WCAG AA contrast ratios`() {
        assertTrue("Dark background should be dark", DarkColorScheme.background.luminance() < 0.1f)
        assertTrue(contrastRatio(DarkColorScheme.onBackground, DarkColorScheme.background) >= 7.0)
        assertTrue(contrastRatio(DarkColorScheme.onSurface, DarkColorScheme.surface) >= 7.0)
        assertTrue(contrastRatio(DarkColorScheme.onSurfaceVariant, DarkColorScheme.surface) >= 4.5)
        assertTrue(contrastRatio(DarkColorScheme.onPrimary, DarkColorScheme.primary) >= 4.5)
        assertTrue(contrastRatio(DarkExtendedColors.success, DarkColorScheme.surface) >= 4.5)
        assertTrue(contrastRatio(DarkColorScheme.error, DarkColorScheme.surface) >= 4.5)
    }

    @Test
    fun `LightColorScheme meets WCAG AA contrast ratios`() {
        assertTrue("Light background should be light", LightColorScheme.background.luminance() > 0.85f)
        assertTrue(contrastRatio(LightColorScheme.onBackground, LightColorScheme.background) >= 7.0)
        assertTrue(contrastRatio(LightColorScheme.onSurface, LightColorScheme.surface) >= 7.0)
        assertTrue(contrastRatio(LightColorScheme.onSurfaceVariant, LightColorScheme.surface) >= 4.5)
        assertTrue(contrastRatio(LightColorScheme.onPrimary, LightColorScheme.primary) >= 4.5)
        assertTrue(contrastRatio(LightExtendedColors.success, LightColorScheme.surface) >= 4.5)
        assertTrue(contrastRatio(LightExtendedColors.onSuccessContainer, LightExtendedColors.successContainer) >= 4.5)
        assertTrue(contrastRatio(LightColorScheme.error, LightColorScheme.surface) >= 4.5)
    }
}
