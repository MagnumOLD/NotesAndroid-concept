package com.magnumold.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NutritionCardExpansionStoreTest {
    private lateinit var preferences: android.content.SharedPreferences
    private lateinit var store: NutritionCardExpansionStore

    @Before
    fun setUp() {
        preferences = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("nutrition-card-expansion-test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        store = NutritionCardExpansionStore(preferences)
    }

    @Test
    fun missingPreferenceDefaultsToCollapsed() {
        assertEquals(null, store.load(1L))
    }

    @Test
    fun expandedStateSurvivesStoreRecreation() {
        store.save(1L, true)
        val recreatedStore = NutritionCardExpansionStore(preferences)
        assertEquals(true, recreatedStore.load(1L))
    }

    @Test
    fun collapsedStateIsPersistedAndPerRecord() {
        store.save(1L, true)
        store.save(1L, false)
        store.save(2L, true)
        assertEquals(false, store.load(1L))
        assertEquals(true, store.load(2L))
    }
}
