package com.magnumold.notes

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class ModulesScreenCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun everyModuleUsesTheSharedRecordCardSurface() {
        composeRule.setContent {
            MaterialTheme {
                ModulesScreen(
                    configuration = ModuleConfiguration(),
                    onConfigurationChange = {},
                    onOpenModule = {},
                    onOpenManagement = {},
                    onBack = {},
                    themeColors = CustomThemeColors(topBar = Color.DarkGray)
                )
            }
        }

        AppModule.entries.filter { it != AppModule.ALL }.forEach { module ->
            composeRule.onNodeWithTag("module-card-${module.name}").assertIsDisplayed()
        }
        composeRule.onNodeWithText("Текст, списки и быстрые записи").assertIsDisplayed()
    }

    @Test
    fun tappingAnUnselectedEnabledModuleOpensThatModule() {
        var opened: AppModule? = null
        composeRule.setContent {
            MaterialTheme {
                ModulesScreen(
                    configuration = ModuleConfiguration(),
                    onConfigurationChange = {},
                    onOpenModule = { opened = it },
                    onOpenManagement = {},
                    onBack = {},
                    themeColors = CustomThemeColors(topBar = Color.DarkGray)
                )
            }
        }

        composeRule.onNodeWithText("Заметки").performClick()
        composeRule.runOnIdle {
            assertEquals(AppModule.NOTES, opened)
        }
    }
    @Test
    fun dragHandlesAreHiddenUntilSelectionModeLikeOnHome() {
        composeRule.setContent {
            MaterialTheme {
                ModulesScreen(
                    configuration = ModuleConfiguration(),
                    onConfigurationChange = {},
                    onOpenModule = {},
                    onOpenManagement = {},
                    onBack = {},
                    themeColors = CustomThemeColors(topBar = Color.DarkGray)
                )
            }
        }

        assertEquals(0, composeRule.onAllNodesWithTag("module-drag-handle-NOTES").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("Заметки").performTouchInput { longClick() }
        composeRule.onNodeWithTag("module-drag-handle-NOTES").assertIsDisplayed()
        composeRule.onNodeWithTag("module-drag-handle-TASKS").assertIsDisplayed()
    }


    @Test
    fun draggingOneModuleHandleChangesItsPersistedOrder() {
        var configuration by androidx.compose.runtime.mutableStateOf(ModuleConfiguration())
        composeRule.setContent {
            MaterialTheme {
                ModulesScreen(
                    configuration = configuration,
                    onConfigurationChange = { configuration = it },
                    onOpenModule = {},
                    onOpenManagement = {},
                    onBack = {},
                    themeColors = CustomThemeColors(topBar = Color.DarkGray)
                )
            }
        }

        composeRule.onNodeWithText("Заметки").performTouchInput { longClick() }
        composeRule.onNodeWithTag("module-drag-handle-NOTES").assertIsDisplayed()
        val dragDistance = with(composeRule.density) { 130.dp.toPx() }
        composeRule.onNodeWithTag("module-drag-handle-NOTES").performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, dragDistance / 20f), delayMillis = 35) }
            up()
        }

        composeRule.waitUntil(5_000) {
            configuration.order.take(2) == listOf(AppModule.TASKS, AppModule.NOTES)
        }
    }

    @Test
    fun draggingSelectedModulesMovesThemTogetherAndPreservesTheirRelativeOrder() {
        var configuration by androidx.compose.runtime.mutableStateOf(ModuleConfiguration())
        composeRule.setContent {
            MaterialTheme {
                ModulesScreen(
                    configuration = configuration,
                    onConfigurationChange = { configuration = it },
                    onOpenModule = {},
                    onOpenManagement = {},
                    onBack = {},
                    themeColors = CustomThemeColors(topBar = Color.DarkGray)
                )
            }
        }

        composeRule.onNodeWithText("Заметки").performTouchInput { longClick() }
        composeRule.onNodeWithText("Задачи").performClick()
        composeRule.onNodeWithTag("module-drag-handle-NOTES").assertIsDisplayed()

        val dragDistance = with(composeRule.density) { 155.dp.toPx() }
        composeRule.onNodeWithTag("module-drag-handle-NOTES").performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, dragDistance / 20f), delayMillis = 40) }
            up()
        }

        composeRule.waitUntil(5_000) {
            configuration.order.take(3) == listOf(
                AppModule.TIMERS,
                AppModule.NOTES,
                AppModule.TASKS
            )
        }
    }

}
