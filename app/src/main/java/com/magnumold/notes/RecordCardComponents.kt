package com.magnumold.notes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

@Composable
internal fun MainCardHeader(
    text: String,
    textColor: Color,
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    unifiedCardTitle: Boolean = false
) {
    val latestOnClick by rememberUpdatedState(onClick)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val textInteractionModifier = if (onClick != null || onLongPress != null) {
        Modifier.pointerInput(Unit) {
            detectTapGestures(
                onTap = { latestOnClick?.invoke() },
                onLongPress = { latestOnLongPress?.invoke() }
            )
        }
    } else {
        Modifier
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text,
            modifier = Modifier.weight(1f).then(textInteractionModifier),
            style = if (unifiedCardTitle) AppTypography.unifiedCardTitleStyle() else AppTypography.cardPreviewStyle(),
            color = textColor
        )
    }
}

@Composable
internal fun mainCardTextColor(color: Color, isBaseColor: Boolean): Color =
    if (isBaseColor) LocalAppColors.current.primaryText
    else noteTextColor(color, LocalAppColors.current.background)

@Composable
private fun cardSecondaryTextColor(textColor: Color, isBaseColor: Boolean): Color =
    if (isBaseColor) LocalAppColors.current.secondaryText else textColor.copy(alpha = 0.72f)

internal fun mainCardBackground(
    color: Color,
    selected: Boolean,
    isBaseColor: Boolean,
    dark: Boolean,
    selectionColor: Color?
): Color = when {
    !selected -> color
    isBaseColor -> selectionColor ?: if (dark) Color(0xFF1C2B40) else Color(0xFFEAF2FF)
    else -> lerp(color, Color(0xFF808080), if (dark) 0.07f else 0.14f)
}

/**
 * Shared card surface for main-list cards, grouped placeholders and nested rows.
 * Owns the full-width background and divider; each card supplies its content layout.
 */
@Composable
internal fun RecordCardSurface(
    background: Color,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth().background(background)) {
        content()
        if (showDivider) {
            HorizontalDivider(
                color = LocalAppColors.current.divider,
                thickness = CardDimensions.dividerThickness
            )
        }
    }
}

/**
 * Canonical row shell shared by main cards, purchase rows and task subcards.
 * Callers provide only feature content; the row sizing and trailing rail are
 * owned here so nested cards cannot grow a parallel layout implementation.
 */
@Composable
internal fun RecordCardLayout(
    modifier: Modifier = Modifier,
    minHeight: androidx.compose.ui.unit.Dp,
    trailingInset: androidx.compose.ui.unit.Dp = 0.dp,
    topInset: androidx.compose.ui.unit.Dp = 0.dp,
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    intrinsicHeight: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    var rowModifier = Modifier.fillMaxWidth()
        .padding(top = topInset, bottom = bottomInset, end = trailingInset)
        .heightIn(min = minHeight)
    if (intrinsicHeight) rowModifier = rowModifier.height(IntrinsicSize.Min)
    Row(
        modifier = modifier.then(rowModifier),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * Canonical weighted content column. The caller supplies only the feature's
 * content and any existing interaction modifier; edge and vertical insets
 * remain controlled by the shared card layout system.
 */
@Composable
internal fun RowScope.RecordCardContentSlot(
    modifier: Modifier = Modifier,
    startInset: androidx.compose.ui.unit.Dp = CardDimensions.horizontalInset,
    endInset: androidx.compose.ui.unit.Dp = CardDimensions.horizontalInset,
    topInset: androidx.compose.ui.unit.Dp = CardDimensions.verticalInset,
    bottomInset: androidx.compose.ui.unit.Dp = CardDimensions.verticalInset,
    fillMaxHeight: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier.weight(1f, fill = fillMaxHeight)
            .then(if (fillMaxHeight) Modifier.fillMaxHeight() else Modifier)
            .then(modifier)
            .padding(start = startInset, top = topInset, end = endInset, bottom = bottomInset),
        content = content
    )
}

@Composable
internal fun NestedRecordCard(
    selected: Boolean,
    dark: Boolean,
    selectionColor: Color,
    showDivider: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val background = mainCardBackground(
        color = LocalAppColors.current.background,
        selected = selected,
        isBaseColor = true,
        dark = dark,
        selectionColor = selectionColor
    )
    RecordCardSurface(
        background = background,
        modifier = modifier,
        showDivider = showDivider
    ) {
        content()
    }
}

@Composable
internal fun NestedRecordRow(
    modifier: Modifier = Modifier,
    topInset: androidx.compose.ui.unit.Dp = CardDimensions.nestedRowVerticalInset,
    content: @Composable RowScope.() -> Unit
) {
    RecordCardLayout(
        modifier = modifier,
        minHeight = CardDimensions.nestedRowContentMinHeight,
        topInset = topInset,
        bottomInset = CardDimensions.nestedRowVerticalInset,
        content = content
    )
}

@Composable
internal fun DraggedNotesGroup(
    notes: List<Note>,
    dark: Boolean,
    noteColors: List<Color>,
    customSelectionColor: Color? = null,
    anchorNoteId: Long,
    rowHeight: androidx.compose.ui.unit.Dp,
    showDragHandle: Boolean = true,
    modifier: Modifier = Modifier
) {
    val anchorNote = notes.firstOrNull { it.id == anchorNoteId } ?: notes.first()
    val groupColor = if (anchorNote.colorIndex == 0) {
        LocalAppColors.current.background
    } else {
        noteColors[anchorNote.colorIndex - 1]
    }
    val groupTextColor = mainCardTextColor(groupColor, anchorNote.colorIndex == 0)
    val selectedBackground = mainCardBackground(
        color = groupColor,
        selected = true,
        isBaseColor = anchorNote.colorIndex == 0,
        dark = dark,
        selectionColor = customSelectionColor
    )
    RecordCardSurface(
        background = selectedBackground,
        modifier = modifier.height(rowHeight)
    ) {
        RecordCardLayout(
            modifier = Modifier.fillMaxHeight(),
            minHeight = rowHeight - CardDimensions.dividerThickness,
            trailingInset = if (showDragHandle) CardDimensions.horizontalInset else 0.dp
        ) {
            RecordCardContentSlot(
                startInset = CardDimensions.horizontalInset,
                endInset = if (showDragHandle) 0.dp else CardDimensions.horizontalInset,
                topInset = AppSpacing.md,
                bottomInset = 0.dp
            ) {
                MainCardHeader(
                    text = "Группа",
                    textColor = groupTextColor,
                )
            }
            ReorderableCardHandleSlot(
                visible = showDragHandle,
                showHandle = showDragHandle,
                handleColor = LocalAppColors.current.secondaryText
            )
        }
    }
}

/**
 * Each card icon slot has its own 16dp start inset followed by a 12×24dp visual area.
 * Card insets and touch targets remain owned by the parent layout.
 */
@Composable
internal fun CardIconSlot(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .padding(start = CardDimensions.iconSlotStartInset)
            .size(width = CardDimensions.handleVisualWidth, height = CardDimensions.handleVisualHeight),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Shared trailing drag-handle slot for primary record cards.
 *
 * The slot is 12dp wide and 24dp high; the icon drawing stays on its 24dp canvas.
 * The shared 20dp trailing inset is applied by the parent card row.
 * The 40dp drag hit target is handled independently by cardReorderGesture.
 */
@Composable
internal fun ReorderableCardHandleSlot(
    visible: Boolean,
    showHandle: Boolean,
    handleColor: Color,
    modifier: Modifier = Modifier,
    handleTestTag: String? = null,
    slotTestTag: String? = null,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val slotWidth = if (visible) CardDimensions.reorderableIconSlotWidth else 0.dp

    Box(
        modifier = Modifier
            .width(slotWidth)
            .fillMaxHeight()
            .then(modifier)
            .then(if (slotTestTag == null) Modifier else Modifier.testTag(slotTestTag))
    ) {
        if (showHandle) {
            val handleModifier = if (handleTestTag == null) {
                Modifier
            } else {
                Modifier.testTag(handleTestTag)
            }
            CardIconSlot(
                modifier = Modifier.align(Alignment.Center).then(handleModifier)
            ) {
                DragHandleIcon(color = handleColor)
            }
        }
        content()
    }
}
@Composable
internal fun RecordCardPinSlot(
    visible: Boolean,
    textColor: Color,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    if (!visible) return
    CardIconSlot(
        modifier = modifier.then(if (testTag == null) Modifier else Modifier.testTag(testTag))
    ) {
        AppIcon(
            NoteIcon.Pin,
            contentDescription = "Закреплено",
            tint = LocalAppColors.current.secondaryText,
            modifier = Modifier.requiredSize(CardDimensions.handleDrawingSize),
            iconSize = CardDimensions.handleDrawingSize
        )
    }
}

@Composable
private fun RecordCardSideControls(
    note: Note,
    showQuickAction: Boolean,
    textColor: Color,
    minimumHeight: androidx.compose.ui.unit.Dp,
    onQuickAction: () -> Unit
) {
    val actionIcon = when (note.type) {
        RecordType.TIMER -> if (note.timerEndsAtMillis != null) Icons.Outlined.PauseCircleOutline else Icons.Outlined.PlayCircleOutline
        else -> if (note.status == RecordStatus.COMPLETED) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked
    }
    val actionLabel = when (note.type) {
        RecordType.TIMER -> if (note.timerEndsAtMillis != null) "Пауза таймера" else "Запустить таймер"
        else -> if (note.status == RecordStatus.COMPLETED) "Вернуть в список" else "Отметить выполненным"
    }
    val actionTint = if (note.status == RecordStatus.COMPLETED) {
        LocalAppColors.current.success
    } else {
        textColor.copy(alpha = 0.82f)
    }

    Column(
        modifier = Modifier
            .width(CardDimensions.reorderableRailWidth)
            .heightIn(min = minimumHeight)
            .fillMaxHeight()
            .padding(top = CardDimensions.sideRailTopInset),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showQuickAction) {
            Box(
                modifier = Modifier.size(CardDimensions.sideRailControlSize)
                    .clickable(onClick = onQuickAction),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = actionIcon,
                    contentDescription = actionLabel,
                    tint = actionTint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}


@Composable
internal fun DragHandleIcon(
    modifier: Modifier = Modifier,
    color: Color = LocalAppColors.current.secondaryText,
    compressed: Boolean = false
) {
    Canvas(
        modifier = modifier.requiredSize(CardDimensions.handleDrawingSize)
            .semantics { contentDescription = "Переместить" }
    ) {
        val radius = 1.25.dp.toPx()
        // Dot centers are spread so the outer painted bounds are exactly 12dp wide.
        val xPositions = listOf(size.width * 0.30208334f, size.width * 0.6979167f)
        val yPositions = listOf(size.height * 0.25f, size.height * 0.5f, size.height * 0.75f)
        yPositions.forEach { y ->
            xPositions.forEach { x ->
                drawCircle(
                    color = color,
                    radius = radius,
                    center = Offset(x, y)
                )
            }
        }
    }
}

internal fun recordCardPrimaryText(note: Note): String {
    val text = note.titleText.trim()
    return when (note.type) {
        RecordType.TIMER -> text.ifBlank { "Таймер" }
        RecordType.NUTRITION -> note.nutritionItems.joinToString("\n") { it.productName }.ifBlank { text.ifBlank { "Запись КБЖУ" } }
        RecordType.WORKOUT -> text.ifBlank { "Тренировка" }
        else -> if ((note.type == RecordType.TASK || note.type == RecordType.PURCHASE || note.titleEnabled) && text.isNotBlank()) {
            text
        } else {
            note.blocks.asSequence().mapNotNull { block ->
                block.text.lineSequence().map(String::trim).firstOrNull { line -> line.isNotEmpty() }
            }.firstOrNull() ?: "Пустая заметка"
        }
    }
}


internal data class PurchaseCardPreview(
    val price: String?,
    val quantity: String?,
    val unitPrice: String?,
    val status: String?
)

internal fun purchaseCardPreview(
    note: Note,
    enabledFields: Set<String> = CardPreviewField.defaults
): PurchaseCardPreview? {
    if (note.type != RecordType.PURCHASE) return null
    fun on(field: CardPreviewField) = field.key in enabledFields
    fun amount(value: Double) = PurchaseOperations.formatAmount(value)
    val price = if (on(CardPreviewField.PURCHASE_PRICE) &&
        (note.purchaseUnitPrice > 0 || note.purchaseQuantity != 1.0)
    ) "${PurchaseOperations.formatAmount(PurchaseOperations.totalCost(note.purchaseQuantity, note.purchaseUnitPrice))} ₽" else null
    val quantity = if (on(CardPreviewField.PURCHASE_QUANTITY)) "${amount(note.purchaseQuantity)} ед." else null
    val unitPrice = if (price != null && quantity != null && note.purchaseQuantity > 1.0) {
        "${amount(note.purchaseUnitPrice)} ₽/ед."
    } else null
    val status = if (on(CardPreviewField.PURCHASE_STATUS) && note.status == RecordStatus.COMPLETED) {
        "Куплено"
    } else null
    return if (price == null && quantity == null && unitPrice == null && status == null) null
    else PurchaseCardPreview(price, quantity, unitPrice, status)
}

internal fun recordCardSecondaryText(note: Note, nowMillis: Long = System.currentTimeMillis(), enabledFields: Set<String> = CardPreviewField.defaults): String? {
    fun amount(value: Double) = PurchaseOperations.formatAmount(value)
    fun on(field: CardPreviewField) = field.key in enabledFields
    val parts = when (note.type) {
        RecordType.TASK -> buildList {
            if (on(CardPreviewField.TASK_STATUS)) add(recordStatusCompactText(note.recordStatus()))
            if (on(CardPreviewField.TASK_PROGRESS) && note.children.isNotEmpty()) add("${note.children.count { it.recordStatus() == RecordStatus.COMPLETED }}/${note.children.size}")
            if (on(CardPreviewField.TASK_DATE)) note.dateAt?.let { ts ->
                add((if (note.dateMode == RecordDateMode.DEADLINE) "до " else "на ") + formatRecordShortDate(ts))
            }
        }
        RecordType.NUTRITION -> if (note.nutritionCalories == 0.0 && note.nutritionProtein == 0.0 &&
            note.nutritionFat == 0.0 && note.nutritionCarbs == 0.0 && note.nutritionGrams == 0.0
        ) emptyList() else buildList {
            if (on(CardPreviewField.NUTRITION_CALORIES)) add("${NutritionOperations.formatCalories(note.nutritionCalories)} ккал")
            if (on(CardPreviewField.NUTRITION_PROTEIN)) add("б ${amount(note.nutritionProtein)}")
            if (on(CardPreviewField.NUTRITION_FAT)) add("ж ${amount(note.nutritionFat)}")
            if (on(CardPreviewField.NUTRITION_CARBS)) add("у ${amount(note.nutritionCarbs)}")
            if (on(CardPreviewField.NUTRITION_GRAMS) && note.nutritionGrams > 0) add("${amount(note.nutritionGrams)} г")
        }
        RecordType.PURCHASE -> purchaseCardPreview(note, enabledFields)?.let { preview ->
            listOfNotNull(
                listOfNotNull(preview.price, preview.quantity, preview.unitPrice).joinToString(" · ").takeIf { it.isNotBlank() },
                preview.status
            )
        }.orEmpty()
        RecordType.WORKOUT -> buildList {
            if (on(CardPreviewField.WORKOUT_SETS)) add("${note.workoutSets} × ${note.workoutReps} повторений")
            if (on(CardPreviewField.WORKOUT_WEIGHT) && note.workoutWeightKg > 0) add("${amount(note.workoutWeightKg)} кг")
            if (on(CardPreviewField.WORKOUT_STATUS) && note.status != RecordStatus.WAITING) add(recordStatusCompactText(note.status))
        }
        RecordType.TIMER -> buildList {
            val left = if (note.timerEndsAtMillis != null) TimerOperations.remainingSeconds(note.timerEndsAtMillis, nowMillis) else note.timerRemainingSeconds ?: note.timerDurationSeconds
            if (on(CardPreviewField.TIMER_REMAINING)) add("Осталось ${TimerOperations.format(left)}")
            if (on(CardPreviewField.TIMER_STATUS)) add(when (note.status) {
                RecordStatus.IN_PROGRESS -> "Выполняется"
                RecordStatus.PAUSED -> "Пауза"
                RecordStatus.COMPLETED -> "Завершён"
                else -> "Ожидает"
            })
            if (on(CardPreviewField.TIMER_DURATION)) add("Длительность ${TimerOperations.format(note.timerDurationSeconds)}")
        }
        else -> emptyList()
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

internal fun recordStatusCompactText(status: RecordStatus): String = when (status) {
    RecordStatus.WAITING -> "Ожидает"
    RecordStatus.IN_PROGRESS -> "Выполняется"
    RecordStatus.PAUSED -> "Остановлена"
    RecordStatus.COMPLETED -> "Завершена"
    RecordStatus.CANCELLED -> "Отменена"
    RecordStatus.MISSED -> "Просрочена"
}

internal fun recordStatusText(status: RecordStatus): String = recordStatusCompactText(status)


@Composable
internal fun TaskStatusMarker(status: RecordStatus) {
    val colors = LocalAppColors.current
    val tint = recordStatusColor(status, colors)
    val icon = when (status) {
        RecordStatus.WAITING -> Icons.Outlined.Schedule
        RecordStatus.IN_PROGRESS -> Icons.Outlined.PlayCircleOutline
        RecordStatus.PAUSED -> Icons.Outlined.PauseCircleOutline
        RecordStatus.COMPLETED -> Icons.Outlined.CheckCircle
        RecordStatus.CANCELLED -> Icons.Outlined.Block
        RecordStatus.MISSED -> Icons.Outlined.WarningAmber
    }
    val description = recordStatusCompactText(status)
    Icon(
        imageVector = icon,
        contentDescription = description,
        tint = tint,
        modifier = Modifier.size(AppRowDimensions.statusGlyphSlot)
    )
}

/**
 * Keeps a 22dp visual slot in the Row while centering a 40dp touch target
 * over that slot. The target is allowed to extend into the surrounding space.
 */
@Composable
internal fun TaskStatusButton(status: RecordStatus, onClick: () -> Unit) {
    Box(
        modifier = Modifier.layout { measurable, _ ->
            val targetSize = AppRowDimensions.controlTouchTarget.roundToPx()
            val slotWidth = AppRowDimensions.statusGlyphSlot.roundToPx()
            val placeable = measurable.measure(
                androidx.compose.ui.unit.Constraints.fixed(targetSize, targetSize)
            )
            layout(slotWidth, targetSize) {
                placeable.placeRelative((slotWidth - targetSize) / 2, 0)
            }
        }
    ) {
        Box(
            modifier = Modifier.size(AppRowDimensions.controlTouchTarget).clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            TaskStatusMarker(status)
        }
    }
}
internal fun nutritionDailyCardTitle(createdAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val createdCalendar = java.util.Calendar.getInstance().apply { timeInMillis = createdAtMillis }
    val currentCalendar = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
    val pattern = if (createdCalendar.get(java.util.Calendar.YEAR) == currentCalendar.get(java.util.Calendar.YEAR)) {
        "d MMMM"
    } else {
        "d MMMM yyyy"
    }
    val date = java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault()).format(java.util.Date(createdAtMillis))
    return "Рацион $date"
}

private fun isSameNutritionCalendarDay(firstMillis: Long, secondMillis: Long): Boolean {
    val first = java.util.Calendar.getInstance().apply { timeInMillis = firstMillis }
    val second = java.util.Calendar.getInstance().apply { timeInMillis = secondMillis }
    return first.get(java.util.Calendar.ERA) == second.get(java.util.Calendar.ERA) &&
        first.get(java.util.Calendar.YEAR) == second.get(java.util.Calendar.YEAR) &&
        first.get(java.util.Calendar.DAY_OF_YEAR) == second.get(java.util.Calendar.DAY_OF_YEAR)
}

@Composable
private fun NutritionMealGroupsContent(
    note: Note,
    textColor: Color,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val mealGroups = note.nutritionItems.groupBy { it.mealId }
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = AppSpacing.lg).pointerInput(note.id) {
            detectTapGestures(onTap = { onClick() }, onLongPress = { onLongPress() })
        },
        verticalArrangement = Arrangement.spacedBy(AppSpacing.lg)
    ) {
        mealGroups.values.forEachIndexed { index, mealItems ->
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                val mealCalories = NutritionOperations.sumAmounts(mealItems.map { it.calories })
                val mealProtein = NutritionOperations.sumAmounts(mealItems.map { it.protein })
                val mealFat = NutritionOperations.sumAmounts(mealItems.map { it.fat })
                val mealCarbs = NutritionOperations.sumAmounts(mealItems.map { it.carbs })
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    Text(
                        "№${index + 1}",
                        style = AppTypography.cardSecondaryStyle(),
                        color = textColor
                    )
                    Text(
                        "${NutritionOperations.formatCalories(mealCalories)} ккал · б ${NutritionOperations.formatAmount(mealProtein)} · ж ${NutritionOperations.formatAmount(mealFat)} · у ${NutritionOperations.formatAmount(mealCarbs)}",
                        modifier = Modifier.weight(1f),
                        style = AppTypography.cardSecondaryStyle(),
                        color = textColor.copy(alpha = 0.76f)
                    )
                }
                mealItems.forEach { item ->
                    Text(
                        item.productName,
                        style = AppTypography.secondaryStyle(),
                        color = LocalAppColors.current.secondaryText
                    )
                }
            }
        }
    }
}

@Composable
internal fun NoteRow(
    note: Note, dark: Boolean, noteColors: List<Color>, customSelectionColor: Color? = null, pinned: Boolean, selected: Boolean,
    onClick: () -> Unit, onLongPress: () -> Unit,
    colorSwipeEnabled: Boolean, onChangeColor: (Int) -> Unit,
    interactiveCards: Boolean = false,
    onQuickAction: () -> Unit = {},
    onResetAction: () -> Unit = {},
    onDeleteRequest: () -> Unit = {},
    showDragHandle: Boolean = false,
    showSecondaryPreview: Boolean = true,
    previewFields: Set<String> = CardPreviewField.defaults,
    onMeasuredHeight: (Int) -> Unit = {},
    onNutritionExpansionChanged: () -> Unit = {}
) {
    val firstLine = recordCardPrimaryText(note)
    val context = LocalContext.current
    val nutritionExpansionStore = remember(context) {
        NutritionCardExpansionStore(context.getSharedPreferences("nutrition_card_expansion", android.content.Context.MODE_PRIVATE))
    }
    var swipeProgress by remember(note.id) { mutableFloatStateOf(0f) }
    val fillAnimation = remember(note.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val rowColor = if (note.colorIndex == 0) LocalAppColors.current.background else noteColors[note.colorIndex - 1]
    val nextColorIndex = (note.colorIndex + 1) % 7
    val nextColor = if (nextColorIndex == 0) LocalAppColors.current.background else noteColors[nextColorIndex - 1]
    var swipeFromColor by remember(note.id) { mutableStateOf(rowColor) }
    var swipeToColor by remember(note.id) { mutableStateOf(rowColor) }
    var swipeFromIndex by remember(note.id) { mutableIntStateOf(note.colorIndex) }
    var swipeToIndex by remember(note.id) { mutableIntStateOf(note.colorIndex) }
    val rowTextColor = mainCardTextColor(rowColor, note.colorIndex == 0)
    val colorFraction = maxOf(swipeProgress, fillAnimation.value)
    // When entering or leaving the uncolored base state, animate only the
    // colored overlay alpha. Interpolating RGBA against an opaque base color
    // incorrectly changes the selected opacity during these two transitions.
    val displayedColor = when {
        swipeFromIndex == 0 && swipeToIndex != 0 ->
            swipeToColor.copy(alpha = swipeToColor.alpha * colorFraction)
        swipeFromIndex != 0 && swipeToIndex == 0 ->
            swipeFromColor.copy(alpha = swipeFromColor.alpha * (1f - colorFraction))
        else -> lerp(swipeFromColor, swipeToColor, colorFraction)
    }
    // Regular notes use a dedicated selection color; colored notes retain the previous muted overlay.
    val selectedBackground = mainCardBackground(
        color = displayedColor,
        selected = selected,
        isBaseColor = note.colorIndex == 0,
        dark = dark,
        selectionColor = customSelectionColor
    )
    RecordCardSurface(
        background = selectedBackground,
        modifier = Modifier.fillMaxWidth()
            .onSizeChanged { onMeasuredHeight(it.height) }
            .pointerInput(note.id, note.colorIndex, colorSwipeEnabled) {
                    if (colorSwipeEnabled) {
                        var horizontalDistance = 0f
                        var colorSwipeStarted = false
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, dragAmount ->
                                horizontalDistance += dragAmount
                                if (horizontalDistance > 0f && !colorSwipeStarted) {
                                    swipeFromColor = rowColor
                                    swipeToColor = nextColor
                                    swipeFromIndex = note.colorIndex
                                    swipeToIndex = nextColorIndex
                                    colorSwipeStarted = true
                                }
                                swipeProgress = if (horizontalDistance > 0f) (horizontalDistance / size.width.toFloat()).coerceIn(0f, 1f) else 0f
                                change.consume()
                            },
                            onDragEnd = {
                                val completed = horizontalDistance >= 60.dp.toPx()
                                val currentProgress = swipeProgress
                                scope.launch {
                                    fillAnimation.snapTo(currentProgress)
                                    if (completed) {
                                        fillAnimation.animateTo(1f, tween(180))
                                        onChangeColor(nextColorIndex)
                                        swipeFromColor = nextColor
                                        swipeToColor = nextColor
                                        swipeFromIndex = nextColorIndex
                                        swipeToIndex = nextColorIndex
                                    } else {
                                        fillAnimation.animateTo(0f, tween(160))
                                        swipeFromColor = rowColor
                                        swipeToColor = rowColor
                                        swipeFromIndex = note.colorIndex
                                        swipeToIndex = note.colorIndex
                                    }
                                    swipeProgress = 0f
                                    fillAnimation.snapTo(0f)
                                }
                                horizontalDistance = 0f
                                colorSwipeStarted = false
                            },
                            onDragCancel = {
                                val currentProgress = swipeProgress
                                scope.launch {
                                    fillAnimation.snapTo(currentProgress)
                                    fillAnimation.animateTo(0f, tween(160))
                                    swipeFromColor = rowColor
                                    swipeToColor = rowColor
                                    swipeFromIndex = note.colorIndex
                                    swipeToIndex = note.colorIndex
                                    swipeProgress = 0f
                                    fillAnimation.snapTo(0f)
                                }
                                horizontalDistance = 0f
                                colorSwipeStarted = false
                            }
                        )
                    }
                }
    ) {
        if (note.type == RecordType.TIMER && interactiveCards) {
            TimerRecordCardContent(
                note = note,
                textColor = rowTextColor,
                pinned = pinned,
                onClick = onClick,
                onLongPress = onLongPress,
                onQuickAction = onQuickAction,
                onResetAction = onResetAction,
                onDeleteRequest = onDeleteRequest,
                showDragHandle = showDragHandle
            )
        } else {
        val hasQuickAction = interactiveCards &&
            note.type in setOf(RecordType.TASK, RecordType.TIMER, RecordType.WORKOUT)
        val hasSideRail = showDragHandle || pinned || hasQuickAction
        val railMinimumHeight = if (hasQuickAction) {
            CardDimensions.sideRailTopInset + CardDimensions.sideRailControlSize
        } else {
            CardDimensions.handleTouchTargetSize
        }
        RecordCardLayout(
            minHeight = CardDimensions.contentHeight,
            trailingInset = if (pinned || showDragHandle) CardDimensions.horizontalInset else 0.dp,
            intrinsicHeight = true
        ) {
            RecordCardContentSlot(
                endInset = if (hasSideRail) 0.dp else CardDimensions.horizontalInset,
                modifier = if (note.type == RecordType.NUTRITION) Modifier
                else Modifier.pointerInput(note.id, selected) {
                    detectTapGestures(
                        onTap = { onClick() },
                        onLongPress = { onLongPress() }
                    )
                }
            ) {
                val purchasedPurchase = note.type == RecordType.PURCHASE && note.status == RecordStatus.COMPLETED
                if (note.type == RecordType.PURCHASE && showSecondaryPreview) {
                    val preview = purchaseCardPreview(note, previewFields)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            firstLine,
                            modifier = Modifier.weight(1f).alignByBaseline(),
                            style = AppTypography.unifiedCardTitleStyle(),
                            color = if (purchasedPurchase) cardSecondaryTextColor(rowTextColor, note.colorIndex == 0) else rowTextColor,
                            maxLines = 3,
                            softWrap = true,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        preview?.price?.let { price ->
                            Text(
                                price,
                                modifier = Modifier
                                    .padding(start = AppSpacing.sm)
                                    .alignByBaseline()
                                    .clickable(onClick = onQuickAction),
                                style = AppTypography.cardPreviewStyle().copy(fontWeight = FontWeight.SemiBold),
                                color = if (purchasedPurchase) cardSecondaryTextColor(rowTextColor, note.colorIndex == 0) else rowTextColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    val details = listOfNotNull(preview?.quantity, preview?.unitPrice).joinToString(" · ")
                    if (details.isNotBlank() || preview?.status != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = LocalUnifiedCardTypographySettings.current.secondaryTextTopSpacingDp.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (details.isNotBlank()) {
                                Text(
                                    details,
                                    modifier = Modifier.weight(1f),
                                    style = AppTypography.unifiedCardSecondaryStyle(),
                                    color = cardSecondaryTextColor(rowTextColor, note.colorIndex == 0),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            preview?.status?.let { status ->
                                Text(
                                    status,
                                    modifier = Modifier.clickable(onClick = onQuickAction)
                                        .padding(start = AppSpacing.sm),
                                    style = AppTypography.unifiedCardSecondaryStyle(),
                                    color = LocalAppColors.current.success,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                } else {
                    if (note.type == RecordType.NUTRITION) {
                        var nutritionExpanded by remember(note.id, note.created) {
                            mutableStateOf(nutritionExpansionStore.load(note.id) ?: false)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                nutritionDailyCardTitle(note.created),
                                modifier = Modifier.weight(1f).pointerInput(note.id, selected) {
                                    detectTapGestures(
                                        onTap = { onClick() },
                                        onLongPress = { onLongPress() }
                                    )
                                },
                                style = AppTypography.unifiedCardTitleStyle(),
                                color = rowTextColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            val expansionDescription = if (nutritionExpanded) "Свернуть рацион" else "Развернуть рацион"
                            CardIconSlot {
                                Icon(
                                    imageVector = if (nutritionExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = null,
                                    tint = LocalAppColors.current.secondaryText,
                                    modifier = Modifier.requiredSize(CardDimensions.handleDrawingSize)
                                )
                                Box(
                                    modifier = Modifier
                                        .requiredSize(40.dp)
                                        .clickable(
                                            onClick = {
                                                val expanded = !nutritionExpanded
                                                nutritionExpanded = expanded
                                                nutritionExpansionStore.save(note.id, expanded)
                                                onNutritionExpansionChanged()
                                            },
                                            role = androidx.compose.ui.semantics.Role.Button
                                        )
                                        .semantics {
                                            contentDescription = expansionDescription
                                        }
                                )
                            }
                        }
                        if (!nutritionExpanded && showSecondaryPreview) {
                            recordCardSecondaryText(note, enabledFields = previewFields)?.let { preview ->
                                Text(
                                    preview,
                                    style = AppTypography.unifiedCardSecondaryStyle(),
                                    color = cardSecondaryTextColor(rowTextColor, note.colorIndex == 0),
                                    modifier = Modifier.padding(top = LocalUnifiedCardTypographySettings.current.secondaryTextTopSpacingDp.dp)
                                )
                            }
                        }
                        if (nutritionExpanded) {
                            if (note.nutritionItems.isNotEmpty()) {
                                NutritionMealGroupsContent(
                                    note = note,
                                    textColor = rowTextColor,
                                    onClick = onClick,
                                    onLongPress = onLongPress
                                )
                            } else {
                                MainCardHeader(
                                    text = firstLine,
                                    textColor = rowTextColor,
                                    onClick = onClick,
                                    onLongPress = onLongPress
                                )
                            }
                            if (showSecondaryPreview) {
                                recordCardSecondaryText(note, enabledFields = previewFields)?.let { preview ->
                                    Text(
                                        preview,
                                        style = AppTypography.cardSecondaryStyle(),
                                        color = rowTextColor.copy(alpha = 0.76f),
                                        modifier = Modifier.padding(top = AppSpacing.lg)
                                    )
                                }
                            }
                        }
                    } else {
                        MainCardHeader(
                            text = firstLine,
                            textColor = rowTextColor,
                            unifiedCardTitle = true
                        )
                        if (showSecondaryPreview) {
                            recordCardSecondaryText(note, enabledFields = previewFields)?.let { preview ->
                                Text(
                                    preview,
                                    style = AppTypography.unifiedCardSecondaryStyle(),
                                    color = if (note.type == RecordType.TASK) {
                                        cardSecondaryTextColor(rowTextColor, note.colorIndex == 0)
                                    } else {
                                        rowTextColor.copy(alpha = 0.76f)
                                    },
                                    modifier = Modifier.padding(top = LocalUnifiedCardTypographySettings.current.secondaryTextTopSpacingDp.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (hasQuickAction) {
                RecordCardSideControls(
                    note = note,
                    showQuickAction = true,
                    textColor = rowTextColor,
                    minimumHeight = railMinimumHeight,
                    onQuickAction = onQuickAction
                )
            }
            RecordCardPinSlot(
                visible = pinned,
                textColor = rowTextColor
            )
            ReorderableCardHandleSlot(
                visible = showDragHandle,
                showHandle = showDragHandle,
                handleColor = LocalAppColors.current.secondaryText
            )
        }
        }
    }
}

@Composable
internal fun TimerRecordCardContent(
    note: Note,
    textColor: Color,
    pinned: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onQuickAction: () -> Unit,
    onResetAction: () -> Unit,
    onDeleteRequest: () -> Unit,
    showDragHandle: Boolean = true
) {
    var nowMillis by remember(note.id) { mutableLongStateOf(System.currentTimeMillis()) }
    var menuExpanded by remember(note.id) { mutableStateOf(false) }
    LaunchedEffect(note.id, note.timerEndsAtMillis) {
        if (note.timerEndsAtMillis != null) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }
    val remaining = RecordTimerOperations.remainingSeconds(note, nowMillis)
    val statusText = when {
        note.timerEndsAtMillis != null -> "Работает"
        note.status == RecordStatus.PAUSED -> "На паузе"
        note.status == RecordStatus.COMPLETED -> "Время вышло"
        else -> "Готов к запуску"
    }
    RecordCardLayout(
        minHeight = CardDimensions.contentHeight,
        trailingInset = CardDimensions.horizontalInset,
        intrinsicHeight = true
    ) {
        RecordCardContentSlot(
            startInset = CardDimensions.horizontalInset,
            endInset = 0.dp,
            topInset = CardDimensions.verticalInset,
            bottomInset = CardDimensions.verticalInset,
            fillMaxHeight = false
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
        Column(
            modifier = Modifier.weight(1f)
                .pointerInput(note.id) {
                    detectTapGestures(onTap = { onClick() }, onLongPress = { onLongPress() })
                },
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = recordCardPrimaryText(note),
                style = AppTypography.unifiedCardTitleStyle(),
                color = textColor,
                maxLines = 1,
                softWrap = false,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Text(
                text = statusText,
                style = AppTypography.unifiedCardSecondaryStyle(),
                color = if (note.status == RecordStatus.COMPLETED) LocalAppColors.current.error else textColor.copy(alpha = 0.72f),
                maxLines = 1,
                softWrap = false
            )
        }
        Text(
            text = TimerOperations.format(remaining),
            style = MaterialTheme.typography.titleMedium,
            color = if (note.status == RecordStatus.COMPLETED) LocalAppColors.current.error else textColor,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
        Box(
            modifier = Modifier.size(40.dp).clickable(onClick = onQuickAction),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (note.timerEndsAtMillis != null) Icons.Outlined.PauseCircleOutline else Icons.Outlined.PlayCircleOutline,
                contentDescription = if (note.timerEndsAtMillis != null) "Пауза таймера" else "Запустить таймер",
                tint = textColor
            )
        }
        Box(
            modifier = Modifier.size(40.dp).clickable(onClick = onResetAction),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.RestartAlt, contentDescription = "Сбросить таймер", tint = textColor)
        }
        Box {
            Box(
                modifier = Modifier.size(40.dp).clickable { menuExpanded = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.MoreVert, contentDescription = "Дополнительные действия", tint = textColor)
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Редактировать") },
                    onClick = { menuExpanded = false; onClick() }
                )
                DropdownMenuItem(
                    text = { Text("Удалить") },
                    onClick = { menuExpanded = false; onDeleteRequest() }
                )
            }
        }
        RecordCardPinSlot(
            visible = pinned,
            textColor = textColor
        )
        ReorderableCardHandleSlot(
            visible = showDragHandle,
            showHandle = showDragHandle,
            handleColor = LocalAppColors.current.secondaryText
        )
            }
        }
    }
}

internal enum class NoteIcon {
    Back, Add, AddBlock, Search, Close, More, Palette, Archive, Trash,
    Upload, Download, Pin, Folder, Undo, Redo, Share, Modules, Home
}

/**
 * Классические минималистичные контурные иконки Material.
 * Используется стандартная сетка Material 24×24.
 */
@Composable
internal fun AppIcon(
    icon: NoteIcon,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    iconSize: androidx.compose.ui.unit.Dp = 24.dp
) {
    if (icon == NoteIcon.Pin) {
        Canvas(
            modifier = modifier.size(iconSize)
                .semantics { this.contentDescription = contentDescription ?: "" }
        ) {
            val sx = size.width / 24f
            val sy = size.height / 24f
            val pinPath = Path().apply {
                // Narrow the horizontal path bounds to 10.5dp; the 1.5dp stroke
                // brings the painted width to 12dp while preserving the height.
                fun pinX(value: Float) = (12f + (value - 12f) * 0.95454544f) * sx
                moveTo(pinX(8.2f), 3.5f * sy)
                lineTo(pinX(15.8f), 3.5f * sy)
                lineTo(pinX(15.1f), 8.4f * sy)
                lineTo(pinX(17.5f), 10.8f * sy)
                lineTo(pinX(13.2f), 12.8f * sy)
                lineTo(pinX(12f), 20.5f * sy)
                lineTo(pinX(10.8f), 12.8f * sy)
                lineTo(pinX(6.5f), 10.8f * sy)
                lineTo(pinX(8.9f), 8.4f * sy)
                close()
            }
            drawPath(
                path = pinPath,
                color = tint,
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
        return
    }

    val imageVector = when (icon) {
        NoteIcon.Back -> Icons.AutoMirrored.Outlined.ArrowBack
        NoteIcon.Add -> Icons.Outlined.Add
        NoteIcon.AddBlock -> Icons.AutoMirrored.Outlined.PlaylistAdd
        NoteIcon.Search -> Icons.Outlined.Search
        NoteIcon.Close -> Icons.Outlined.Close
        NoteIcon.More -> Icons.Outlined.MoreVert
        NoteIcon.Palette -> Icons.Outlined.Palette
        NoteIcon.Archive -> Icons.Outlined.Archive
        NoteIcon.Trash -> Icons.Outlined.Delete
        NoteIcon.Upload -> Icons.Outlined.FileUpload
        NoteIcon.Download -> Icons.Outlined.FileDownload
        NoteIcon.Pin -> error("Pin is rendered above")
        NoteIcon.Folder -> Icons.Outlined.Folder
        NoteIcon.Undo -> Icons.AutoMirrored.Outlined.Undo
        NoteIcon.Redo -> Icons.AutoMirrored.Outlined.Redo
        NoteIcon.Share -> Icons.Outlined.Share
        NoteIcon.Modules -> Icons.Outlined.Apps
        NoteIcon.Home -> Icons.Outlined.Home
    }

    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        modifier = modifier.size(iconSize),
        tint = tint
    )
}
