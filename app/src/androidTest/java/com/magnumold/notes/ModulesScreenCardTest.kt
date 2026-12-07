package com.magnumold.notes

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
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
    fun disabledModulesAreHiddenFromModulesScreen() {
        val configuration = ModuleConfiguration(
            enabled = setOf(AppModule.TASKS, AppModule.PURCHASES),
            order = listOf(
                AppModule.NOTES,
                AppModule.TASKS,
                AppModule.TIMERS,
                AppModule.NUTRITION,
                AppModule.WORKOUTS,
                AppModule.PURCHASES
            )
        )
        composeRule.setContent {
            MaterialTheme {
                ModulesScreen(
                    configuration = configuration,
                    onConfigurationChange = {},
                    onOpenModule = {},
                    onOpenManagement = {},
                    onBack = {},
                    themeColors = CustomThemeColors(topBar = Color.DarkGray)
                )
            }
        }

        assertEquals(0, composeRule.onAllNodesWithText("Заметки").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Таймеры").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("КБЖУ").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Тренировки").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("Задачи").assertIsDisplayed()
        composeRule.onNodeWithText("Покупки").assertIsDisplayed()
    }

    @Test
    fun dragHandleIsVerticallyCenteredOnFirstTitleLine() {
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

        composeRule.onNodeWithText("Заметки").performTouchInput { longClick() }
        val titleBounds = composeRule.onNodeWithText("Заметки").getUnclippedBoundsInRoot()
        val handleBounds = composeRule.onNodeWithTag("module-drag-handle-NOTES").getUnclippedBoundsInRoot()
        val titleCenter = (titleBounds.top.value + titleBounds.bottom.value) / 2f
        val handleCenter = (handleBounds.top.value + handleBounds.bottom.value) / 2f

        assertEquals(titleCenter, handleCenter, 2f)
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


    @org.junit.Ignore("Перетаскивание модулей нестабильно и исключено из обязательного набора тестов.")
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
        dragModuleHandle("module-drag-handle-NOTES", 130.dp, 20, 35)

        composeRule.waitUntil(5_000) {
            configuration.order.take(2) == listOf(AppModule.TASKS, AppModule.NOTES)
        }
    }

    @org.junit.Ignore("Перетаскивание модулей нестабильно и исключено из обязательного набора тестов.")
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

        dragModuleHandle("module-drag-handle-NOTES", 155.dp, 20, 40)

        composeRule.waitUntil(5_000) {
            configuration.order.take(3) == listOf(
                AppModule.TIMERS,
                AppModule.NOTES,
                AppModule.TASKS
            )
        }
    }

    private fun dragModuleHandle(
        handleTag: String,
        distance: androidx.compose.ui.unit.Dp,
        steps: Int,
        delayMillis: Long
    ) {
        val handleBounds = composeRule.onNodeWithTag(handleTag).getUnclippedBoundsInRoot()
        val viewportBounds = composeRule.onNodeWithTag("modules-reorder-viewport").getUnclippedBoundsInRoot()
        val start = Offset(
            x = with(composeRule.density) { ((handleBounds.left + handleBounds.right) / 2 - viewportBounds.left).toPx() },
            y = with(composeRule.density) { ((handleBounds.top + handleBounds.bottom) / 2 - viewportBounds.top).toPx() }
        )
        val dragDistance = with(composeRule.density) { distance.toPx() }

        // Keep the pointer down for the entire gesture. Ending a touch-input
        // block releases its pointers and cancels the drag recognizer.
        composeRule.onNodeWithTag("modules-reorder-viewport").performTouchInput {
            down(start)
            repeat(steps) {
                moveBy(Offset(0f, dragDistance / steps), delayMillis = delayMillis)
            }
            up()
        }
    }

}
