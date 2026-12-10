package com.magnumold.notes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

/**
 * Isolated input-strategy spike. Test-only UI; it is not connected to NotesAndroid.
 *
 * Strategy A: one native text input owns all textual content. It naturally supports selection
 * across paragraphs, but arbitrary interactive Compose blocks cannot live inside that input.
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
 * Strategy B: separate native inputs allow Compose content between text blocks. This spike also
 * tests the minimum editing rules needed to make adjacent blocks behave like one document:
 * Backspace at a block start and Delete at a block end merge neighboring text blocks.
 */
@Composable
internal fun MultipleFieldInputSpike() {
    val initial = listOf("Первый текстовый блок", "Второй текстовый блок")
    val values = remember {
        mutableStateListOf(*initial.map { TextFieldValue(it) }.toTypedArray())
    }
    val focusRequesters = remember { List(8) { FocusRequester() } }
    var focusedIndex by remember { mutableStateOf(0) }

    MaterialTheme {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            values.forEachIndexed { index, value ->
                BasicTextField(
                    value = value,
                    onValueChange = { values[index] = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .focusRequester(focusRequesters[index])
                        .onFocusChanged { if (it.isFocused) focusedIndex = index }
                        .onKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) {
                                false
                            } else {
                                val current = values.getOrNull(index) ?: return@onKeyEvent false
                                val selection = current.selection
                                when {
                                    event.key == Key.Backspace &&
                                        selection.collapsed && selection.start == 0 && index > 0 -> {
                                        val previous = values[index - 1]
                                        val cursor = previous.text.length
                                        values[index - 1] = TextFieldValue(
                                            text = previous.text + current.text,
                                            selection = TextRange(cursor)
                                        )
                                        values.removeAt(index)
                                        focusRequesters[index - 1].requestFocus()
                                        true
                                    }
                                    event.key == Key.Delete &&
                                        selection.collapsed &&
                                        selection.end == current.text.length &&
                                        index < values.lastIndex -> {
                                        val next = values[index + 1]
                                        values[index] = TextFieldValue(
                                            text = current.text + next.text,
                                            selection = TextRange(current.text.length)
                                        )
                                        values.removeAt(index + 1)
                                        true
                                    }
                                    else -> false
                                }
                            }
                        }
                        .testTag("spike-block-$index"),
                    keyboardOptions = KeyboardOptions(
                        imeAction = if (index < values.lastIndex) ImeAction.Next else ImeAction.Default
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusRequesters.getOrNull(index + 1)?.requestFocus() }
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
