package com.magnumold.notes

import android.content.SharedPreferences

internal class NutritionCardExpansionStore(private val preferences: SharedPreferences) {
    fun load(noteId: Long): Boolean? {
        val key = key(noteId)
        return if (preferences.contains(key)) preferences.getBoolean(key, false) else null
    }

    fun save(noteId: Long, expanded: Boolean) {
        preferences.edit().putBoolean(key(noteId), expanded).apply()
    }

    private fun key(noteId: Long) = "nutrition_card_expanded_$noteId"
}
