package com.magnumold.notes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Isolated input-strategy spike. Test-only UI; it is not connected to NotesAndroid.
 * One native text input owns all textual content and naturally supports selection across paragraphs.
 */
@Composable
internal fun SingleFieldInputSpike() {
    var value by remember { mutableStateOf("Первый абзац\\n\\nВторой абзац") }
    MaterialTheme {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            BasicTextField(
                value = value,
                onValueChange = { value = it },
                modifier = Modifier.fillMaxWidth().testTag("spike-single-field")
            )
        }
    }
}
