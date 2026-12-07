package com.magnumold.notes

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class AppTypographyComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun allSecondaryDescriptionStylesUseTheSharedSizeAndLineHeight() {
        var styles: List<TextStyle>? = null
        composeRule.setContent {
            MaterialTheme {
                styles = listOf(
                    AppTypography.secondaryStyle(),
                    AppTypography.cardDescriptionStyle(),
                    AppTypography.screenDescriptionStyle()
                )
            }
        }

        composeRule.runOnIdle {
            requireNotNull(styles).forEach { style ->
                assertEquals(14.sp, style.fontSize)
                assertEquals(20.sp, style.lineHeight)
            }
        }
    }
}
