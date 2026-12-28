package com.magnumold.notes

import android.content.Intent
import android.content.ClipboardManager
import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.Redo
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import kotlin.math.abs

private data class NoteEditorHistoryEntry(
    val blocks: List<NoteBlock>,
    val selection: TextRange
)

internal enum class TextEditDirection { INSERT, DELETE, REPLACE }

internal enum class UndoHistoryAction { APPEND, REPLACE_CURRENT, SKIP }

internal data class TextEditDelta(
    val direction: TextEditDirection,
    val start: Int,
    val inserted: String,
    val removed: String,
    val simpleCharacterChange: Boolean,
    val backwardDelete: Boolean = false
)

internal data class UndoGroupingState(
    val direction: TextEditDirection? = null,
    val caret: Int = -1,
    val previousWasBoundary: Boolean = false,
    val previousDeletedWordCharacter: Boolean? = null,
    val previousDeleteWasBackward: Boolean = false
)

internal data class UndoGroupingDecision(
    val action: UndoHistoryAction,
    val nextState: UndoGroupingState
)

internal fun describeTextEdit(
    oldText: String,
    newText: String,
    oldSelectionStart: Int,
    oldSelectionEnd: Int
): TextEditDelta? {
    if (oldText == newText) return null
    var prefix = 0
    val commonLimit = minOf(oldText.length, newText.length)
    while (prefix < commonLimit && oldText[prefix] == newText[prefix]) prefix++

    var suffix = 0
    while (
        suffix < oldText.length - prefix &&
        suffix < newText.length - prefix &&
        oldText[oldText.length - suffix - 1] == newText[newText.length - suffix - 1]
    ) suffix++

    val removed = oldText.substring(prefix, oldText.length - suffix)
    val inserted = newText.substring(prefix, newText.length - suffix)
    val collapsed = oldSelectionStart == oldSelectionEnd
    val simpleInsert = removed.isEmpty() &&
        inserted.codePointCount(0, inserted.length) == 1 &&
        collapsed && oldSelectionStart == prefix
    val simpleDelete = inserted.isEmpty() &&
        removed.codePointCount(0, removed.length) == 1 &&
        collapsed && oldSelectionStart in prefix..(oldText.length - suffix)

    val direction = when {
        removed.isEmpty() -> TextEditDirection.INSERT
        inserted.isEmpty() -> TextEditDirection.DELETE
        else -> TextEditDirection.REPLACE
    }
    return TextEditDelta(
        direction = direction,
        start = prefix,
        inserted = inserted,
        removed = removed,
        simpleCharacterChange = simpleInsert || simpleDelete,
        backwardDelete = simpleDelete && oldSelectionStart > prefix
    )
}

private fun isWordCodePoint(value: String): Boolean {
    if (value.isEmpty()) return false
    val codePoint = value.codePointAt(0)
    return Character.isLetterOrDigit(codePoint) || codePoint == '_'.code
}

private fun isWhitespaceCodePoint(value: String): Boolean =
    value.isNotEmpty() && Character.isWhitespace(value.codePointAt(0))

internal fun decideUndoHistoryAction(
    previous: UndoGroupingState,
    edit: TextEditDelta
): UndoGroupingDecision {
    if (!edit.simpleCharacterChange) {
        return UndoGroupingDecision(UndoHistoryAction.APPEND, UndoGroupingState())
    }

    return when (edit.direction) {
        TextEditDirection.INSERT -> {
            val contiguous = previous.direction == TextEditDirection.INSERT &&
                previous.caret == edit.start
            val whitespace = isWhitespaceCodePoint(edit.inserted)
            val boundary = !isWordCodePoint(edit.inserted)
            val action = when {
                whitespace && (contiguous || edit.start > 0) -> UndoHistoryAction.SKIP
                contiguous && !previous.previousWasBoundary -> UndoHistoryAction.REPLACE_CURRENT
                else -> UndoHistoryAction.APPEND
            }
            UndoGroupingDecision(
                action,
                UndoGroupingState(
                    direction = TextEditDirection.INSERT,
                    caret = edit.start + edit.inserted.length,
                    previousWasBoundary = boundary
                )
            )
        }
        TextEditDirection.DELETE -> {
            val deletedWordCharacter = isWordCodePoint(edit.removed)
            val contiguousPosition = if (edit.backwardDelete) {
                previous.caret == edit.start + 1
            } else {
                previous.caret == edit.start
            }
            val contiguous = previous.direction == TextEditDirection.DELETE &&
                previous.previousDeletedWordCharacter == deletedWordCharacter &&
                previous.previousDeleteWasBackward == edit.backwardDelete &&
                contiguousPosition
            UndoGroupingDecision(
                if (contiguous) UndoHistoryAction.REPLACE_CURRENT else UndoHistoryAction.APPEND,
                UndoGroupingState(
                    direction = TextEditDirection.DELETE,
                    caret = edit.start,
                    previousDeletedWordCharacter = deletedWordCharacter,
                    previousDeleteWasBackward = edit.backwardDelete
                )
            )
        }
        TextEditDirection.REPLACE ->
            UndoGroupingDecision(UndoHistoryAction.APPEND, UndoGroupingState())
    }
}

internal fun isStaleLocalEditorEcho(
    incomingBlocks: List<NoteBlock>,
    locallyPublishedBlocks: List<List<NoteBlock>>,
    currentEditorText: String
): Boolean =
    incomingBlocks.toPlainText() != currentEditorText &&
        locallyPublishedBlocks.any { it == incomingBlocks }

internal fun mapTextSelection(oldText: String, newText: String, selection: TextRange): TextRange {
    var prefix = 0
    val commonLimit = minOf(oldText.length, newText.length)
    while (prefix < commonLimit && oldText[prefix] == newText[prefix]) prefix++

    var suffix = 0
    while (
        suffix < oldText.length - prefix &&
        suffix < newText.length - prefix &&
        oldText[oldText.length - suffix - 1] == newText[newText.length - suffix - 1]
    ) suffix++

    val oldSuffixStart = oldText.length - suffix
    val shift = newText.length - oldText.length
    fun mapOffset(offset: Int): Int = when {
        offset <= prefix -> offset
        offset >= oldSuffixStart -> offset + shift
        else -> prefix
    }.coerceIn(0, newText.length)

    return TextRange(mapOffset(selection.start), mapOffset(selection.end))
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun NoteEditor(
    note: Note, dark: Boolean, topBarColor: Color, addButtonColor: Color, selectionColor: Color, autoFocus: Boolean,
    isTaskListItem: Boolean = false,
    parentTaskId: Long? = null,
    parentTaskTitle: String? = null,
    attachmentStore: NoteAttachmentStore,
    timeTrackingState: TimeTrackingState = TimeTrackingState(),
    onTimeTrackingStateChange: (TimeTrackingState) -> Unit = {},
    onBack: () -> Unit, onChange: (Note) -> Unit, onDelete: (Boolean) -> Unit, onShare: () -> Unit
) {
    val initialText = remember(note.id) { note.blocks.toPlainText() }
    var fieldValue by remember(note.id) { mutableStateOf(TextFieldValue(initialText)) }
    var editorBlocks by remember(note.id) { mutableStateOf(note.blocks) }
    var history by remember(note.id) {
        mutableStateOf(listOf(NoteEditorHistoryEntry(note.blocks, TextRange(initialText.length))))
    }
    var historyIndex by remember(note.id) { mutableIntStateOf(0) }
    var taskDetailsExpanded by remember(note.id) { mutableStateOf(false) }
    var timeAnalyticsVisible by remember(note.id) { mutableStateOf(false) }
    var manualSessionDialogVisible by remember(note.id) { mutableStateOf(false) }
    var subtaskMenuExpanded by remember(note.id) { mutableStateOf(false) }
    var statusMenuExpanded by remember(note.id) { mutableStateOf(false) }
    var dateModeMenuExpanded by remember(note.id) { mutableStateOf(false) }
    var datePickerVisible by remember(note.id) { mutableStateOf(false) }
    var pendingDateMode by remember(note.id) { mutableStateOf(note.dateMode ?: RecordDateMode.DATE) }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = note.dateAt)
    var homeDateMenuExpanded by remember(note.id) { mutableStateOf(false) }
    var homeDatePickerVisible by remember(note.id) { mutableStateOf(false) }
    val homeDatePickerState = rememberDatePickerState(initialSelectedDateMillis = note.scheduledAt)
    val context = LocalContext.current
    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val pickedUri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        val soundUri = pickedUri?.toString()
        val soundEnabled = pickedUri != null
        onTimeTrackingStateChange(
            timeTrackingState.copy(
                soundUri = soundUri,
                soundEnabled = soundEnabled,
                protectionTimer = timeTrackingState.protectionTimer?.copy(
                    soundUri = soundUri,
                    soundEnabled = soundEnabled
                )
            )
        )
    }
    LaunchedEffect(note.id, note.dateAt) {
        datePickerState.selectedDateMillis = note.dateAt
    }
    LaunchedEffect(note.id, note.scheduledAt) {
        homeDatePickerState.selectedDateMillis = note.scheduledAt
    }
    var selectedChildId by remember(note.id) { mutableStateOf<Long?>(null) }
    var autoFocusChildId by remember(note.id) { mutableStateOf<Long?>(null) }
    var parentAutoFocusConsumed by remember(note.id) { mutableStateOf(false) }
    var selectedChildIds by remember(note.id) { mutableStateOf<Set<Long>>(emptySet()) }
    var showDeleteSelectedChildrenConfirmation by remember(note.id) { mutableStateOf(false) }
    var undoGroupingState by remember(note.id) { mutableStateOf(UndoGroupingState()) }
    val locallyPublishedBlocks = remember(note.id) { mutableListOf<List<NoteBlock>>() }
    val latestEditorBlocks = rememberUpdatedState(editorBlocks)
    val latestFieldValue = rememberUpdatedState(fieldValue)
    val latestNote = rememberUpdatedState(note)
    val latestOnChange = rememberUpdatedState(onChange)
    val richEditorView = remember(note.id) { mutableStateOf<NoteDocumentEditText?>(null) }
    var richEditorFocused by remember(note.id) { mutableStateOf(false) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { attachmentStore.importImage(uri) }
                .onSuccess { payload ->
                    val inserted = richEditorView.value?.insertImageAfterCurrentBlock(
                        ImageDocumentBlock(assetId = payload.id)
                    ) == true
                    if (!inserted) Toast.makeText(context, "Не удалось вставить изображение", Toast.LENGTH_SHORT).show()
                }
                .onFailure { error ->
                    Toast.makeText(context, error.message ?: "Не удалось добавить изображение", Toast.LENGTH_LONG).show()
                }
        }
    }
    var richCanUndo by remember(note.id) { mutableStateOf(false) }
    var richCanRedo by remember(note.id) { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = remember(note.id) { LazyListState() }
    val latestTaskNote = rememberUpdatedState(note)
    val latestTaskChildren = rememberUpdatedState(note.children)
    val latestTaskOnChange = rememberUpdatedState(onChange)
    var childReorderSession by remember(note.id) { mutableStateOf<ReorderSession?>(null) }
    var childDragBaseRows by remember(note.id) { mutableStateOf<Map<String, ChildDragRow>>(emptyMap()) }
    var childDragPointerY by remember(note.id) { mutableFloatStateOf(0f) }
    var childDragGrabOffsetPx by remember(note.id) { mutableFloatStateOf(0f) }
    var childDragReleaseRequested by remember(note.id) { mutableStateOf(false) }

    AppBackHandler {
        if (selectedChildIds.isNotEmpty()) selectedChildIds = emptySet() else onBack()
    }

    fun createChild(type: RecordType) {
        selectedChildIds = emptySet()
        val now = System.currentTimeMillis()
        val id = newRecordId()
        val child = Note(id, "", listOf(NoteBlock()), now, created = now, type = type)
        onChange(withUpdatedRecordChildren(note, listOf(child) + note.children))
        selectedChildId = id
        autoFocusChildId = id
    }

    LaunchedEffect(note.id, note.blocks) {
        val incomingBlocks = note.blocks
        val incomingText = incomingBlocks.toPlainText()
        val currentFieldValue = latestFieldValue.value
        val isLocalEcho = locallyPublishedBlocks.any { it == incomingBlocks }
        val isStaleLocalEcho = isStaleLocalEditorEcho(
            incomingBlocks = incomingBlocks,
            locallyPublishedBlocks = locallyPublishedBlocks,
            currentEditorText = currentFieldValue.text
        )
        // A parent-state echo can arrive after the user has already typed more.
        // Ignore older snapshots published by this editor instead of moving the
        // cursor to the end and replacing the current in-memory document.
        if (isStaleLocalEcho) return@LaunchedEffect
        if (isLocalEcho) {
            editorBlocks = incomingBlocks
            return@LaunchedEffect
        }
        if (incomingBlocks == latestEditorBlocks.value) return@LaunchedEffect

        val mappedSelection = mapTextSelection(currentFieldValue.text, incomingText, currentFieldValue.selection)
        editorBlocks = incomingBlocks
        if (currentFieldValue.text != incomingText) {
            fieldValue = TextFieldValue(incomingText, selection = mappedSelection)
            history = listOf(NoteEditorHistoryEntry(incomingBlocks, mappedSelection))
            historyIndex = 0
            undoGroupingState = UndoGroupingState()
        }
    }

    LaunchedEffect(note.id, note.type, note.dateMode, note.dateAt, note.status, note.deadlineResumeOverride) {
        if (note.type == RecordType.TASK) {
            val effectiveStatus = note.recordStatus()
            if (effectiveStatus != note.status) onChange(note.copy(status = effectiveStatus))
        }
    }

    val selectedChild = note.children.firstOrNull { it.id == selectedChildId }
    if (selectedChild != null) {
        NoteEditor(
            note = selectedChild, dark = dark, topBarColor = topBarColor,
            addButtonColor = addButtonColor, selectionColor = selectionColor,
            autoFocus = selectedChild.id == autoFocusChildId, isTaskListItem = true,
            parentTaskId = note.id,
            attachmentStore = attachmentStore,
            parentTaskTitle = note.titleText.takeIf { note.titleEnabled && it.isNotBlank() }
                ?: note.blocks.toPlainText().lineSequence().firstOrNull()?.trim().orEmpty().ifBlank { "Задача" },
            timeTrackingState = timeTrackingState,
            onTimeTrackingStateChange = onTimeTrackingStateChange,
            onBack = {
                if (!selectedChild.hasContent()) {
                    onChange(note.copy(children = note.children.filterNot { it.id == selectedChild.id }))
                }
                selectedChildId = null
                autoFocusChildId = null
            },
            onChange = { changed ->
                onChange(withUpdatedRecordChildren(note, note.children.map { if (it.id == changed.id) changed else it }))
            },
            onDelete = { promoteChildren ->
                val index = note.children.indexOfFirst { it.id == selectedChild.id }
                val updated = note.children.toMutableList()
                if (index >= 0) {
                    updated.removeAt(index)
                    if (promoteChildren) updated.addAll(index, selectedChild.children)
                }
                onChange(withUpdatedRecordChildren(note, updated))
                selectedChildId = null
                autoFocusChildId = null
            },
            onShare = onShare
        )
        return
    }

    if (timeAnalyticsVisible) {
        val currentTitle = note.titleText.takeIf { note.titleEnabled && it.isNotBlank() }
            ?: note.blocks.toPlainText().lineSequence().firstOrNull()?.trim().orEmpty().ifBlank { "Задача" }
        TimeTrackingAnalyticsScreen(
            state = timeTrackingState,
            onStateChange = onTimeTrackingStateChange,
            onBack = { timeAnalyticsVisible = false },
            manualTaskId = if (isTaskListItem) note.id else null,
            manualParentTaskId = parentTaskId,
            manualTaskTitle = if (isTaskListItem) parentTaskTitle ?: "Задача" else currentTitle,
            manualSubtaskTitle = if (isTaskListItem) currentTitle else null
        )
        return
    }

    fun resetChildDrag() {
        childReorderSession = null
        childDragBaseRows = emptyMap()
        childDragPointerY = 0f
        childDragGrabOffsetPx = 0f
        childDragReleaseRequested = false
    }

    fun finishChildDrag() {
        val session = childReorderSession
        if (session != null) {
            val currentChildren = latestTaskChildren.value
            val reordered = session.keys.flatMap { childDragBaseRows[it]?.notes.orEmpty() }
            if (reordered.size == currentChildren.size &&
                reordered.map { it.id }.toSet() == currentChildren.map { it.id }.toSet()
            ) {
                latestTaskOnChange.value.invoke(
                    withUpdatedRecordChildren(latestTaskNote.value, reordered)
                )
            }
        }
        resetChildDrag()
    }

    val displayedChildRows = childReorderSession?.keys
        ?.mapNotNull { childDragBaseRows[it] }
        ?: note.children.map { ChildDragRow(listOf(it), "nested_${it.id}") }

    AdjacentReorderEffect(
        isDragging = childReorderSession != null,
        orderedKeys = childReorderSession?.keys.orEmpty(),
        reorderSession = childReorderSession,
        pointerY = childDragPointerY,
        grabOffsetPx = childDragGrabOffsetPx,
        releaseRequested = childDragReleaseRequested,
        listState = listState,
        density = LocalDensity.current,
        onSessionChange = { childReorderSession = it },
        onFinishDrag = { finishChildDrag() }
    )

    fun publish(blocks: List<NoteBlock>, selection: TextRange? = null) {
        editorBlocks = blocks
        locallyPublishedBlocks.add(blocks)
        if (locallyPublishedBlocks.size > 80) locallyPublishedBlocks.removeAt(0)
        val latestText = blocks.toPlainText()
        if (fieldValue.text != latestText || selection != null) {
            val requestedSelection = selection ?: TextRange(latestText.length)
            fieldValue = TextFieldValue(
                latestText,
                selection = TextRange(
                    requestedSelection.start.coerceIn(0, latestText.length),
                    requestedSelection.end.coerceIn(0, latestText.length)
                )
            )
        }
        onChange(note.copy(blocks = blocks))
    }

    fun publish(entry: NoteEditorHistoryEntry) {
        publish(entry.blocks, entry.selection)
    }

    fun updateText(previous: TextFieldValue, value: TextFieldValue) {
        if (editorBlocks.toPlainText() == value.text) {
            if (previous.selection != value.selection) {
                if (historyIndex in history.indices) {
                    val next = history.toMutableList()
                    val storedText = next[historyIndex].blocks.toPlainText()
                    val safeSelection = TextRange(
                        value.selection.start.coerceIn(0, storedText.length),
                        value.selection.end.coerceIn(0, storedText.length)
                    )
                    next[historyIndex] = next[historyIndex].copy(selection = safeSelection)
                    history = next
                }
                // Moving the caret or changing a selection ends the current word group.
                undoGroupingState = UndoGroupingState()
            }
            return
        }

        val changed = editorBlocks.withEditedPlainText(value.text)
        val entry = NoteEditorHistoryEntry(changed, value.selection)
        val delta = describeTextEdit(
            oldText = previous.text,
            newText = value.text,
            oldSelectionStart = previous.selection.start,
            oldSelectionEnd = previous.selection.end
        )
        val decision = delta?.let { decideUndoHistoryAction(undoGroupingState, it) }
            ?: UndoGroupingDecision(UndoHistoryAction.APPEND, UndoGroupingState())

        when (decision.action) {
            UndoHistoryAction.APPEND -> {
                history = (history.take(historyIndex + 1) + listOf(entry)).takeLast(80)
                historyIndex = history.lastIndex
            }
            UndoHistoryAction.REPLACE_CURRENT -> {
                if (historyIndex in history.indices) {
                    val next = history.toMutableList()
                    next[historyIndex] = entry
                    history = next
                } else {
                    history = listOf(entry)
                    historyIndex = 0
                }
            }
            UndoHistoryAction.SKIP -> Unit
        }
        undoGroupingState = decision.nextState
        publish(changed)
    }

    AppPageScaffold(
        modifier = Modifier.fillMaxSize().imePadding(),
        containerColor = LocalAppColors.current.background,
        topBar = {
            if (note.type == RecordType.TASK && !isTaskListItem) {
                ParentRecordHeader(
                    note = note,
                    placeholder = "Название задачи",
                    topBarColor = topBarColor,
                    autoFocus = autoFocus && !parentAutoFocusConsumed,
                    onAutoFocusConsumed = { parentAutoFocusConsumed = true },
                    selectedCount = selectedChildIds.size,
                    onClearSelection = { selectedChildIds = emptySet() },
                    onDeleteSelected = { showDeleteSelectedChildrenConfirmation = true },
                    onDelete = { onDelete(false) },
                    onOpenStatistics = { timeAnalyticsVisible = true },
                    onShare = onShare,
                    onChange = onChange
                )
            } else {
                AppEditorTopBar(
                    title = if (isTaskListItem) "Подзадача" else "Заметка",
                    actions = {
                        if (!isTaskListItem && note.type != RecordType.NOTE) {
                            TopBarIconSlot(onClick = { onChange(note.copy(descriptionEnabled = !note.descriptionEnabled)) }) {
                                EditorPlaceholderIcon(
                                    kind = EditorPlaceholderKind.DESCRIPTION,
                                    contentDescription = "Описание",
                                    tint = if (note.descriptionEnabled) LocalAppColors.current.accent else LocalAppColors.current.mutedText
                                )
                            }
                        }
                        TopBarIconSlot(
                            onClick = {
                                if (note.type == RecordType.NOTE) {
                                    richEditorView.value?.undo()
                                    richCanUndo = richEditorView.value?.canUndo() == true
                                    richCanRedo = richEditorView.value?.canRedo() == true
                                } else if (historyIndex > 0) {
                                    undoGroupingState = UndoGroupingState()
                                    historyIndex--
                                    publish(history[historyIndex])
                                }
                            },
                            enabled = if (note.type == RecordType.NOTE) richCanUndo else historyIndex > 0
                        ) {
                            Icon(
                                imageVector = AppIcons.editorUndo(2f * 16f / LocalTopBarIconSettings.current.drawingSizeDp),
                                contentDescription = "Отменить"
                            )
                        }
                        TopBarIconSlot(
                            onClick = {
                                if (note.type == RecordType.NOTE) {
                                    richEditorView.value?.redo()
                                    richCanUndo = richEditorView.value?.canUndo() == true
                                    richCanRedo = richEditorView.value?.canRedo() == true
                                } else if (historyIndex < history.lastIndex) {
                                    undoGroupingState = UndoGroupingState()
                                    historyIndex++
                                    publish(history[historyIndex])
                                }
                            },
                            enabled = if (note.type == RecordType.NOTE) richCanRedo else historyIndex < history.lastIndex
                        ) {
                            Icon(
                                imageVector = AppIcons.editorRedo(2f * 16f / LocalTopBarIconSettings.current.drawingSizeDp),
                                contentDescription = "Повторить"
                            )
                        }
                        if (!isTaskListItem) {
                            Box {
                                TopBarIconSlot(onClick = { homeDateMenuExpanded = true }) {
                                    Icon(imageVector = AppIcons.selectionMore(2f * 16f / LocalTopBarIconSettings.current.drawingSizeDp), contentDescription = "Параметры карточки")
                                }
                                DropdownMenu(
                                    expanded = homeDateMenuExpanded,
                                    onDismissRequest = { homeDateMenuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(note.scheduledAt?.let { "Дата в ленте: ${formatRecordDate(it)}" } ?: "Назначить дату в ленте")
                                        },
                                        onClick = {
                                            homeDateMenuExpanded = false
                                            homeDatePickerVisible = true
                                        }
                                    )
                                    if (note.scheduledAt != null) {
                                        DropdownMenuItem(
                                            text = { Text("Убрать дату из ленты") },
                                            onClick = {
                                                homeDateMenuExpanded = false
                                                onChange(note.copy(scheduledAt = null))
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(if (note.favorite) "Убрать из избранного" else "В избранное") },
                                        onClick = {
                                            homeDateMenuExpanded = false
                                            onChange(note.copy(favorite = !note.favorite))
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (note.showOnHome) "Скрыть с главной" else "Показывать на главной") },
                                        onClick = {
                                            homeDateMenuExpanded = false
                                            onChange(note.copy(showOnHome = !note.showOnHome))
                                        }
                                    )
                                }
                            }
                        }
                        if (!isTaskListItem) TopBarIconSlot(onClick = onShare) {
                            Icon(
                                imageVector = AppIcons.selectionShare(
                                    2f * 16f / LocalTopBarIconSettings.current.drawingSizeDp
                                ),
                                contentDescription = "Поделиться"
                            )
                        }
                        TopBarIconSlot(onClick = { onDelete(false) }) {
                            Icon(imageVector = AppIcons.selectionTrash(2f * 16f / LocalTopBarIconSettings.current.drawingSizeDp), contentDescription = "Удалить")
                        }
                        if (isTaskListItem) {
                            Box {
                                IconButton(onClick = { subtaskMenuExpanded = true }) {
                                    EditorPlaceholderIcon(EditorPlaceholderKind.MORE, "Действия")
                                }
                                DropdownMenu(
                                    expanded = subtaskMenuExpanded,
                                    onDismissRequest = { subtaskMenuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(if (taskDetailsExpanded) "Скрыть дату и статус" else "Показать дату и статус") },
                                        onClick = {
                                            subtaskMenuExpanded = false
                                            taskDetailsExpanded = !taskDetailsExpanded
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Добавить сессию") },
                                        onClick = {
                                            subtaskMenuExpanded = false
                                            manualSessionDialogVisible = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("История и статистика") },
                                        onClick = {
                                            subtaskMenuExpanded = false
                                            timeAnalyticsVisible = true
                                        }
                                    )
                                }
                            }
                        }
                    },
                    backgroundColor = topBarColor
                )
            }
        },
        floatingActionButton = {
            if (note.type == RecordType.TASK && !isTaskListItem) {
                AppFloatingActions(
                    actions = listOf(
                        AppFloatingActionItem(
                            containerColor = addButtonColor,
                            contentDescription = "Добавить подзадачу",
                            onClick = { createChild(RecordType.TASK) }
                        ) {
                            AppIcon(NoteIcon.AddBlock, contentDescription = "Добавить задачу", modifier = Modifier.size(28.dp))
                        }
                    )
                )
            }
        },
        bottomBar = {
            // Use the native editor focus state instead of IME insets here.
            // imePadding() on the scaffold can make the consumed IME inset read as zero
            // in this slot on some Android 10 / OEM implementations.
            if (note.type == RecordType.NOTE && richEditorFocused) {
                NoteFormattingToolbar(
                    editor = richEditorView.value,
                    onPasteLink = { link ->
                        val inserted = richEditorView.value?.insertLinkAfterCurrentBlock(link) == true
                        if (!inserted) {
                            Toast.makeText(
                                context,
                                "Не удалось вставить: установите курсор в текст или на видео",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        richCanUndo = richEditorView.value?.canUndo() == true
                        richCanRedo = richEditorView.value?.canRedo() == true
                    },
                    onAddImage = { imagePicker.launch(arrayOf("image/*")) },
                    onEditorChanged = {
                        richCanUndo = richEditorView.value?.canUndo() == true
                        richCanRedo = richEditorView.value?.canRedo() == true
                    }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            if (note.type == RecordType.TASK && !isTaskListItem) {
                ParentWorkTimeSummary(
                    parentTaskId = note.id,
                    state = timeTrackingState
                )
            }
            if (note.type == RecordType.TASK && isTaskListItem) {
                WorkTimeControls(
                    taskId = note.id,
                    state = timeTrackingState,
                    status = note.recordStatus(),
                    onStatusChange = { nextStatus ->
                        val resumingMissed = note.recordStatus() == RecordStatus.MISSED &&
                            nextStatus != RecordStatus.MISSED
                        onChange(note.copy(
                            status = nextStatus,
                            deadlineResumeOverride = resumingMissed
                        ))
                    }
                )
            }
            LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth()
                .cardReorderGesture(
                    enabled = selectedChildIds.isNotEmpty(),
                    isDragging = childReorderSession != null,
                    listState = listState,
                    onDragStart = { key, pointerY, grabOffset ->
                        val grabbedRow = displayedChildRows.firstOrNull { it.key == key }
                        val grabbedChild = grabbedRow?.notes?.firstOrNull()
                        if (grabbedChild == null) {
                            false
                        } else {
                            val currentChildren = latestTaskChildren.value
                            val movingIds = if (
                                grabbedChild.id in selectedChildIds && selectedChildIds.size > 1
                            ) {
                                selectedChildIds
                            } else {
                                setOf(grabbedChild.id)
                            }
                            if (
                                currentChildren.size < 2 ||
                                currentChildren.none { it.id == grabbedChild.id }
                            ) {
                                false
                            } else {
                                val rows = createChildDragRows(currentChildren, movingIds, grabbedChild.id)
                                val movingKey = rows.firstOrNull { row ->
                                    row.notes.any { it.id == grabbedChild.id }
                                }?.key
                                if (movingKey == null) {
                                    false
                                } else {
                                    childDragBaseRows = rows.associateBy { it.key }
                                    childReorderSession = AdjacentReorderEngine.begin(rows.map { it.key }, movingKey)
                                    childDragPointerY = pointerY
                                    childDragGrabOffsetPx = grabOffset
                                    childDragReleaseRequested = false
                                    true
                                }
                            }
                        }
                    },
                    onDragMove = { childDragPointerY = it },
                    onDragRelease = { childDragReleaseRequested = true },
                    onDragCancel = {
                        if (childReorderSession != null) resetChildDrag()
                    }
                ),
            verticalArrangement = Arrangement.spacedBy(
                if (note.type == RecordType.TASK) 0.dp else AppPageLayout.editorListItemSpacing
            ),
            contentPadding = when {
                note.type == RecordType.NOTE -> PaddingValues(0.dp)
                note.type == RecordType.TASK && !isTaskListItem -> PaddingValues(0.dp)
                isTaskListItem -> PaddingValues(
                    bottom = AppPageLayout.editorListContentPadding.calculateBottomPadding()
                )
                else -> AppPageLayout.editorListContentPadding
            }
        ) {
            if (note.type == RecordType.TASK && !isTaskListItem) {
                // Keep the first purchase row from becoming LazyColumn's viewport anchor
                // while adjacent tasks exchange positions.
                item(key = "task_reorder_viewport_anchor") {
                    Spacer(Modifier.height(1.dp))
                }
            }
            if (note.type == RecordType.TASK) {
                if (isTaskListItem) {
                    item(key = "protection_timer") {
                        val currentTitle = note.titleText.takeIf { note.titleEnabled && it.isNotBlank() }
                            ?: note.blocks.toPlainText().lineSequence().firstOrNull()?.trim().orEmpty().ifBlank { "Задача" }
                        Column(modifier = Modifier.padding(top = AppSpacing.xxs)) {
                            ProtectionTimerControls(
                                taskId = note.id,
                                taskTitle = parentTaskTitle ?: "Задача",
                                subtaskTitle = currentTitle,
                                parentTaskId = parentTaskId,
                                state = timeTrackingState,
                                onStateChange = onTimeTrackingStateChange,
                                onChooseSound = {
                                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Выберите сигнал")
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                                        putExtra(
                                            RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                                            timeTrackingState.soundUri?.let(Uri::parse)
                                                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                                        )
                                    }
                                    ringtonePicker.launch(intent)
                                }
                            )
                        }
                    }
                }
            }
            if (note.type != RecordType.NOTE &&
                (note.descriptionEnabled || isTaskListItem)) {
                item(key = "record_options") {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .appPageHorizontalInsets()
                            .padding(top = AppSpacing.xxs),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                    ) {
                        if (note.titleEnabled && isTaskListItem) {
                            BasicTextField(
                                value = note.titleText,
                                onValueChange = { onChange(note.copy(titleText = it)) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = AppEditorDimensions.taskTitleMinHeight),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                textStyle = AppTypography.screenTitleStyle().copy(color = LocalAppColors.current.primaryText),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(LocalAppColors.current.primaryText),
                                decorationBox = { inner ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (note.titleText.isEmpty()) {
                                            Text(
                                                "Название",
                                                color = LocalAppColors.current.mutedText,
                                                style = AppTypography.screenTitleStyle()
                                            )
                                        }
                                        inner()
                                    }
                                }
                            )
                        }
                        if (note.descriptionEnabled) {
                            BasicTextField(
                                value = note.descriptionText,
                                onValueChange = { onChange(note.copy(descriptionText = it)) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = AppEditorDimensions.descriptionMinHeight),
                                textStyle = AppTypography.bodyStyle().copy(color = LocalAppColors.current.primaryText),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(LocalAppColors.current.primaryText),
                                decorationBox = { inner ->
                                    Box(
                                        modifier = Modifier.fillMaxWidth().heightIn(min = AppEditorDimensions.descriptionMinHeight),
                                        contentAlignment = Alignment.TopStart
                                    ) {
                                        if (note.descriptionText.isEmpty()) {
                                            Text(
                                                "Описание",
                                                color = LocalAppColors.current.mutedText,
                                                style = AppTypography.bodyStyle()
                                            )
                                        }
                                        inner()
                                    }
                                }
                            )
                        }
                        if (isTaskListItem && taskDetailsExpanded) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Дата", color = LocalAppColors.current.secondaryText, style = AppTypography.sectionLabelStyle())
                                Spacer(Modifier.weight(1f))
                                Box {
                                    TextButton(onClick = { dateModeMenuExpanded = true }) {
                                        val dateText = note.dateAt?.let { formatRecordDate(it) }
                                        Text(
                                            when {
                                                dateText == null -> "Добавить"
                                                note.dateMode == RecordDateMode.DEADLINE -> "Срок: $dateText"
                                                else -> dateText
                                            }
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = dateModeMenuExpanded,
                                        onDismissRequest = { dateModeMenuExpanded = false }
                                    ) {
                                        DropdownMenuItem(text = { Text("Обычная дата") }, onClick = {
                                            pendingDateMode = RecordDateMode.DATE
                                            dateModeMenuExpanded = false
                                            datePickerVisible = true
                                        })
                                        DropdownMenuItem(text = { Text("Срок выполнения") }, onClick = {
                                            pendingDateMode = RecordDateMode.DEADLINE
                                            dateModeMenuExpanded = false
                                            datePickerVisible = true
                                        })
                                        if (note.dateAt != null) {
                                            DropdownMenuItem(text = { Text("Убрать дату") }, onClick = {
                                                dateModeMenuExpanded = false
                                                onChange(note.copy(dateMode = null, dateAt = null))
                                            })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (isTaskListItem && taskDetailsExpanded) {
                    item(key = "record_status") {
                        Row(
                            modifier = Modifier.fillMaxWidth().appPageHorizontalInsets().padding(vertical = AppSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Статус", color = LocalAppColors.current.secondaryText, style = AppTypography.sectionLabelStyle())
                            Spacer(Modifier.weight(1f))
                            Text(
                                recordStatusText(note.recordStatus()),
                                color = recordStatusColor(note.recordStatus(), LocalAppColors.current)
                            )
                        }
                    }
                }
            }
            if (note.type != RecordType.TASK || isTaskListItem) {
                item(key = "record_body") {
                val bodyFocusRequester = remember(note.id) { FocusRequester() }
                LaunchedEffect(note.id, autoFocus, richEditorView.value) {
                    if (autoFocus) {
                        if (note.type == RecordType.NOTE) {
                            richEditorView.value?.requestFocus()
                        } else {
                            bodyFocusRequester.requestFocus()
                        }
                        keyboardController?.show()
                    }
                }
                val editorTextStyle = AppTypography.bodyStyle().copy(
                    color = LocalAppColors.current.primaryText,
                    lineHeight = AppTypography.cardPreviewLineHeight
                )
                if (note.type == RecordType.NOTE) {
                    val richEditorColors = LocalAppColors.current
                    BoxWithConstraints(modifier = Modifier.fillParentMaxHeight()) {
                        val noteViewportHeight = maxHeight
                        Column(
                            modifier = Modifier.fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .testTag("note-editor-scroll")
                        ) {
                            Spacer(Modifier.height(AppLayoutContract.pageVerticalInset))
                            AndroidView(
                                factory = { context ->
                                    NoteDocumentEditText(context).apply {
                                        richEditorView.value = this
                                        onFocusChangeListener = android.view.View.OnFocusChangeListener { _, hasFocus ->
                                            richEditorFocused = hasFocus
                                        }
                                        imagePreviewProvider = { assetId -> attachmentStore.loadPreviewBitmap(assetId) }
                                        videoPreviewProvider = { url -> NoteVideoThumbnailStore.get(url) }
                                        setTextSize(editorTextStyle.fontSize.value)
                                        setTextColor(richEditorColors.primaryText.toArgb())
                                        setHintTextColor(richEditorColors.mutedText.toArgb())
                                        hint = "Начните писать…"
                                        setLineSpacing(0f, 1.12f)
                                        gravity = android.view.Gravity.TOP or android.view.Gravity.START
                                        isFocusable = true
                                        isFocusableInTouchMode = true
                                        isClickable = true
                                        onLinkClicked = { link ->
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
                                            }.onFailure {
                                                Toast.makeText(context, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        onDocumentChanged = { document ->
                                            richCanUndo = canUndo()
                                            richCanRedo = canRedo()
                                            val current = latestNote.value
                                            latestOnChange.value(
                                                current.copy(
                                                    document = document,
                                                    blocks = NoteDocumentOperations.toLegacyBlocks(document)
                                                )
                                            )
                                        }
                                        if (autoFocus) {
                                            requestFocus()
                                            post { requestFocus(); keyboardController?.show() }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                                    .appPageHorizontalInsets()
                                    .testTag("note-editor-body")
                                    .heightIn(
                                        min = (noteViewportHeight - AppLayoutContract.pageVerticalInset)
                                            .coerceAtLeast(AppEditorDimensions.bodyMinHeight)
                                    ),
                                update = { view ->
                                    richEditorView.value = view
                                    view.onFocusChangeListener = android.view.View.OnFocusChangeListener { _, hasFocus ->
                                        richEditorFocused = hasFocus
                                    }
                                    view.imagePreviewProvider = { assetId -> attachmentStore.loadPreviewBitmap(assetId) }
                                    view.videoPreviewProvider = { url -> NoteVideoThumbnailStore.get(url) }
                                    view.setTextSize(editorTextStyle.fontSize.value)
                                    view.setTextColor(richEditorColors.primaryText.toArgb())
                                    view.setHintTextColor(richEditorColors.mutedText.toArgb())
                                    view.onLinkClicked = { link ->
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
                                        }.onFailure {
                                            Toast.makeText(context, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    view.onDocumentChanged = { document ->
                                        richCanUndo = view.canUndo()
                                        richCanRedo = view.canRedo()
                                        val current = latestNote.value
                                        latestOnChange.value(
                                            current.copy(
                                                document = document,
                                                blocks = NoteDocumentOperations.toLegacyBlocks(document)
                                            )
                                        )
                                    }
                                    view.setDocument(note.noteDocumentOrLegacy() ?: NoteDocument())
                                    richCanUndo = view.canUndo()
                                    richCanRedo = view.canRedo()
                                }
                            )
                            Spacer(Modifier.height(AppLayoutContract.pageVerticalInset).testTag("note-editor-bottom-inset"))
                        }
                    }
                } else {
                    BasicTextField(
                        value = fieldValue,
                        onValueChange = { value ->
                            val previous = fieldValue
                            fieldValue = value
                            updateText(previous, value)
                        },
                        modifier = Modifier.fillMaxWidth()
                            .appPageHorizontalInsets()
                            .focusRequester(bodyFocusRequester)
                            .testTag("note-editor-body")
                            .heightIn(min = AppEditorDimensions.bodyMinHeight),
                        textStyle = editorTextStyle,
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(LocalAppColors.current.primaryText),
                        decorationBox = { inner ->
                            Box(
                                modifier = Modifier.fillMaxWidth()
                                    .heightIn(min = AppEditorDimensions.bodyMinHeight),
                                contentAlignment = Alignment.TopStart
                            ) {
                                if (fieldValue.text.isEmpty()) {
                                    Text(
                                        "Начните писать…",
                                        style = editorTextStyle.copy(
                                            color = LocalAppColors.current.mutedText
                                        )
                                    )
                                }
                                inner()
                            }
                        }
                    )
                }
                }
            }
            if (note.type == RecordType.TASK && !isTaskListItem) {
                if (note.children.isEmpty()) {
                    item(key = "empty_nested_tasks") {
                        Text(
                            "Пока нет задач",
                            modifier = Modifier.fillMaxWidth().appPageHorizontalInsets().padding(vertical = AppSpacing.md),
                            color = LocalAppColors.current.secondaryText,
                            style = AppTypography.sectionLabelStyle()
                        )
                    }
                }
                itemsIndexed(displayedChildRows, key = { _, row -> row.key }) { index, row ->
                    val group = row.notes.size > 1
                    val rowSelected = group || row.notes.any { it.id in selectedChildIds }
                    val showDragHandle = selectedChildIds.isNotEmpty()
                    val cardBackground = mainCardBackground(
                        color = LocalAppColors.current.background,
                        selected = rowSelected,
                        isBaseColor = true,
                        dark = dark,
                        selectionColor = selectionColor
                    )
                    val child = row.notes.first()
                    val childStatus = child.recordStatus()
                    val childText = child.blocks.toPlainText().ifBlank { "Пустая задача" }
                    val childTextColor = if (childStatus == RecordStatus.COMPLETED) {
                        LocalAppColors.current.secondaryText
                    } else {
                        LocalAppColors.current.primaryText
                    }
                    RecordCardSurface(
                        background = cardBackground,
                        showDivider = index != displayedChildRows.lastIndex,
                        modifier = Modifier.fillMaxWidth()
                            .animateItemPlacement(animationSpec = tween(durationMillis = CARD_REORDER_ANIMATION_DURATION_MILLIS))
                    ) {
                        RecordCardLayout(
                            minHeight = CardDimensions.contentHeight,
                            trailingInset = if (showDragHandle) CardDimensions.horizontalInset else 0.dp
                        ) {
                            if (group) {
                                RecordCardContentSlot(
                                    endInset = if (showDragHandle) 0.dp else CardDimensions.horizontalInset,
                                    fillMaxHeight = false
                                ) {
                                    Text(
                                        "Группа",
                                        modifier = Modifier.fillMaxWidth(),
                                        color = LocalAppColors.current.primaryText,
                                        style = AppTypography.cardPreviewStyle()
                                    )
                                }
                            } else {
                                RecordCardContentSlot(
                                    endInset = if (showDragHandle) 0.dp else CardDimensions.horizontalInset,
                                    fillMaxHeight = false
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                    TaskStatusMarker(status = childStatus)
                                    Spacer(Modifier.width(AppRowDimensions.taskStatusToTextGap))
                                    Text(
                                        childText,
                                        modifier = Modifier.weight(1f).pointerInput(child.id, selectedChildIds) {
                                            detectTapGestures(
                                                onTap = {
                                                    if (selectedChildIds.isNotEmpty()) {
                                                        selectedChildIds = if (child.id in selectedChildIds) {
                                                            selectedChildIds - child.id
                                                        } else {
                                                            selectedChildIds + child.id
                                                        }
                                                    } else {
                                                        autoFocusChildId = null
                                                        selectedChildId = child.id
                                                    }
                                                },
                                                onLongPress = { selectedChildIds = selectedChildIds + child.id }
                                            )
                                        },
                                        color = childTextColor,
                                        style = AppTypography.cardPreviewStyle(),
                                        textDecoration = if (childStatus == RecordStatus.COMPLETED) {
                                            TextDecoration.LineThrough
                                        } else {
                                            TextDecoration.None
                                        }
                                    )
                                    }
                                }
                            }
                            ReorderableCardHandleSlot(
                                visible = showDragHandle,
                                showHandle = showDragHandle,
                                handleColor = LocalAppColors.current.secondaryText
                            )
                        }
                    }
                }
            }
            }
        }
    }
    if (showDeleteSelectedChildrenConfirmation && selectedChildIds.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showDeleteSelectedChildrenConfirmation = false },
            title = { Text("Удалить подзадачи?") },
            text = {
                Text(
                    if (selectedChildIds.size == 1) "Выбранная подзадача будет удалена."
                    else "Выбранные подзадачи будут удалены."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val idsToDelete = selectedChildIds
                    onChange(withUpdatedRecordChildren(note, note.children.filterNot { it.id in idsToDelete }))
                    selectedChildIds = emptySet()
                    showDeleteSelectedChildrenConfirmation = false
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSelectedChildrenConfirmation = false }) {
                    Text("Отмена")
                }
            }
        )
    }
    if (datePickerVisible) {
        DatePickerDialog(
            onDismissRequest = { datePickerVisible = false },
            confirmButton = {
                TextButton(onClick = {
                    val selectedDate = datePickerState.selectedDateMillis
                    if (selectedDate != null) {
                        onChange(note.copy(
                            status = if (note.recordStatus() == RecordStatus.MISSED) RecordStatus.MISSED else note.status,
                            dateMode = pendingDateMode,
                            dateAt = selectedDate,
                            deadlineResumeOverride = false
                        ))
                    }
                    datePickerVisible = false
                }) { Text("Готово") }
            },
            dismissButton = {
                TextButton(onClick = { datePickerVisible = false }) { Text("Отмена") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
    if (homeDatePickerVisible) {
        DatePickerDialog(
            onDismissRequest = { homeDatePickerVisible = false },
            confirmButton = {
                TextButton(onClick = {
                    homeDatePickerState.selectedDateMillis?.let { selectedDate ->
                        onChange(note.copy(scheduledAt = selectedDate, showOnHome = true))
                    }
                    homeDatePickerVisible = false
                }) { Text("Готово") }
            },
            dismissButton = {
                TextButton(onClick = { homeDatePickerVisible = false }) { Text("Отмена") }
            }
        ) {
            DatePicker(state = homeDatePickerState)
        }
    }
    if (manualSessionDialogVisible && isTaskListItem) {
        val currentTitle = note.titleText.takeIf { note.titleEnabled && it.isNotBlank() }
            ?: note.blocks.toPlainText().lineSequence().firstOrNull()?.trim().orEmpty().ifBlank { "Задача" }
        AddWorkSessionDialog(
            taskId = note.id,
            parentTaskId = parentTaskId,
            taskTitle = parentTaskTitle ?: "Задача",
            subtaskTitle = currentTitle,
            onDismiss = { manualSessionDialogVisible = false },
            onSave = { session ->
                onTimeTrackingStateChange(
                    TimeTrackingEngine.addManualSession(timeTrackingState, session)
                )
                manualSessionDialogVisible = false
            }
        )
    }
}

@Composable
private fun NoteFormattingToolbar(
    editor: NoteDocumentEditText?,
    onPasteLink: (LinkDocumentBlock) -> Unit,
    onAddImage: () -> Unit,
    onEditorChanged: () -> Unit
) {
    var paragraphMenuExpanded by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    val colors = LocalAppColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboardManager = remember(context) {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    }
    fun readClipboardLink(): LinkDocumentBlock? {
        val clip = clipboardManager.primaryClip ?: return null
        for (index in 0 until clip.itemCount) {
            val text = clip.getItemAt(index).coerceToText(context)?.toString() ?: continue
            NoteLinkFactory.create(text)?.let { return it }
        }
        return null
    }
    var clipboardLink by remember(clipboardManager) {
        mutableStateOf(readClipboardLink())
    }
    DisposableEffect(clipboardManager, context) {
        val listener = ClipboardManager.OnPrimaryClipChangedListener {
            clipboardLink = readClipboardLink()
        }
        clipboardManager.addPrimaryClipChangedListener(listener)
        onDispose { clipboardManager.removePrimaryClipChangedListener(listener) }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.background,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .height(48.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NoteInlineStyleButton(
                "B", InlineTextStyleType.BOLD, editor, revision,
                onEditorChanged = { revision++; onEditorChanged() },
                bold = true
            )
            NoteInlineStyleButton(
                "I", InlineTextStyleType.ITALIC, editor, revision,
                onEditorChanged = { revision++; onEditorChanged() },
                italic = true
            )
            NoteInlineStyleButton(
                "S", InlineTextStyleType.STRIKETHROUGH, editor, revision,
                onEditorChanged = { revision++; onEditorChanged() }
            )

            Box {
                IconButton(onClick = { paragraphMenuExpanded = true }, enabled = editor != null) {
                    Text("H", color = colors.primaryText, fontWeight = FontWeight.SemiBold)
                }
                DropdownMenu(
                    expanded = paragraphMenuExpanded,
                    onDismissRequest = { paragraphMenuExpanded = false }
                ) {
                    DropdownMenuItem(text = { Text("Заголовок 1") }, onClick = {
                        paragraphMenuExpanded = false
                        editor?.setCurrentParagraphStyle(NoteParagraphStyle.HEADING_1)
                        revision++
                        onEditorChanged()
                    })
                    DropdownMenuItem(text = { Text("Заголовок 2") }, onClick = {
                        paragraphMenuExpanded = false
                        editor?.setCurrentParagraphStyle(NoteParagraphStyle.HEADING_2)
                        revision++
                        onEditorChanged()
                    })
                    DropdownMenuItem(text = { Text("Заголовок 3") }, onClick = {
                        paragraphMenuExpanded = false
                        editor?.setCurrentParagraphStyle(NoteParagraphStyle.HEADING_3)
                        revision++
                        onEditorChanged()
                    })
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Маркированный список") }, onClick = {
                        paragraphMenuExpanded = false
                        editor?.setCurrentParagraphStyle(NoteParagraphStyle.BULLET)
                        revision++
                        onEditorChanged()
                    })
                    DropdownMenuItem(text = { Text("Нумерованный список") }, onClick = {
                        paragraphMenuExpanded = false
                        editor?.setCurrentParagraphStyle(NoteParagraphStyle.NUMBERED)
                        revision++
                        onEditorChanged()
                    })
                }
            }

            IconButton(
                onClick = {
                    clipboardLink?.let { link -> onPasteLink(link.copy(id = newDocumentBlockId())) }
                    revision++
                    onEditorChanged()
                },
                enabled = editor != null && clipboardLink != null
            ) {
                Icon(
                    Icons.Outlined.Link,
                    contentDescription = "Вставить ссылку из буфера обмена",
                    tint = if (clipboardLink != null) colors.primaryText else colors.mutedText
                )
            }

            IconButton(
                onClick = onAddImage,
                enabled = editor != null
            ) {
                Icon(
                    Icons.Outlined.Image,
                    contentDescription = "Добавить изображение",
                    tint = colors.primaryText
                )
            }
        }
    }
}

@Composable
private fun NoteInlineStyleButton(
    label: String,
    type: InlineTextStyleType,
    editor: NoteDocumentEditText?,
    revision: Int,
    onEditorChanged: () -> Unit,
    bold: Boolean = false,
    italic: Boolean = false
) {
    val colors = LocalAppColors.current
    val active = remember(revision, editor) { editor?.isInlineStyleActive(type) == true }
    IconButton(
        onClick = {
            editor?.toggleInlineStyle(type)
            onEditorChanged()
        },
        enabled = editor != null
    ) {
        Text(
            label,
            color = if (active) colors.accent else colors.primaryText,
            fontWeight = if (bold || active) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
            textDecoration = if (type == InlineTextStyleType.STRIKETHROUGH) TextDecoration.LineThrough else TextDecoration.None
        )
    }
}

 
private enum class EditorPlaceholderKind {
    DESCRIPTION, UNDO, REDO, DELETE, MORE
}

@Composable
private fun EditorPlaceholderIcon(
    kind: EditorPlaceholderKind,
    contentDescription: String,
    tint: Color = androidx.compose.material3.LocalContentColor.current
) {
    Canvas(
        modifier = Modifier.size(16.dp)
            .semantics { this.contentDescription = contentDescription }
    ) {
        val scale = size.width / 16f
        fun p(value: Float) = value * scale
        val line = 1.dp.toPx()
        val stroke = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRect(color = tint.copy(alpha = 0.65f), style = Stroke(width = line))
        when (kind) {
            EditorPlaceholderKind.DESCRIPTION -> {
                val path = Path().apply {
                    moveTo(p(5f), p(3f))
                    lineTo(p(9f), p(3f))
                    lineTo(p(11f), p(5f))
                    lineTo(p(11f), p(13f))
                    lineTo(p(5f), p(13f))
                    close()
                    moveTo(p(9f), p(3f))
                    lineTo(p(9f), p(5f))
                    lineTo(p(11f), p(5f))
                }
                drawPath(path, tint, style = stroke)
                drawLine(tint, androidx.compose.ui.geometry.Offset(p(6.5f), p(8f)), androidx.compose.ui.geometry.Offset(p(9.5f), p(8f)), line)
                drawLine(tint, androidx.compose.ui.geometry.Offset(p(6.5f), p(10f)), androidx.compose.ui.geometry.Offset(p(9.5f), p(10f)), line)
            }
            EditorPlaceholderKind.UNDO, EditorPlaceholderKind.REDO -> {
                val left = kind == EditorPlaceholderKind.UNDO
                val path = Path().apply {
                    if (left) {
                        moveTo(p(11.5f), p(5.5f)); lineTo(p(8f), p(5.5f)); lineTo(p(5f), p(8f)); lineTo(p(8f), p(10.5f))
                        moveTo(p(5f), p(8f)); lineTo(p(11f), p(8f)); lineTo(p(12f), p(9f)); lineTo(p(12f), p(11f))
                    } else {
                        moveTo(p(4.5f), p(5.5f)); lineTo(p(8f), p(5.5f)); lineTo(p(11f), p(8f)); lineTo(p(8f), p(10.5f))
                        moveTo(p(11f), p(8f)); lineTo(p(5f), p(8f)); lineTo(p(4f), p(9f)); lineTo(p(4f), p(11f))
                    }
                }
                drawPath(path, tint, style = stroke)
            }
            EditorPlaceholderKind.DELETE -> {
                drawLine(tint, androidx.compose.ui.geometry.Offset(p(4f), p(5f)), androidx.compose.ui.geometry.Offset(p(12f), p(5f)), line)
                drawLine(tint, androidx.compose.ui.geometry.Offset(p(6f), p(3.5f)), androidx.compose.ui.geometry.Offset(p(10f), p(3.5f)), line)
                drawRoundRect(
                    color = tint,
                    topLeft = androidx.compose.ui.geometry.Offset(p(5f), p(6f)),
                    size = androidx.compose.ui.geometry.Size(p(6f), p(7f)),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(p(0.7f)),
                    style = stroke
                )
                drawLine(tint, androidx.compose.ui.geometry.Offset(p(7f), p(7.5f)), androidx.compose.ui.geometry.Offset(p(7f), p(11f)), line)
                drawLine(tint, androidx.compose.ui.geometry.Offset(p(9f), p(7.5f)), androidx.compose.ui.geometry.Offset(p(9f), p(11f)), line)
            }
            EditorPlaceholderKind.MORE -> {
                drawCircle(tint, p(1f), androidx.compose.ui.geometry.Offset(p(8f), p(4.5f)))
                drawCircle(tint, p(1f), androidx.compose.ui.geometry.Offset(p(8f), p(8f)))
                drawCircle(tint, p(1f), androidx.compose.ui.geometry.Offset(p(8f), p(11.5f)))
            }
        }
    }
}
