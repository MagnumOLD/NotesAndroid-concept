package com.magnumold.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NutritionCatalogOperationsTest {
    private val buckwheat = NutritionProduct(10L, "Гречка", 343.0, 13.3, 3.4, 71.5)
    @Test fun mealItemCalculatesMacrosFromProductPerHundredGrams() {
        val i = NutritionCatalogOperations.createMealItem(buckwheat, 150.0)
        assertEquals(514.5, i.calories, 0.000001); assertEquals(19.95, i.protein, 0.000001)
        assertEquals(5.1, i.fat, 0.000001); assertEquals(107.25, i.carbs, 0.000001)
    }
    @Test fun changingGramsRecalculatesFromFrozenProductValues() {
        val a = NutritionCatalogOperations.createMealItem(buckwheat, 100.0)
        val b = NutritionCatalogOperations.updateGrams(a, 250.0)
        assertEquals(857.5, b.calories, 0.000001); assertEquals(a.productName, b.productName); assertEquals(a.id, b.id)
        assertEquals(a.mealId, b.mealId); assertEquals(a.mealName, b.mealName)
    }
    @Test fun separateMealsKeepTheirProductsAndShareDailyTotals() {
        val breakfastId = "breakfast"
        val lunchId = "lunch"
        val breakfast = NutritionCatalogOperations.createMealItem(buckwheat, 100.0, mealId = breakfastId, mealName = "Завтрак")
        val lunch = NutritionCatalogOperations.createMealItem(buckwheat, 200.0, mealId = lunchId, mealName = "Обед")
        val note = NutritionCatalogOperations.withMealItems(
            Note(2L, "", emptyList(), 1L, type = RecordType.NUTRITION), listOf(breakfast, lunch)
        )
        val groups = note.nutritionItems.groupBy { it.mealId }
        assertEquals(setOf(breakfastId, lunchId), groups.keys)
        assertEquals("Завтрак", groups.getValue(breakfastId).single().mealName)
        assertEquals("Обед", groups.getValue(lunchId).single().mealName)
        assertEquals(300.0, note.nutritionGrams, 0.000001)
        assertEquals(1029.0, note.nutritionCalories, 0.000001)
    }
    @Test fun reorderingIsAllowedOnlyWithinTheSameMeal() {
        val breakfastFirst = NutritionCatalogOperations.createMealItem(
            buckwheat, 100.0, id = "breakfast-1", mealId = "breakfast", mealName = "Завтрак"
        )
        val breakfastSecond = NutritionCatalogOperations.createMealItem(
            buckwheat, 80.0, id = "breakfast-2", mealId = "breakfast", mealName = "Завтрак"
        )
        val lunch = NutritionCatalogOperations.createMealItem(
            buckwheat, 120.0, id = "lunch-1", mealId = "lunch", mealName = "Обед"
        )
        val items = listOf(breakfastFirst, breakfastSecond, lunch)

        assertTrue(NutritionCatalogOperations.canReorderWithinMeal(items, "breakfast-1", "breakfast-2"))
        assertFalse(NutritionCatalogOperations.canReorderWithinMeal(items, "breakfast-2", "lunch-1"))
        assertFalse(NutritionCatalogOperations.canReorderWithinMeal(items, "lunch-1", "breakfast-2"))
        assertFalse(NutritionCatalogOperations.canReorderWithinMeal(items, "missing", "breakfast-1"))
        assertFalse(NutritionCatalogOperations.canReorderWithinMeal(items, "breakfast-1", "missing"))
    }

    @Test fun mealTotalsAndNoteFieldsStayInSync() {
        val items = listOf(NutritionCatalogOperations.createMealItem(buckwheat, 150.0), NutritionCatalogOperations.createMealItem(buckwheat, 50.0))
        val note = NutritionCatalogOperations.withMealItems(Note(1L, "", emptyList(), 1L, type = RecordType.NUTRITION), items)
        assertEquals(200.0, note.nutritionGrams, 0.000001); assertEquals(686.0, note.nutritionCalories, 0.000001)
        assertEquals(26.6, note.nutritionProtein, 0.000001); assertEquals(2, note.nutritionItems.size); assertTrue(note.hasContent())
    }
    @Test fun productImportDeduplicatesExactProductsAndKeepsDifferentValues() {
        val changed = buckwheat.copy(id = 11L, caloriesPer100g = 350.0)
        val merged = NutritionCatalogOperations.mergeProducts(listOf(buckwheat), listOf(buckwheat.copy(id = 12L), changed))
        assertEquals(2, merged.size); assertEquals(350.0, merged.last().caloriesPer100g, 0.0); assertEquals(2, merged.map { it.id }.toSet().size)
    }
    @Test fun backupRoundTripsMealContentsAndTheReusableProductCatalog() {
        val item = NutritionCatalogOperations.createMealItem(buckwheat, 175.0, mealId = "breakfast", mealName = "Завтрак")
        val secondItem = NutritionCatalogOperations.createMealItem(buckwheat, 80.0, mealId = "lunch", mealName = "Обед")
        val meal = NutritionCatalogOperations.withMealItems(
            Note(50L, "", emptyList(), 1L, type = RecordType.NUTRITION), listOf(item, secondItem)
        )
        val raw = createBackupJson(
            items = listOf(meal), collections = emptyList(), archived = emptyList(), trash = emptyList(),
            nutritionProducts = listOf(buckwheat)
        )
        assertEquals(17, org.json.JSONObject(raw).optInt("version"))
        val parsed = parseBackupJson(raw)
        assertEquals(listOf(buckwheat), parsed.nutritionProducts)
        assertEquals(listOf(item, secondItem), parsed.notes.single().nutritionItems)
    }

    @Test fun legacyMealItemsWithoutGroupingFieldsLoadAsOneDefaultMeal() {
        val legacy = org.json.JSONArray().put(
            org.json.JSONObject()
                .put("id", "old-item")
                .put("productId", 10L)
                .put("productName", "Гречка")
                .put("grams", 100.0)
                .put("caloriesPer100g", 343.0)
                .put("proteinPer100g", 13.3)
                .put("fatPer100g", 3.4)
                .put("carbsPer100g", 71.5)
        )
        val parsed = NutritionCatalogOperations.parseMealItems(legacy).single()
        assertEquals("legacy-meal", parsed.mealId)
        assertEquals("Приём 1", parsed.mealName)
    }

    @Test fun productAndMealItemsRoundTripThroughJson() {
        val item = NutritionCatalogOperations.createMealItem(buckwheat, 80.0)
        assertEquals(listOf(buckwheat), NutritionCatalogOperations.parseProducts(NutritionCatalogOperations.productsToJson(listOf(buckwheat))))
        assertEquals(item, NutritionCatalogOperations.parseMealItems(NutritionCatalogOperations.mealItemsToJson(listOf(item))).single())
    }
}
