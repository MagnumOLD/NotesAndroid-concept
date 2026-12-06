package com.magnumold.notes

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class AppColorsTest {
    @Test
    fun lightAndDarkThemesUseConsistentSemanticColors() {
        val light = appColorsForTheme(false, ThemeColorSets().light)
        val dark = appColorsForTheme(true, ThemeColorSets().dark)

        assertEquals(Color.Black, light.primaryText)
        assertEquals(Color.White, dark.primaryText)
        assertEquals(Color(0xFF4CAF50), light.inProgress)
        assertEquals(Color(0xFF4CAF50), dark.inProgress)
        assertEquals(Color(0xFF26734D), light.success)
        assertEquals(Color(0xFF86C99A), dark.success)
        assertEquals(Color(0xFFC4C4CA), light.divider)
        assertEquals(Color(0xFF282828), dark.divider)
        assertEquals(Color(0xFFFCFCFC), light.background)
        assertEquals(Color.White, light.surface)
        assertEquals(defaultCustomThemeColors.topBar, light.surfaceVariant)
        assertEquals(Color.Black, dark.background)
        assertEquals(Color.Black, dark.surface)
        assertEquals(ThemeColorSets().dark.topBar, dark.surfaceVariant)
    }

    @Test
    fun accentFollowsTheExistingUserThemeColor() {
        val customAccent = Color(0xFF345678)
        val theme = ThemeColorSets().copy(
            light = ThemeColorSets().light.copy(addButton = customAccent)
        )

        assertEquals(customAccent, appColorsForTheme(false, theme.light).accent)
    }

    @Test
    fun secondaryAndMutedTextShareOneDefinedColorFamily() {
        val colors = appColorsForTheme(false, ThemeColorSets().light)

        assertEquals(Color(0xFF8E8E93), colors.secondaryText)
        assertEquals(colors.secondaryText.copy(alpha = 0.65f), colors.mutedText)
    }

    @Test
    fun recordStatusesUseTheSameSemanticColorsEverywhere() {
        val colors = appColorsForTheme(true, ThemeColorSets().dark)

        assertEquals(colors.secondaryText, recordStatusColor(RecordStatus.WAITING, colors))
        assertEquals(colors.inProgress, recordStatusColor(RecordStatus.IN_PROGRESS, colors))
        assertEquals(colors.warning, recordStatusColor(RecordStatus.PAUSED, colors))
        assertEquals(colors.success, recordStatusColor(RecordStatus.COMPLETED, colors))
        assertEquals(colors.mutedText, recordStatusColor(RecordStatus.CANCELLED, colors))
        assertEquals(colors.error, recordStatusColor(RecordStatus.MISSED, colors))
    }
}
