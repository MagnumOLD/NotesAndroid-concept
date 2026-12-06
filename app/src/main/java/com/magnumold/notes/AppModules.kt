package com.magnumold.notes

import android.content.SharedPreferences
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

internal enum class AppModule(
    val title: String,
    val subtitle: String,
    val recordType: RecordType?,
    val symbol: String
) {
    ALL("Главная", "Общая лента объектов", null, "⌂"),
    NOTES("Заметки", "Текст, списки и быстрые записи", RecordType.NOTE, "✎"),
    TASKS("Задачи", "Планы, сроки и выполнение", RecordType.TASK, "✓"),
    TIMERS("Таймеры", "Обратный отсчёт и интервалы", RecordType.TIMER, "◷"),
    NUTRITION("КБЖУ", "Учёт калорий и макронутриентов", RecordType.NUTRITION, "◉"),
    WORKOUTS("Тренировки", "Планы и история занятий", RecordType.WORKOUT, "⌁"),
    PURCHASES("Покупки", "Списки и приобретённые товары", RecordType.PURCHASE, "▤")
}

internal data class ModuleConfiguration(
    val enabled: Set<AppModule> = AppModule.entries.filter { it != AppModule.ALL }.toSet(),
    val order: List<AppModule> = AppModule.entries.filter { it != AppModule.ALL }
) {
    fun normalized(): ModuleConfiguration {
        val available = AppModule.entries.filter { it != AppModule.ALL }
        val safeOrder = (order.filter { it in available } + available.filterNot { it in order }).distinct()
        val safeEnabled = enabled.intersect(available.toSet())
        return copy(enabled = safeEnabled, order = safeOrder)
    }

    fun enabledInOrder(): List<AppModule> {
        val safe = normalized()
        return safe.order.filter { it in safe.enabled }
    }

    /** Reorders visible modules without changing the relative positions of disabled modules. */
    fun withEnabledOrder(enabledOrder: List<AppModule>): ModuleConfiguration {
        val current = normalized()
        val safeEnabledOrder = (
            enabledOrder.filter { it in current.enabled }.distinct() +
                current.enabled.filterNot { it in enabledOrder }
            )
        var enabledIndex = 0
        val mergedOrder = current.order.map { module ->
            if (module in current.enabled) {
                safeEnabledOrder.getOrNull(enabledIndex++) ?: module
            } else {
                module
            }
        }
        return current.copy(order = mergedOrder).normalized()
    }
}

internal typealias ModuleDragRow = GroupedDragRow<AppModule>

internal class ModuleSettingsStore(private val preferences: SharedPreferences) {
    fun load(): ModuleConfiguration {
        // A damaged preference must not accidentally disable every module.
        // An intentionally empty set remains valid and is preserved.
        val enabledNames = runCatching { preferences.getStringSet(KEY_ENABLED, null) }.getOrNull()
        val orderNames = runCatching { preferences.getString(KEY_ORDER, null) }.getOrNull()
        val parsedEnabled = enabledNames?.mapNotNull {
            runCatching { AppModule.valueOf(it) }.getOrNull()
        }?.toSet()
        val enabled = when {
            enabledNames == null -> ModuleConfiguration().enabled
            enabledNames.isNotEmpty() && parsedEnabled.isNullOrEmpty() -> ModuleConfiguration().enabled
            else -> parsedEnabled.orEmpty()
        }
        val order = orderNames?.split(",")?.mapNotNull {
            runCatching { AppModule.valueOf(it) }.getOrNull()
        } ?: ModuleConfiguration().order
        return ModuleConfiguration(enabled, order).normalized()
    }

    fun save(configuration: ModuleConfiguration) {
        val safe = configuration.normalized()
        preferences.edit()
            .putStringSet(KEY_ENABLED, safe.enabled.map { it.name }.toSet())
            .putString(KEY_ORDER, safe.order.joinToString(",") { it.name })
            .apply()
    }

    private companion object {
        const val KEY_ENABLED = "concept_modules_enabled"
        const val KEY_ORDER = "concept_modules_order"
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ModulesScreen(
    configuration: ModuleConfiguration,
    onConfigurationChange: (ModuleConfiguration) -> Unit,
    onOpenModule: (AppModule) -> Unit,
    onOpenManagement: () -> Unit,
    onBack: () -> Unit,
    themeColors: CustomThemeColors
) {
    val ordered = configuration.normalized().enabledInOrder()
    val listState = rememberLazyListState()
    val density = androidx.compose.ui.platform.LocalDensity.current

    var selectedModules by remember { mutableStateOf<Set<AppModule>>(emptySet()) }
    var draggingModules by remember { mutableStateOf<Set<AppModule>>(emptySet()) }
    var dragBaseRows by remember { mutableStateOf<Map<String, ModuleDragRow>>(emptyMap()) }
    var reorderSession by remember { mutableStateOf<ReorderSession?>(null) }
    var dragPointerY by remember { mutableFloatStateOf(0f) }
    var dragGrabOffsetPx by remember { mutableFloatStateOf(0f) }
    var dragReleaseRequested by remember { mutableStateOf(false) }

    val isDragging = draggingModules.isNotEmpty()
    val dragRows = reorderSession?.keys?.mapNotNull { dragBaseRows[it] }.orEmpty()
    val visibleDragRows = if (isDragging) dragRows else ordered.map { ModuleDragRow(it.name, listOf(it)) }

    fun finishDrag() {
        if (draggingModules.isNotEmpty()) {
            onConfigurationChange(configuration.withEnabledOrder(dragRows.flatMap { it.items }))
        }
        draggingModules = emptySet()
        reorderSession = null
        dragBaseRows = emptyMap()
        dragPointerY = 0f
        dragGrabOffsetPx = 0f
        dragReleaseRequested = false
    }

    fun startDrag(module: AppModule, pointerY: Float, grabOffset: Float): Boolean {
        val movingSelection = if (module in selectedModules && selectedModules.size > 1) selectedModules else setOf(module)
        val rows = GroupedReorderModel.createRows(
            orderedItems = ordered,
            movingKeys = movingSelection,
            grabbedKey = module,
            keyOf = { it },
            rowKey = { it.name },
            groupKey = { moving, _ -> "module-group-" + moving.joinToString("-") { it.name } }
        ) ?: return false
        val movingRowKey = rows.firstOrNull { module in it.items }?.key ?: return false
        dragBaseRows = rows.associateBy { it.key }
        reorderSession = AdjacentReorderEngine.begin(rows.map { it.key }, movingRowKey)
        draggingModules = movingSelection
        dragPointerY = pointerY
        dragGrabOffsetPx = grabOffset
        dragReleaseRequested = false
        return true
    }

    AdjacentReorderEffect(
        isDragging = isDragging,
        orderedKeys = dragRows.map { it.key },
        reorderSession = reorderSession,
        pointerY = dragPointerY,
        grabOffsetPx = dragGrabOffsetPx,
        releaseRequested = dragReleaseRequested,
        listState = listState,
        density = density,
        onSessionChange = { reorderSession = it },
        onFinishDrag = { finishDrag() }
    )

    AppPageScaffold(
        containerColor = LocalAppColors.current.background,
        topBar = {
            AppPageTopBar(
                backgroundColor = themeColors.topBar,
                title = {
                    Text(
                        if (selectedModules.isEmpty()) "Модули" else "${selectedModules.size} выбрано",
                        style = AppTypography.screenTitleStyle()
                    )
                },
                actions = {
                    if (selectedModules.isNotEmpty()) {
                        AppTopBarIconButton(onClick = { selectedModules = emptySet() }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Снять выделение")
                        }
                    } else {
                        AppTopBarIconButton(onClick = onOpenManagement) {
                            Icon(Icons.Outlined.Tune, contentDescription = "Управление модулями")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            Modifier.fillMaxSize()
                .padding(padding)
                .testTag("modules-reorder-viewport")
                .semantics { stateDescription = if (isDragging) "dragging" else "idle" }
                .cardReorderGesture(
                    enabled = selectedModules.isNotEmpty(),
                    isDragging = isDragging,
                    listState = listState,
                    onDragStart = { key, pointerY, grabOffset ->
                        val module = visibleDragRows.firstOrNull { it.key == key }?.items?.firstOrNull()
                        module != null && startDrag(module, pointerY, grabOffset)
                    },
                    onDragMove = { dragPointerY = it },
                    onDragRelease = { dragReleaseRequested = true },
                    onDragCancel = {
                        if (draggingModules.isNotEmpty()) {
                            draggingModules = emptySet()
                            reorderSession = null
                            dragBaseRows = emptyMap()
                            dragPointerY = 0f
                            dragGrabOffsetPx = 0f
                            dragReleaseRequested = false
                        }
                    },
                    handleTopOffset = CardDimensions.moduleHandleHitTargetTopOffset
                )
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = AppSpacing.md,
                    bottom = 28.dp
                )
            ) {
                item(key = "modules_reorder_viewport_anchor") {
                    Spacer(Modifier.height(1.dp))
                }
                item(key = "modules_description") {
                    Text(
                        "Меняйте порядок модулей перетаскиванием. Доступность настраивается отдельно.",
                        style = AppTypography.screenDescriptionStyle(),
                        color = LocalAppColors.current.secondaryText,
                        modifier = Modifier.padding(
                            start = AppSpacing.screenHorizontal,
                            end = AppSpacing.screenHorizontal,
                            bottom = AppSpacing.md
                        )
                    )
                }
                items(visibleDragRows, key = { it.key }) { row ->
                    val rowPlacementModifier = Modifier.animateItemPlacement(
                        animationSpec = tween(durationMillis = 220)
                    )
                    val module = row.items.first()
                    val enabled = module in configuration.enabled
                    val selected = row.isGroup || module in selectedModules
                    val baseBackground = LocalAppColors.current.background
                    val dark = baseBackground.luminance() < 0.5f
                    val cardBackground = mainCardBackground(
                        color = baseBackground,
                        selected = selected,
                        isBaseColor = true,
                        dark = dark,
                        selectionColor = themeColors.selection
                    )
                    val cardTextColor = mainCardTextColor(baseBackground, isBaseColor = true)

                    val showDragHandle = selectedModules.isNotEmpty() && !isDragging
                    Box(
                        Modifier.fillMaxWidth().then(rowPlacementModifier)
                    ) {
                    RecordCardSurface(
                        background = cardBackground,
                        modifier = Modifier.testTag("module-card-${row.key}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .heightIn(min = CardDimensions.contentHeight)
                                .height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).fillMaxHeight()
                                    .combinedClickable(
                                        enabled = !row.isGroup,
                                        onClick = {
                                            if (selectedModules.isNotEmpty()) {
                                                selectedModules = if (module in selectedModules) selectedModules - module else selectedModules + module
                                            } else if (enabled && !isDragging) {
                                                onOpenModule(module)
                                            }
                                        },
                                        onLongClick = {
                                            if (!isDragging) selectedModules = selectedModules + module
                                        }
                                    )
                                    .padding(
                                        start = AppSpacing.screenHorizontal,
                                        top = AppLayoutContract.mainCardVerticalInset,
                                        end = if (showDragHandle) 0.dp else AppSpacing.screenHorizontal,
                                        bottom = AppLayoutContract.mainCardVerticalInset
                                    )
                            ) {
                                MainCardHeader(
                                    text = if (row.isGroup) "Группа" else module.title,
                                    textColor = cardTextColor,
                                    showDragHandle = false
                                )
                                Text(
                                    if (row.isGroup) "${row.items.size} модулей" else module.subtitle,
                                    style = AppTypography.cardDescriptionStyle(),
                                    color = LocalAppColors.current.secondaryText,
                                    modifier = Modifier.padding(top = AppSpacing.xs)
                                )
                            }

                            if (showDragHandle) {
                                Column(
                                    modifier = Modifier.fillMaxHeight()
                                        .padding(
                                            top = CardDimensions.moduleSideRailTopInset,
                                            end = CardDimensions.sideRailEndInset
                                        ),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier.size(CardDimensions.sideRailControlSize)
                                            .testTag("module-drag-handle-${row.key}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        DragHandleIcon(color = cardTextColor)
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
}

