package com.magnumold.notes

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag

private data class NutritionDraftLine(
    val id: String = java.util.UUID.randomUUID().toString(),
    val query: String = "",
    val grams: String = "",
    val selectedProductId: Long? = null
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NutritionRecordEditor(
    note: Note,
    products: List<NutritionProduct>,
    topBarColor: Color,
    addButtonColor: Color,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onChange: (Note) -> Unit,
    onProductsChange: (List<NutritionProduct>) -> Unit
) {
    val legacyRecord = note.nutritionItems.isEmpty() && (
        note.nutritionGrams > 0 || note.nutritionCalories > 0 ||
        note.nutritionProtein > 0 || note.nutritionFat > 0 || note.nutritionCarbs > 0
    )
    var catalogVisible by remember(note.id) { mutableStateOf(false) }
    var catalogSearch by remember(note.id) { mutableStateOf("") }
    var addingProducts by remember(note.id) { mutableStateOf(note.nutritionItems.isEmpty() && !legacyRecord) }
    var draftLines by remember(note.id) { mutableStateOf(listOf(NutritionDraftLine())) }
    var activeMealId by remember(note.id) { mutableStateOf(note.nutritionItems.firstOrNull()?.mealId ?: java.util.UUID.randomUUID().toString()) }
    var activeMealName by remember(note.id) { mutableStateOf(note.nutritionItems.firstOrNull()?.mealName ?: "Приём 1") }
    var focusDraftId by remember(note.id) { mutableStateOf(draftLines.firstOrNull()?.id) }
    var focusGramsDraftId by remember(note.id) { mutableStateOf<String?>(null) }
    val keyboardController = LocalSoftwareKeyboardController.current
    var editingProduct by remember(note.id) { mutableStateOf<NutritionProduct?>(null) }
    var productFormVisible by remember(note.id) { mutableStateOf(false) }
    var pendingDraftId by remember(note.id) { mutableStateOf<String?>(null) }
    var returnToCatalog by remember(note.id) { mutableStateOf(false) }
    var activeDragId by remember(note.id) { mutableStateOf<String?>(null) }
    var selectedNutritionItemIds by remember(note.id) { mutableStateOf<Set<String>>(emptySet()) }
    var showDeleteConfirmation by remember(note.id) { mutableStateOf(false) }
    var dragPointerY by remember(note.id) { mutableFloatStateOf(0f) }
    var dragGrabOffsetPx by remember(note.id) { mutableFloatStateOf(0f) }
    var dragReleaseRequested by remember(note.id) { mutableStateOf(false) }
    var reorderSession by remember(note.id) { mutableStateOf<ReorderSession?>(null) }
    var nutritionDragBaseRows by remember(note.id) {
        mutableStateOf<Map<String, GroupedDragRow<NutritionMealItem>>>(emptyMap())
    }
    val listState = remember(note.id) { LazyListState() }
    val density = LocalDensity.current
    val displayedNutritionRows = remember(note.nutritionItems, reorderSession?.keys, nutritionDragBaseRows) {
        reorderSession?.keys?.mapNotNull(nutritionDragBaseRows::get)
            ?: note.nutritionItems.map { item ->
                GroupedDragRow(item.id, listOf(item))
            }
    }
    val orderedItems = remember(displayedNutritionRows) {
        displayedNutritionRows.flatMap { it.items }
    }
    val mealGroups = remember(orderedItems) { orderedItems.groupBy { it.mealId } }
    fun finishDrag() {
        val session = reorderSession
        if (session != null) {
            val reordered = session.keys.flatMap { nutritionDragBaseRows[it]?.items.orEmpty() }
            if (reordered.size == note.nutritionItems.size &&
                reordered.map { it.id }.toSet() == note.nutritionItems.map { it.id }.toSet()
            ) {
                onChange(NutritionCatalogOperations.withMealItems(note, reordered))
            }
        }
        activeDragId = null
        reorderSession = null
        nutritionDragBaseRows = emptyMap()
        dragPointerY = 0f
        dragGrabOffsetPx = 0f
        dragReleaseRequested = false
    }
    AdjacentReorderEffect(
        isDragging = activeDragId != null,
        orderedKeys = displayedNutritionRows.map { it.key },
        reorderSession = reorderSession,
        pointerY = dragPointerY,
        grabOffsetPx = dragGrabOffsetPx,
        releaseRequested = dragReleaseRequested,
        listState = listState,
        density = density,
        canSwap = { movingKey, neighbourKey ->
            val movingMeal = nutritionDragBaseRows[movingKey]?.items?.firstOrNull()?.mealId
                ?: note.nutritionItems.firstOrNull { it.id == movingKey }?.mealId
            val neighbourMeal = nutritionDragBaseRows[neighbourKey]?.items?.firstOrNull()?.mealId
                ?: note.nutritionItems.firstOrNull { it.id == neighbourKey }?.mealId
            movingMeal != null && movingMeal == neighbourMeal
        },
        onSessionChange = { reorderSession = it },
        onFinishDrag = { finishDrag() }
    )
    // The product form is a platform dialog and handles its own Back event.
    // Otherwise dismiss the catalog first; on the record itself, leave the editor.
    AppBackHandler {
        when {
            selectedNutritionItemIds.isNotEmpty() -> { selectedNutritionItemIds = emptySet() }
            catalogVisible -> catalogVisible = false
            else -> onBack()
        }
    }

    AppPageScaffold(
        containerColor = LocalAppColors.current.background,
        topBar = {
            AppEditorTopBar(
                title = if (selectedNutritionItemIds.isNotEmpty()) {
                    "Выбрано: ${selectedNutritionItemIds.size}"
                } else when {
                    catalogVisible -> "База продуктов"
                    addingProducts -> "Добавить продукты"
                    else -> "Рацион"
                },
                backgroundColor = topBarColor
            ) {
                if (selectedNutritionItemIds.isNotEmpty()) {
                    IconButton(onClick = { selectedNutritionItemIds = emptySet() }) {
                        AppIcon(NoteIcon.Close, contentDescription = "Отменить выделение")
                    }
                    IconButton(onClick = { showDeleteConfirmation = true }) {
                        AppIcon(NoteIcon.Trash, contentDescription = "Удалить выбранные продукты")
                    }
                } else if (!catalogVisible) {
                    IconButton(
                        onClick = {
                            catalogSearch = ""
                            catalogVisible = true
                        }
                    ) {
                        Icon(
                            Icons.Outlined.Storage,
                            contentDescription = "Открыть базу продуктов",
                            tint = noteTextColor(topBarColor)
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if ((!legacyRecord || catalogVisible || addingProducts) && !legacyRecord && selectedNutritionItemIds.isEmpty()) {
                Box(
                    Modifier.offset(y = PrimaryAddButtonDimensions.verticalOffset)
                        .size(PrimaryAddButtonDimensions.diameter)
                        .shadow(6.dp, CircleShape).clip(CircleShape)
                        .background(addButtonColor)
                        .clickable {
                            if (catalogVisible) {
                                editingProduct = null
                                returnToCatalog = true
                                productFormVisible = true
                            } else if (addingProducts) {
                                val line = NutritionDraftLine()
                                draftLines = draftLines + line
                                focusDraftId = line.id
                            } else {
                                val lastMeal = note.nutritionItems.lastOrNull()
                                activeMealId = lastMeal?.mealId ?: java.util.UUID.randomUUID().toString()
                                activeMealName = lastMeal?.mealName ?: "Приём 1"
                                val line = NutritionDraftLine()
                                draftLines = listOf(line)
                                addingProducts = true
                                focusDraftId = line.id
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", fontSize = 34.sp, fontWeight = FontWeight.Light, color = noteTextColor(addButtonColor))
                }
            }
        }
    ) { padding ->
        when {
            catalogVisible -> {
                Column(Modifier.fillMaxSize().padding(padding)) {
                    OutlinedTextField(
                        value = catalogSearch,
                        onValueChange = { catalogSearch = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.sm),
                        singleLine = true,
                        label = { Text("Поиск продуктов") }
                    )
                    val filtered = products.filter { it.name.contains(catalogSearch.trim(), ignoreCase = true) }
                        .sortedBy { it.name.lowercase() }
                    if (filtered.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                if (products.isEmpty()) "База пока пуста. Нажми +, чтобы добавить продукт." else "Ничего не найдено",
                                style = AppTypography.helperStyle(),
                                color = LocalAppColors.current.secondaryText,
                                modifier = Modifier.padding(horizontal = AppSpacing.screenHorizontal)
                            )
                        }
                    } else {
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
                            itemsIndexed(filtered, key = { _, p -> p.id }) { _, product ->
                                RecordCardSurface(background = LocalAppColors.current.background) {
                                    RecordCardLayout(minHeight = CardDimensions.contentHeight) {
                                        RecordCardContentSlot(
                                            startInset = CardDimensions.horizontalInset,
                                            endInset = CardDimensions.horizontalInset,
                                            topInset = AppSpacing.sm,
                                            bottomInset = AppSpacing.sm,
                                            fillMaxHeight = false
                                        ) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AppSpacing.xxs)) {
                                            Text(product.name, style = AppTypography.emphasisBodyStyle())
                                            Text(
                                                NutritionOperations.formatCalories(product.caloriesPer100g) + " ккал / 100 г · Б " +
                                                    NutritionOperations.formatAmount(product.proteinPer100g) + " · Ж " +
                                                    NutritionOperations.formatAmount(product.fatPer100g) + " · У " +
                                                    NutritionOperations.formatAmount(product.carbsPer100g),
                                                style = AppTypography.helperStyle(),
                                                color = LocalAppColors.current.secondaryText
                                            )
                                        }
                                        IconButton(onClick = { editingProduct = product; returnToCatalog = true; productFormVisible = true }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Изменить продукт")
                                        }
                                        IconButton(onClick = { onProductsChange(products.filterNot { it.id == product.id }) }) {
                                            Icon(Icons.Outlined.Delete, contentDescription = "Удалить продукт")
                                        }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            addingProducts -> {
                Column(
                    Modifier.fillMaxSize().padding(padding)
                        .padding(vertical = AppSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                ) {
                    Text(
                        "Добавляй продукты в «$activeMealName». Для каждого укажи количество в граммах.",
                        style = AppTypography.helperStyle(),
                        color = LocalAppColors.current.secondaryText,
                        modifier = Modifier.padding(horizontal = AppSpacing.screenHorizontal)
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                        contentPadding = PaddingValues(bottom = AppSpacing.md)
                    ) {
                        itemsIndexed(draftLines, key = { _, line -> line.id }) { _, line ->
                            val focusRequester = remember(line.id) { FocusRequester() }
                            val gramsFocusRequester = remember(line.id) { FocusRequester() }
                            LaunchedEffect(focusDraftId) {
                                if (focusDraftId == line.id) {
                                    kotlinx.coroutines.delay(100)
                                    focusRequester.requestFocus()
                                    keyboardController?.show()
                                }
                            }
                            LaunchedEffect(focusGramsDraftId) {
                                if (focusGramsDraftId == line.id) {
                                    kotlinx.coroutines.delay(100)
                                    gramsFocusRequester.requestFocus()
                                    keyboardController?.show()
                                    focusGramsDraftId = null
                                }
                            }
                            val selected = products.firstOrNull { it.id == line.selectedProductId }
                            val matches = NutritionCatalogOperations.search(products, line.query)
                                .filter { line.selectedProductId == null || it.id != line.selectedProductId }
                                .take(6)
                            RecordCardSurface(background = LocalAppColors.current.background) {
                                RecordCardLayout(minHeight = 0.dp, intrinsicHeight = true) {
                                    RecordCardContentSlot(
                                        startInset = CardDimensions.horizontalInset,
                                        endInset = CardDimensions.horizontalInset,
                                        topInset = AppSpacing.xs,
                                        bottomInset = AppSpacing.xs,
                                        fillMaxHeight = false
                                    ) {
                                        Column(
                                            Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                                        ) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        NutritionInlineInput(
                                            value = line.query,
                                            onValueChange = { value ->
                                                draftLines = draftLines.map {
                                                    if (it.id == line.id) it.copy(query = value, selectedProductId = null) else it
                                                }
                                            },
                                            label = "Продукт",
                                            placeholder = "Название продукта",
                                            modifier = Modifier.weight(1f),
                                            focusRequester = focusRequester,
                                            semanticsTag = "nutrition-product-query"
                                        )
                                        NutritionInlineInput(
                                            value = line.grams,
                                            onValueChange = { value ->
                                                if (DecimalInputOperations.isValid(value, maxLength = 10)) {
                                                    draftLines = draftLines.map { if (it.id == line.id) it.copy(grams = value) else it }
                                                }
                                            },
                                            label = "Граммы",
                                            placeholder = "100",
                                            modifier = Modifier.width(46.dp),
                                            keyboardType = KeyboardType.Decimal,
                                            focusRequester = gramsFocusRequester,
                                            semanticsTag = "nutrition-product-grams"
                                        )
                                    }
                                    if (selected != null) {
                                        Text(
                                            "Выбрано: " + selected.name,
                                            style = AppTypography.helperStyle(),
                                            color = LocalAppColors.current.secondaryText
                                        )
                                    } else if (line.query.isNotBlank() && matches.isNotEmpty()) {
                                        matches.forEach { product ->
                                            TextButton(
                                                onClick = {
                                                    draftLines = draftLines.map {
                                                        if (it.id == line.id) it.copy(query = product.name, selectedProductId = product.id) else it
                                                    }
                                                    focusDraftId = null
                                                    focusGramsDraftId = line.id
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                contentPadding = PaddingValues(
                                                    horizontal = AppSpacing.sm,
                                                    vertical = AppSpacing.xs
                                                ),
                                                colors = ButtonDefaults.textButtonColors(
                                                    contentColor = LocalAppColors.current.primaryText
                                                )
                                            ) {
                                                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                                                    Text(product.name, style = AppTypography.compactTitleStyle())
                                                    Text(
                                                        NutritionOperations.formatCalories(product.caloriesPer100g) + " ккал / 100 г · Б " +
                                                            NutritionOperations.formatAmount(product.proteinPer100g) + " · Ж " +
                                                            NutritionOperations.formatAmount(product.fatPer100g) + " · У " +
                                                            NutritionOperations.formatAmount(product.carbsPer100g),
                                                        style = AppTypography.helperStyle(),
                                                        color = LocalAppColors.current.secondaryText
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (line.query.isNotBlank() && selected == null) {
                                        TextButton(onClick = {
                                            pendingDraftId = line.id
                                            editingProduct = null
                                            returnToCatalog = false
                                            productFormVisible = true
                                        },
                                            contentPadding = PaddingValues(
                                                horizontal = AppSpacing.sm,
                                                vertical = AppSpacing.xs
                                            ),
                                            colors = ButtonDefaults.textButtonColors(
                                                contentColor = LocalAppColors.current.primaryText
                                            )
                                        ) {
                                            Text("Добавить новый продукт в базу", style = AppTypography.compactBodyStyle())
                                        }
                                    }
                                    if (draftLines.size > 1) {
                                        TextButton(
                                            onClick = { draftLines = draftLines.filterNot { it.id == line.id } },
                                            modifier = Modifier.align(Alignment.End),
                                            contentPadding = PaddingValues(
                                                horizontal = AppSpacing.sm,
                                                vertical = AppSpacing.xs
                                            ),
                                            colors = ButtonDefaults.textButtonColors(
                                                contentColor = LocalAppColors.current.secondaryText
                                            )
                                        ) {
                                            Text("Убрать строку", style = AppTypography.smallBodyStyle())
                                        }
                                    }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Button(
                        onClick = {
                            val additions = draftLines.mapNotNull { line ->
                                val product = products.firstOrNull { it.id == line.selectedProductId } ?: return@mapNotNull null
                                val grams = DecimalInputOperations.parse(line.grams)
                                if (grams <= 0.0) return@mapNotNull null
                                NutritionCatalogOperations.createMealItem(
                                    product, grams, mealId = activeMealId, mealName = activeMealName
                                )
                            }
                            if (additions.isNotEmpty()) {
                                onChange(NutritionCatalogOperations.withMealItems(note, note.nutritionItems + additions))
                                addingProducts = false
                                draftLines = listOf(NutritionDraftLine())
                                focusDraftId = null
                                onSaved()
                            }
                        },
                        enabled = draftLines.any { line ->
                            line.selectedProductId != null && DecimalInputOperations.parse(line.grams) > 0.0
                        },
                        modifier = Modifier.padding(horizontal = AppSpacing.screenHorizontal).fillMaxWidth()
                    ) { Text("Добавить в запись") }
                }
            }
            legacyRecord -> LegacyNutritionRecordEditor(note, padding, onChange)
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().padding(padding).cardReorderGesture(
                        enabled = selectedNutritionItemIds.isNotEmpty(),
                        isDragging = activeDragId != null,
                        listState = listState,
                        onDragStart = { key, pointerY, grabOffset ->
                            val movingIds = if (key in selectedNutritionItemIds) selectedNutritionItemIds else setOf(key)
                            val movingMeals = note.nutritionItems.filter { it.id in movingIds }.map { it.mealId }.distinct()
                            val draggedMeal = note.nutritionItems.firstOrNull { it.id == key }?.mealId
                            if (movingMeals.size != 1 || draggedMeal == null || movingMeals.single() != draggedMeal) {
                                false
                            } else {
                                val rows = GroupedReorderModel.createRows(
                                    orderedItems = note.nutritionItems,
                                    movingKeys = movingIds,
                                    grabbedKey = key,
                                    keyOf = { it.id },
                                    rowKey = { "nutrition_${it.id}" },
                                    groupKey = { items, _ ->
                                        "nutrition_group_${items.joinToString("_") { it.id }}"
                                    }
                                )
                                val movingRow = rows?.firstOrNull { row -> row.items.any { it.id == key } }
                                if (rows == null || movingRow == null) {
                                    false
                                } else {
                                    nutritionDragBaseRows = rows.associateBy { it.key }
                                    activeDragId = key
                                    reorderSession = AdjacentReorderEngine.begin(rows.map { it.key }, movingRow.key)
                                    dragPointerY = pointerY
                                    dragGrabOffsetPx = grabOffset
                                    dragReleaseRequested = false
                                    true
                                }
                            }
                        },
                        onDragMove = { dragPointerY = it },
                        onDragRelease = { dragReleaseRequested = true },
                        onDragCancel = {
                            if (activeDragId != null) {
                                activeDragId = null
                                reorderSession = null
                                nutritionDragBaseRows = emptyMap()
                                dragPointerY = 0f
                                dragGrabOffsetPx = 0f
                                dragReleaseRequested = false
                            }
                        }
                    ),
                    contentPadding = PaddingValues(
                        top = AppSpacing.xs, bottom = 104.dp
                    )
                ) {
                    item(key = "meal_reorder_anchor") { Spacer(Modifier.height(1.dp)) }
                    if (orderedItems.isEmpty()) {
                        item(key = "meal_empty") {
                            Text("Нажми +, выбери продукт и укажи массу. Этой же кнопкой добавляй следующие продукты.",
                                style = AppTypography.helperStyle(),
                                color = LocalAppColors.current.secondaryText,
                                modifier = Modifier.padding(horizontal = AppSpacing.screenHorizontal).padding(bottom = AppSpacing.md))
                        }
                    }
                    mealGroups.entries.forEachIndexed { mealIndex, (mealId, mealItems) ->
                        item(key = "meal_header_$mealId") {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = AppSpacing.screenHorizontal)
                                    .padding(top = AppSpacing.xs, bottom = AppSpacing.xxs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Приём ${mealIndex + 1}",
                                    style = AppTypography.sectionHeadingStyle(),
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        activeMealId = mealId
                                        activeMealName = "Приём ${mealIndex + 1}"
                                        val line = NutritionDraftLine()
                                        draftLines = listOf(line)
                                        addingProducts = true
                                        focusDraftId = line.id
                                    },
                                    contentPadding = PaddingValues(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
                                    colors = ButtonDefaults.textButtonColors(contentColor = LocalAppColors.current.primaryText)
                                ) {
                                    Text("Добавить", style = AppTypography.compactBodyStyle())
                                }
                            }
                        }
                        val mealRows = displayedNutritionRows.filter { row ->
                            row.items.firstOrNull()?.mealId == mealId
                        }
                        itemsIndexed(mealRows, key = { _, row -> row.key }) { _, dragRow ->
                            if (dragRow.isGroup) {
                                RecordCardSurface(
                                    background = mainCardBackground(
                                        color = LocalAppColors.current.background,
                                        selected = true,
                                        isBaseColor = true,
                                        dark = LocalAppColors.current.background.luminance() < 0.5f,
                                        selectionColor = null
                                    ),
                                    modifier = Modifier.animateItemPlacement(tween(CARD_REORDER_ANIMATION_DURATION_MILLIS))
                                ) {
                                    RecordCardLayout(
                                        minHeight = CardDimensions.contentHeight,
                                        trailingInset = CardDimensions.horizontalInset
                                    ) {
                                        RecordCardContentSlot(
                                            startInset = CardDimensions.horizontalInset,
                                            endInset = 0.dp,
                                            topInset = CardDimensions.verticalInset,
                                            bottomInset = CardDimensions.verticalInset,
                                            fillMaxHeight = false
                                        ) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "Группа (${dragRow.items.size})",
                                                    modifier = Modifier.weight(1f),
                                                    color = LocalAppColors.current.primaryText,
                                                    style = AppTypography.cardPreviewStyle()
                                                )
                                                ReorderableCardHandleSlot(
                                                    visible = true,
                                                    showHandle = true,
                                                    handleColor = LocalAppColors.current.secondaryText
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                val item = dragRow.items.single()
                                val isSelected = item.id in selectedNutritionItemIds
                                RecordCardSurface(
                                    background = mainCardBackground(
                                        color = LocalAppColors.current.background,
                                        selected = isSelected,
                                        isBaseColor = true,
                                        dark = LocalAppColors.current.background.luminance() < 0.5f,
                                        selectionColor = null
                                    ),
                                    modifier = Modifier.animateItemPlacement(tween(CARD_REORDER_ANIMATION_DURATION_MILLIS))
                                ) {
                                    RecordCardLayout(
                                        minHeight = CardDimensions.contentHeight,
                                        trailingInset = if (selectedNutritionItemIds.isNotEmpty()) CardDimensions.horizontalInset else 0.dp
                                    ) {
                                        RecordCardContentSlot(
                                            startInset = CardDimensions.horizontalInset,
                                            endInset = if (selectedNutritionItemIds.isNotEmpty()) 0.dp else CardDimensions.horizontalInset,
                                            topInset = CardDimensions.verticalInset,
                                            bottomInset = CardDimensions.verticalInset,
                                            fillMaxHeight = false
                                        ) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                        var grams by remember(item.id, item.grams) {
                                            mutableStateOf(DecimalInputOperations.format(item.grams))
                                        }
                                        NutritionProductDetailsRow(
                                            modifier = Modifier.weight(1f),
                                            productName = item.productName,
                                            onClick = {
                                                if (selectedNutritionItemIds.isNotEmpty()) {
                                                    selectedNutritionItemIds = if (isSelected) selectedNutritionItemIds - item.id else selectedNutritionItemIds + item.id
                                                }
                                            },
                                            onLongPress = {
                                                selectedNutritionItemIds = selectedNutritionItemIds + item.id
                                            },
                                            nutritionSummary = NutritionOperations.formatCalories(item.calories) + " ккал · Б " +
                                                NutritionOperations.formatAmount(item.protein) + " г · Ж " +
                                                NutritionOperations.formatAmount(item.fat) + " г · У " +
                                                NutritionOperations.formatAmount(item.carbs) + " г",
                                            grams = grams,
                                            onGramsChange = { raw ->
                                                if (DecimalInputOperations.isValid(raw, maxLength = 10)) {
                                                    grams = raw
                                                    val amount = DecimalInputOperations.parse(raw).coerceAtLeast(0.0)
                                                    onChange(NutritionCatalogOperations.withMealItems(note, note.nutritionItems.map {
                                                        if (it.id == item.id) NutritionCatalogOperations.updateGrams(it, amount) else it
                                                    }))
                                                }
                                            }
                                        )
                                        ReorderableCardHandleSlot(
                                            visible = selectedNutritionItemIds.isNotEmpty(),
                                            showHandle = selectedNutritionItemIds.isNotEmpty(),
                                            handleColor = LocalAppColors.current.secondaryText
                                        )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item(key = "add_meal") {
                        TextButton(
                            onClick = {
                                activeMealId = java.util.UUID.randomUUID().toString()
                                activeMealName = "Приём ${mealGroups.size + 1}"
                                val line = NutritionDraftLine()
                                draftLines = listOf(line)
                                addingProducts = true
                                focusDraftId = line.id
                            },
                            modifier = Modifier.padding(horizontal = AppSpacing.screenHorizontal).fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
                            colors = ButtonDefaults.textButtonColors(contentColor = LocalAppColors.current.primaryText)
                        ) {
                            Text("+ Создать приём пищи", style = AppTypography.compactBodyStyle())
                        }
                    }
                    item(key = "meal_total") {
                        Column(Modifier.fillMaxWidth().padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.lg),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                            Text("Итого за день", style = AppTypography.sectionHeadingStyle())
                            Text(NutritionOperations.formatCalories(note.nutritionCalories) + " ккал",
                                style = AppTypography.editorTitleStyle())
                            Text("Б " + NutritionOperations.formatAmount(note.nutritionProtein) + " г · Ж " +
                                NutritionOperations.formatAmount(note.nutritionFat) + " г · У " +
                                NutritionOperations.formatAmount(note.nutritionCarbs) + " г",
                                style = AppTypography.helperStyle(), color = LocalAppColors.current.secondaryText)
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Удалить выбранное?") },
            text = { Text("Будет удалено продуктов: ${selectedNutritionItemIds.size}.") },
            confirmButton = {
                TextButton(onClick = {
                    onChange(
                        NutritionCatalogOperations.withMealItems(
                            note,
                            note.nutritionItems.filterNot { it.id in selectedNutritionItemIds }
                        )
                    )
                    selectedNutritionItemIds = emptySet()
                    showDeleteConfirmation = false
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) { Text("Отмена") }
            }
        )
    }

    if (productFormVisible) {
        NutritionProductFormDialog(
            product = editingProduct,
            onDismiss = {
                productFormVisible = false; editingProduct = null
                pendingDraftId = null
                if (returnToCatalog) catalogVisible = true
                returnToCatalog = false
            },
            onSave = { saved ->
                val updated = if (products.any { it.id == saved.id }) products.map { if (it.id == saved.id) saved else it }
                    else products + saved
                onProductsChange(updated.sortedBy { it.name.lowercase() })
                pendingDraftId?.let { draftId ->
                    draftLines = draftLines.map {
                        if (it.id == draftId) it.copy(query = saved.name, selectedProductId = saved.id) else it
                    }
                    focusDraftId = null
                    focusGramsDraftId = draftId
                }
                pendingDraftId = null; productFormVisible = false; editingProduct = null
                if (returnToCatalog) catalogVisible = true
                returnToCatalog = false
            }
        )
    }
}


/**
 * Shared product row content: product information defines the row height,
 * while the quantity field stretches to that height. This keeps its divider
 * aligned with the bottom of the complete two-line text block.
 */
@Composable
private fun NutritionProductDetailsRow(
    modifier: Modifier = Modifier,
    productName: String,
    nutritionSummary: String,
    grams: String,
    onGramsChange: (String) -> Unit,
    onClick: () -> Unit = {},
    onLongPress: () -> Unit = {}
) {
    Row(
        modifier = modifier.height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier.weight(1f).pointerInput(productName, onClick, onLongPress) {
                detectTapGestures(onTap = { onClick() }, onLongPress = { onLongPress() })
            },
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xxs)
        ) {
            Text(productName, style = AppTypography.emphasisBodyStyle())
            Text(
                nutritionSummary,
                style = AppTypography.helperStyle(),
                color = LocalAppColors.current.secondaryText
            )
        }
        NutritionQuantityInput(
            value = grams,
            onValueChange = onGramsChange,
            modifier = Modifier.width(40.dp)
        )
    }
}

/** Quantity input uses the same text role as the product title and shares its row's full height. */
@Composable
private fun NutritionQuantityInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.xxs)
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().height(28.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = AppTypography.emphasisBodyStyle().copy(
                color = LocalAppColors.current.primaryText,
                textAlign = androidx.compose.ui.text.style.TextAlign.Start
            ),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(LocalAppColors.current.primaryText),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.TopStart) {
                    if (value.isEmpty()) {
                        Text(
                            "0",
                            style = AppTypography.emphasisBodyStyle(),
                            color = LocalAppColors.current.mutedText
                        )
                    }
                    inner()
                }
            }
        )
        HorizontalDivider(
            color = LocalAppColors.current.divider,
            thickness = CardDimensions.dividerThickness
        )
    }
}


@Composable
private fun NutritionInlineInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    focusRequester: FocusRequester? = null,
    semanticsTag: String? = null
) {
    Column(
        modifier = modifier.heightIn(min = 54.dp),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.xxs)
    ) {
        if (label.isNotBlank()) {
            Text(
                label,
                style = AppTypography.smallLabelStyle(),
                color = LocalAppColors.current.secondaryText
            )
        }
        if (label.isBlank()) {
            Box(
                modifier = Modifier.height(54.dp).fillMaxWidth(),
                contentAlignment = Alignment.CenterStart
            ) {
                BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().padding(vertical = AppSpacing.xxs)
                    .then(focusRequester?.let { Modifier.focusRequester(it) } ?: Modifier)
                    .then(semanticsTag?.let { Modifier.testTag(it) } ?: Modifier),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = AppTypography.bodyStyle().copy(color = LocalAppColors.current.primaryText),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(LocalAppColors.current.primaryText),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                placeholder,
                                style = AppTypography.bodyStyle(),
                                color = LocalAppColors.current.mutedText
                            )
                        }
                        inner()
                    }
                }
            )
            }
        } else {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().padding(vertical = AppSpacing.xxs)
                    .then(focusRequester?.let { Modifier.focusRequester(it) } ?: Modifier)
                    .then(semanticsTag?.let { Modifier.testTag(it) } ?: Modifier),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = AppTypography.bodyStyle().copy(color = LocalAppColors.current.primaryText),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(LocalAppColors.current.primaryText),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                placeholder,
                                style = AppTypography.bodyStyle(),
                                color = LocalAppColors.current.mutedText
                            )
                        }
                        inner()
                    }
                }
            )
        }
        HorizontalDivider(
            color = LocalAppColors.current.divider,
            thickness = CardDimensions.dividerThickness
        )
    }
}

@Composable
private fun NutritionProductFormDialog(
    product: NutritionProduct?,
    onDismiss: () -> Unit,
    onSave: (NutritionProduct) -> Unit
) {
    BackHandler(onBack = onDismiss)

    var name by remember(product?.id) { mutableStateOf(product?.name.orEmpty()) }
    var kcal by remember(product?.id) { mutableStateOf(product?.caloriesPer100g?.let(DecimalInputOperations::format).orEmpty()) }
    var protein by remember(product?.id) { mutableStateOf(product?.proteinPer100g?.let(DecimalInputOperations::format).orEmpty()) }
    var fat by remember(product?.id) { mutableStateOf(product?.fatPer100g?.let(DecimalInputOperations::format).orEmpty()) }
    var carbs by remember(product?.id) { mutableStateOf(product?.carbsPer100g?.let(DecimalInputOperations::format).orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (product == null) "Новый продукт" else "Изменить продукт") },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
            ) {
                OutlinedTextField(name, { name = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Название") })
                OutlinedTextField(kcal, { if (DecimalInputOperations.isValid(it, maxLength = 12)) kcal = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Калории / 100 г") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(protein, { if (DecimalInputOperations.isValid(it, maxLength = 12)) protein = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Белки / 100 г") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(fat, { if (DecimalInputOperations.isValid(it, maxLength = 12)) fat = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Жиры / 100 г") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(carbs, { if (DecimalInputOperations.isValid(it, maxLength = 12)) carbs = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Углеводы / 100 г") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Text("Пищевая ценность указывается на 100 граммов.", style = AppTypography.helperStyle(),
                    color = LocalAppColors.current.secondaryText)
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && listOf(kcal, protein, fat, carbs).all { it.isNotBlank() },
                onClick = {
                    onSave(NutritionProduct(
                        product?.id ?: newRecordId(), name.trim(),
                        DecimalInputOperations.parse(kcal).coerceAtLeast(0.0),
                        DecimalInputOperations.parse(protein).coerceAtLeast(0.0),
                        DecimalInputOperations.parse(fat).coerceAtLeast(0.0),
                        DecimalInputOperations.parse(carbs).coerceAtLeast(0.0)
                    ))
                }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun LegacyNutritionRecordEditor(note: Note, padding: PaddingValues, onChange: (Note) -> Unit) {
    @Composable
    fun NumericField(label: String, value: Double, update: (Double) -> Unit) {
        var input by remember(note.id, label) { mutableStateOf(DecimalInputOperations.format(value)) }
        OutlinedTextField(
            input,
            { raw ->
                if (DecimalInputOperations.isValid(raw, maxLength = 10)) {
                    input = raw
                    update(NutritionOperations.normalizeAmount(DecimalInputOperations.parse(raw)))
                }
            },
            modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
    }
    Column(
        Modifier.fillMaxSize().padding(padding)
            .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.lg)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        Text("Старая запись питания. Её данные сохранены; новые приёмы пищи создаются через базу продуктов.",
            style = AppTypography.helperStyle(),
            color = LocalAppColors.current.secondaryText)
        OutlinedTextField(note.titleText, { onChange(note.copy(titleText = it)) },
            modifier = Modifier.fillMaxWidth(), label = { Text("Название") })
        NumericField("Масса, г", note.nutritionGrams) { onChange(note.copy(nutritionGrams = it)) }
        NumericField("Калории, ккал", note.nutritionCalories) { onChange(note.copy(nutritionCalories = it)) }
        NumericField("Белки, г", note.nutritionProtein) { onChange(note.copy(nutritionProtein = it)) }
        NumericField("Жиры, г", note.nutritionFat) { onChange(note.copy(nutritionFat = it)) }
        NumericField("Углеводы, г", note.nutritionCarbs) { onChange(note.copy(nutritionCarbs = it)) }
    }
}

