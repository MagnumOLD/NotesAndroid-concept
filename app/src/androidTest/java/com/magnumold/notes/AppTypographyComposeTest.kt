package com.magnumold.notes

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
        var style: TextStyle? = null
        composeRule.setContent {
            MaterialTheme {
                style = AppTypography.secondaryStyle()
            }
        }

        composeRule.runOnIdle {
            assertEquals(14.sp, requireNotNull(style).fontSize)
            assertEquals(20.sp, requireNotNull(style).lineHeight)
        }
    }
    @Test
    fun moduleBaseSizeChangesOnlyTheSelectedRoleAndKeepsTitleFixed() {
        var bodySize: TextStyle? = null
        var helperSize: TextStyle? = null
        var screenTitleSize: TextStyle? = null
        val bases = ModuleTextBaseConfiguration()
            .withBaseSize(AppModule.TASKS, ModuleTextRole.BODY, 20f)
            .withBaseSize(AppModule.TASKS, ModuleTextRole.HELPER, 11f)

        composeRule.setContent {
            MaterialTheme(typography = AppMaterialTypography) {
                ModuleTextScaleProvider(
                    module = AppModule.TASKS,
                    configuration = ModuleTextSizeConfiguration(),
                    baseConfiguration = bases
                ) {
                    bodySize = AppTypography.bodyStyle()
                    helperSize = AppTypography.helperStyle()
                    screenTitleSize = AppTypography.screenTitleStyle()
                }
            }
        }

        composeRule.runOnIdle {
            assertEquals(20.sp, requireNotNull(bodySize).fontSize)
            assertEquals(11.sp, requireNotNull(helperSize).fontSize)
            assertEquals(18.sp, requireNotNull(screenTitleSize).fontSize)
        }
    }

    @Test
    fun smallAndLargeModesAreCalculatedFromIndividualRoleBases() {
        var smallBody: TextStyle? = null
        var largeHelper: TextStyle? = null
        val bases = ModuleTextBaseConfiguration()
            .withBaseSize(AppModule.NOTES, ModuleTextRole.BODY, 20f)
            .withBaseSize(AppModule.NOTES, ModuleTextRole.HELPER, 12f)

        composeRule.setContent {
            MaterialTheme(typography = AppMaterialTypography) {
                ModuleTextScaleProvider(
                    module = AppModule.NOTES,
                    configuration = ModuleTextSizeConfiguration()
                        .withSize(AppModule.NOTES, ModuleTextSize.SMALL),
                    baseConfiguration = bases
                ) {
                    smallBody = AppTypography.bodyStyle()
                }
            }
        }
        composeRule.runOnIdle {
            assertEquals(19.sp, requireNotNull(smallBody).fontSize)
        }
    }

    @Test
    fun unifiedCardTypographySettingsChangeOnlyFontSizes() {
        var title: TextStyle? = null
        var secondary: TextStyle? = null
        composeRule.setContent {
            MaterialTheme(typography = AppMaterialTypography) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalUnifiedCardTypographySettings provides AppCardTypographySettings(19, 12)
                ) {
                    title = AppTypography.unifiedCardTitleStyle()
                    secondary = AppTypography.unifiedCardSecondaryStyle()
                }
            }
        }
        composeRule.runOnIdle {
            val titleStyle = requireNotNull(title)
            val secondaryStyle = requireNotNull(secondary)
            assertEquals(19.sp, titleStyle.fontSize)
            assertEquals(22.sp, titleStyle.lineHeight)
            assertEquals(FontWeight.Normal, titleStyle.fontWeight)
            assertEquals(12.sp, secondaryStyle.fontSize)
            assertEquals(20.sp, secondaryStyle.lineHeight)
            assertEquals(FontWeight.Normal, secondaryStyle.fontWeight)
        }
    }

    @Test
    fun unifiedCardTitleStyleIsFixedAndIndependentFromModuleTypography() {
        var style: TextStyle? = null
        val bases = ModuleTextBaseConfiguration()
            .withBaseSize(AppModule.PURCHASES, ModuleTextRole.CARD_PRIMARY, 24f)

        composeRule.setContent {
            MaterialTheme(typography = AppMaterialTypography) {
                ModuleTextScaleProvider(
                    module = AppModule.PURCHASES,
                    configuration = ModuleTextSizeConfiguration()
                        .withSize(AppModule.PURCHASES, ModuleTextSize.LARGE),
                    baseConfiguration = bases
                ) {
                    style = AppTypography.unifiedCardTitleStyle()
                }
            }
        }

        composeRule.runOnIdle {
            val actual = requireNotNull(style)
            assertEquals(16.sp, actual.fontSize)
            assertEquals(22.sp, actual.lineHeight)
            assertEquals(FontWeight.Normal, actual.fontWeight)
        }
    }

    @Test
    fun unifiedCardSecondaryStyleIsFixedAndIndependentFromModuleTypography() {
        var style: TextStyle? = null
        val bases = ModuleTextBaseConfiguration()
            .withBaseSize(AppModule.PURCHASES, ModuleTextRole.CARD_SECONDARY, 22f)

        composeRule.setContent {
            MaterialTheme(typography = AppMaterialTypography) {
                ModuleTextScaleProvider(
                    module = AppModule.PURCHASES,
                    configuration = ModuleTextSizeConfiguration()
                        .withSize(AppModule.PURCHASES, ModuleTextSize.LARGE),
                    baseConfiguration = bases
                ) {
                    style = AppTypography.unifiedCardSecondaryStyle()
                }
            }
        }

        composeRule.runOnIdle {
            val actual = requireNotNull(style)
            assertEquals(14.sp, actual.fontSize)
            assertEquals(20.sp, actual.lineHeight)
            assertEquals(FontWeight.Normal, actual.fontWeight)
        }
    }

    @Test
    fun largeModeUsesTheConfiguredBaseForEachRole() {
        var largeHelper: TextStyle? = null
        val bases = ModuleTextBaseConfiguration()
            .withBaseSize(AppModule.NOTES, ModuleTextRole.HELPER, 12f)

        composeRule.setContent {
            MaterialTheme(typography = AppMaterialTypography) {
                ModuleTextScaleProvider(
                    module = AppModule.NOTES,
                    configuration = ModuleTextSizeConfiguration()
                        .withSize(AppModule.NOTES, ModuleTextSize.LARGE),
                    baseConfiguration = bases
                ) {
                    largeHelper = AppTypography.helperStyle()
                }
            }
        }
        composeRule.runOnIdle {
            assertEquals(13.5.sp, requireNotNull(largeHelper).fontSize)
        }
    }

}
