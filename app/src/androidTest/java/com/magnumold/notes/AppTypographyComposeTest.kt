package com.magnumold.notes

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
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
    fun secondaryStyleUsesTheSharedSecondaryTextSizeAndLineHeight() {
        val style = mutableStateOf(TextStyle.Default)
        composeRule.setContent {
            MaterialTheme {
                style.value = AppTypography.secondaryStyle()
            }
        }

        composeRule.runOnIdle {
            assertEquals(14.sp, style.value.fontSize)
            assertEquals(20.sp, style.value.lineHeight)
        }
    }
}
