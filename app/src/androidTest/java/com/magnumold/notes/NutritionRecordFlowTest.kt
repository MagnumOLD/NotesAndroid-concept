package com.magnumold.notes

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class NutritionRecordFlowTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun selectingProductAndSavingCreatesVisibleNutritionRecord() {
        val initial = Note(
            id = 91001L,
            title = "",
            blocks = listOf(NoteBlock()),
            updated = 1L,
            type = RecordType.NUTRITION
        )
        val product = NutritionProduct(
            id = 91002L,
            name = "Овсянка",
            caloriesPer100g = 370.0,
            proteinPer100g = 13.0,
            fatPer100g = 7.0,
            carbsPer100g = 62.0
        )
        val apple = NutritionProduct(91003L, "Яблоко", 52.0, 0.3, 0.2, 14.0)
        val currentNote = androidx.compose.runtime.mutableStateOf(initial)
        val changedNote = androidx.compose.runtime.mutableStateOf<Note?>(null)
        val saved = androidx.compose.runtime.mutableStateOf(false)

        composeRule.setContent {
            MaterialTheme {
                NutritionRecordEditor(
                    note = currentNote.value,
                    products = listOf(product, apple),
                    topBarColor = Color(0xFF202020),
                    addButtonColor = Color(0xFF4A90E2),
                    onBack = {},
                    onSaved = { saved.value = true },
                    onChange = { currentNote.value = it; changedNote.value = it },
                    onProductsChange = {}
                )
            }
        }

        composeRule.onNodeWithTag("nutrition-product-query").performTextInput("Овсянка")
        composeRule.onAllNodesWithText("Овсянка").get(1).performClick()
        composeRule.onNodeWithTag("nutrition-product-grams").performTextReplacement("50")
        composeRule.onNodeWithText("Добавить в запись").performClick()

        composeRule.runOnIdle {
            val created = requireNotNull(changedNote.value)
            assertTrue(saved.value)
            assertTrue(created.hasContent())
            assertEquals(1, created.nutritionItems.size)
            assertEquals("Овсянка", recordCardPrimaryText(created))
            assertEquals(50.0, created.nutritionGrams, 0.000001)
            assertEquals(185.0, created.nutritionCalories, 0.000001)
            assertEquals(6.5, created.nutritionProtein, 0.000001)
            assertEquals(3.5, created.nutritionFat, 0.000001)
            assertEquals(31.0, created.nutritionCarbs, 0.000001)

            val emptySnapshot = PersistenceSnapshot(
                notes = emptyList(),
                collections = emptyList(),
                archived = emptyList(),
                trash = emptyList()
            )
            val persistedSnapshot = RecordListOperations.create(emptySnapshot, null, created)
            val visibleNutritionRecords = ModuleVisibilityOperations.visibleRecords(
                persistedSnapshot.notes,
                ModuleConfiguration().enabled
            ).filter { it.type == RecordType.NUTRITION }

            assertEquals(listOf(created), visibleNutritionRecords)
        }

        composeRule.onNodeWithText("+ Создать приём пищи").performClick()
        composeRule.onNodeWithTag("nutrition-product-query").performTextInput("Яблоко")
        composeRule.onAllNodesWithText("Яблоко").get(1).performClick()
        composeRule.onNodeWithTag("nutrition-product-grams").performTextReplacement("100")
        composeRule.onNodeWithText("Добавить в запись").performClick()

        composeRule.runOnIdle {
            val updated = requireNotNull(changedNote.value)
            assertEquals(2, updated.nutritionItems.size)
            assertEquals(2, updated.nutritionItems.map { it.mealId }.distinct().size)
            assertEquals(setOf("Приём 1", "Приём 2"), updated.nutritionItems.map { it.mealName }.toSet())
            assertEquals(150.0, updated.nutritionGrams, 0.000001)
            assertEquals(237.0, updated.nutritionCalories, 0.000001)
            assertEquals("Овсянка\nЯблоко", recordCardPrimaryText(updated))
        }
    }
    @Test
    fun editorResetsDraftStateWhenSwitchingToAnotherNutritionRecord() {
        val first = Note(
            id = 92001L,
            title = "",
            blocks = listOf(NoteBlock()),
            updated = 1L,
            type = RecordType.NUTRITION
        )
        val second = NutritionCatalogOperations.withMealItems(
            Note(
                id = 92002L,
                title = "",
                blocks = listOf(NoteBlock()),
                updated = 2L,
                type = RecordType.NUTRITION
            ),
            listOf(
                NutritionCatalogOperations.createMealItem(
                    NutritionProduct(92003L, "Гречка", 343.0, 13.3, 3.4, 71.5),
                    80.0
                )
            )
        )
        val current = androidx.compose.runtime.mutableStateOf(first)

        composeRule.setContent {
            MaterialTheme {
                NutritionRecordEditor(
                    note = current.value,
                    products = emptyList(),
                    topBarColor = Color(0xFF202020),
                    addButtonColor = Color(0xFF4A90E2),
                    onBack = {},
                    onSaved = {},
                    onChange = {},
                    onProductsChange = {}
                )
            }
        }

        composeRule.onNodeWithText("Добавить продукты").assertExists()
        composeRule.runOnIdle { current.value = second }
        composeRule.onNodeWithText("Приём 1").assertExists()
        composeRule.onNodeWithText("Гречка").assertExists()
    }



    @Test
    fun nutritionReorderHandleFollowsSelectionAndUsesFortyDpTouchTarget() {
        val item = NutritionCatalogOperations.createMealItem(
            NutritionProduct(94002L, "Овсянка", 370.0, 13.0, 7.0, 62.0),
            50.0,
            id = "nutrition-item-94003",
            mealId = "breakfast",
            mealName = "Завтрак"
        )
        val initial = NutritionCatalogOperations.withMealItems(
            Note(
                id = 94001L,
                title = "",
                blocks = listOf(NoteBlock()),
                updated = 1L,
                type = RecordType.NUTRITION
            ),
            listOf(item)
        )
        val current = androidx.compose.runtime.mutableStateOf(initial)
        val handleTag = "nutrition-reorder-handle-${item.id}"

        composeRule.setContent {
            MaterialTheme {
                NutritionRecordEditor(
                    note = current.value,
                    products = emptyList(),
                    topBarColor = Color(0xFF202020),
                    addButtonColor = Color(0xFF4A90E2),
                    onBack = {},
                    onSaved = {},
                    onChange = { current.value = it },
                    onProductsChange = {}
                )
            }
        }

        // Long-pressing the grams field must not trigger product selection.
        composeRule.onNodeWithText("50").performTouchInput { longClick() }
        composeRule.onAllNodesWithTag(handleTag).assertCountEquals(0)
        val contentWidthWithoutHandle = composeRule.onNodeWithTag("nutrition-card-content-${item.id}")
            .fetchSemanticsNode().boundsInRoot.width

        composeRule.onNodeWithText("Овсянка").performTouchInput { longClick() }
        composeRule.onNodeWithTag(handleTag)
            .assertHeightIsEqualTo(40.dp)
            .assertWidthIsEqualTo(40.dp)
        val rowBounds = composeRule.onNodeWithTag("nutrition-card-row-${item.id}")
            .fetchSemanticsNode().boundsInRoot
        val handleBounds = composeRule.onNodeWithTag(handleTag).fetchSemanticsNode().boundsInRoot
        val contentWidthWithHandle = composeRule.onNodeWithTag("nutrition-card-content-${item.id}")
            .fetchSemanticsNode().boundsInRoot.width
        val expectedHandleRightInsetPx = with(composeRule.density) { 4.dp.toPx() }
        val expectedRailWidthPx = with(composeRule.density) { 48.dp.toPx() }
        composeRule.runOnIdle {
            assertEquals(expectedHandleRightInsetPx, rowBounds.right - handleBounds.right, 1f)
            assertEquals(expectedRailWidthPx, contentWidthWithoutHandle - contentWidthWithHandle, 1f)
        }

        // Deselecting the last selected product must also hide its handle.
        composeRule.onNodeWithText("Овсянка").performClick()
        composeRule.onAllNodesWithTag(handleTag).assertCountEquals(0)

        // The toolbar close action must clear both selection and handle state.
        composeRule.onNodeWithText("Овсянка").performTouchInput { longClick() }
        composeRule.onNodeWithContentDescription("Отменить выделение").performClick()
        composeRule.onAllNodesWithTag(handleTag).assertCountEquals(0)

        // Removing the selected product must not leave a stale handle behind.
        composeRule.onNodeWithText("Овсянка").performTouchInput { longClick() }
        composeRule.onNodeWithContentDescription("Удалить выбранные продукты").performClick()
        composeRule.onNodeWithText("Удалить").performClick()
        composeRule.onAllNodesWithTag(handleTag).assertCountEquals(0)
        composeRule.runOnIdle {
            assertTrue(current.value.nutritionItems.isEmpty())
        }
    }

    @Test
    fun selectingOneNutritionItemShowsReorderHandlesForEveryItem() {
        val first = NutritionCatalogOperations.createMealItem(
            NutritionProduct(94502L, "Овсянка", 370.0, 13.0, 7.0, 62.0),
            50.0,
            id = "nutrition-item-94503",
            mealId = "breakfast",
            mealName = "Завтрак"
        )
        val second = NutritionCatalogOperations.createMealItem(
            NutritionProduct(94504L, "Банан", 89.0, 1.1, 0.3, 22.8),
            100.0,
            id = "nutrition-item-94505",
            mealId = "breakfast",
            mealName = "Завтрак"
        )
        val initial = NutritionCatalogOperations.withMealItems(
            Note(
                id = 94501L,
                title = "",
                blocks = listOf(NoteBlock()),
                updated = 1L,
                type = RecordType.NUTRITION
            ),
            listOf(first, second)
        )
        val current = androidx.compose.runtime.mutableStateOf(initial)

        composeRule.setContent {
            MaterialTheme {
                NutritionRecordEditor(
                    note = current.value,
                    products = emptyList(),
                    topBarColor = Color(0xFF202020),
                    addButtonColor = Color(0xFF4A90E2),
                    onBack = {},
                    onSaved = {},
                    onChange = { current.value = it },
                    onProductsChange = {}
                )
            }
        }

        composeRule.onNodeWithText("Овсянка").performTouchInput { longClick() }

        composeRule.onNodeWithTag("nutrition-reorder-handle-${first.id}")
            .assertHeightIsEqualTo(40.dp)
            .assertWidthIsEqualTo(40.dp)
        composeRule.onNodeWithTag("nutrition-reorder-handle-${second.id}")
            .assertHeightIsEqualTo(40.dp)
            .assertWidthIsEqualTo(40.dp)
    }

    @Test
    fun collapsedNutritionCardKeepsStandardHeightAndFortyDpExpandTarget() {
        val note = Note(
            id = 93001L,
            title = "",
            blocks = listOf(NoteBlock()),
            updated = 1L,
            created = 1L,
            type = RecordType.NUTRITION
        )
        var measuredHeight = 0
        var expansionChanges = 0
        var cardClicks = 0

        composeRule.setContent {
            MaterialTheme {
                NoteRow(
                    note = note,
                    dark = false,
                    noteColors = emptyList(),
                    pinned = false,
                    selected = false,
                    onClick = { cardClicks++ },
                    onLongPress = {},
                    colorSwipeEnabled = false,
                    onChangeColor = {},
                    showDragHandle = false,
                    showSecondaryPreview = false,
                    onMeasuredHeight = { measuredHeight = it },
                    onNutritionExpansionChanged = { expansionChanges++ }
                )
            }
        }

        val expectedCollapsedHeight = with(composeRule.density) { 63.dp.roundToPx() }
        composeRule.runOnIdle {
            assertEquals(expectedCollapsedHeight, measuredHeight)
        }
        composeRule.onNodeWithTag("nutrition-expand-button")
            .assertHeightIsEqualTo(40.dp)
            .assertWidthIsEqualTo(40.dp)

        composeRule.onNodeWithTag("nutrition-expand-button").performClick()
        composeRule.runOnIdle {
            assertEquals(1, expansionChanges)
            assertTrue(measuredHeight > expectedCollapsedHeight)
        }

        composeRule.onNodeWithTag("nutrition-expand-button").performClick()
        composeRule.runOnIdle {
            assertEquals(2, expansionChanges)
            assertEquals(expectedCollapsedHeight, measuredHeight)
        }

        composeRule.onNodeWithText(nutritionDailyCardTitle(note.created)).performTouchInput { click() }
        composeRule.runOnIdle {
            assertEquals(1, cardClicks)
        }
    }

}
