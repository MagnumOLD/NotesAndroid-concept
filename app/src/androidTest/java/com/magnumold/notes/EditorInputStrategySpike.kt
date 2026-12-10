package com.magnumold.notes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

/**
 * Isolated input-strategy spike. This is test-only UI and is not connected to NotesAndroid.
 *
 * Strategy A: one native Compose text input owns all textual content. It naturally provides
 * cross-paragraph selection, but cannot host arbitrary interactive Compose blocks inline.
 */
@Composable
internal fun SingleFieldInputSpike() {
    var value by remember { mutableStateOf("Первый абзац\n\nВторой абзац") }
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

/**
 * Strategy B: each editable text block has its own BasicTextField. Non-text blocks can be
 * rendered as normal Compose UI between them. IME Next transfers focus to the next text block.
 *
 * This intentionally minimal prototype lets the emulator tests measure the main trade-off:
 * block composability versus cross-block text selection and navigation complexity.
 */
@Composable
internal fun MultipleFieldInputSpike() {
    val initial = listOf("Первый текстовый блок", "Второй текстовый блок")
    val values = remember { mutableStateListOf(*initial.toTypedArray()) }
    val focusRequesters = remember { List(initial.size) { FocusRequester() } }

    MaterialTheme {
        LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
            itemsIndexed(values) { index, value ->
                BasicTextField(
                    value = value,
                    onValueChange = { values[index] = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .focusRequester(focusRequesters[index])
                        .testTag("spike-block-$index"),
                    keyboardOptions = KeyboardOptions(
                        imeAction = if (index < values.lastIndex) ImeAction.Next else ImeAction.Default
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = {
                            focusRequesters.getOrNull(index + 1)?.requestFocus()
                        }
                    )
                )
                if (index == 0) {
                    Text(
                        text = "Нередактируемый блок-превью между текстовыми блоками",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp)
                            .testTag("spike-embedded-content")
                    )
                }
            }
        }
    }
}
