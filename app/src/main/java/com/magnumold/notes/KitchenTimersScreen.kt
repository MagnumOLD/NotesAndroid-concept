package com.magnumold.notes

import android.app.Activity
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

internal fun resolveInitialKitchenTimer(
    timers: List<KitchenTimer>,
    requestedId: Long?
): KitchenTimer? = requestedId?.let { id -> timers.firstOrNull { it.id == id } }

@Composable
internal fun KitchenTimersScreen(
    timers: List<KitchenTimer>,
    settings: KitchenTimerSettings,
    topBarColor: androidx.compose.ui.graphics.Color,
    addButtonColor: androidx.compose.ui.graphics.Color,
    noteColors: List<androidx.compose.ui.graphics.Color>,
    dark: Boolean,
    onTimersChange: (List<KitchenTimer>) -> Unit,
    onReorderTimers: (List<KitchenTimer>) -> Unit,
    onSettingsChange: (KitchenTimerSettings) -> Unit,
    onRefresh: () -> Unit,
    initialEditingTimerId: Long? = null,
    onEditorExit: () -> Unit = {},
    onOpenModules: () -> Unit = {}
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var editingTimer by remember(initialEditingTimerId) {
        mutableStateOf(resolveInitialKitchenTimer(timers, initialEditingTimerId))
    }
    var editingIsNew by remember { mutableStateOf(false) }
    var settingsVisible by remember { mutableStateOf(false) }
    var selectedTimerId by remember { mutableStateOf<Long?>(null) }
    var reorderSession by remember { mutableStateOf<ReorderSession?>(null) }
    var dragPointerY by remember { mutableFloatStateOf(0f) }
    var dragGrabOffsetPx by remember { mutableFloatStateOf(0f) }
    var dragReleaseRequested by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val latestTimers = rememberUpdatedState(timers)
    val orderedTimers = reorderSession?.keys?.mapNotNull { key ->
        latestTimers.value.firstOrNull { it.id.toString() == key }
    } ?: timers
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onRefresh()
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == KitchenTimerContract.ACTION_STATE_CHANGED) onRefresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        val filter = IntentFilter(KitchenTimerContract.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    LaunchedEffect(Unit) {
        onRefresh()
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    fun resetTimerDrag() {
        reorderSession = null
        dragPointerY = 0f
        dragGrabOffsetPx = 0f
        dragReleaseRequested = false
    }

    fun finishTimerDrag() {
        val session = reorderSession
        if (session != null) {
            val current = latestTimers.value
            val byKey = current.associateBy { it.id.toString() }
            val reordered = session.keys.mapNotNull(byKey::get)
            if (reordered.size == current.size &&
                reordered.map { it.id } != current.map { it.id }
            ) {
                onReorderTimers(reordered)
            }
        }
        resetTimerDrag()
    }

    AdjacentReorderEffect(
        isDragging = reorderSession != null,
        orderedKeys = orderedTimers.map { it.id.toString() },
        reorderSession = reorderSession,
        pointerY = dragPointerY,
        grabOffsetPx = dragGrabOffsetPx,
        releaseRequested = dragReleaseRequested,
        listState = listState,
        density = density,
        onSessionChange = { reorderSession = it },
        onFinishDrag = { finishTimerDrag() }
    )

    fun closeEditor() {
        editingTimer = null
        editingIsNew = false
        onEditorExit()
    }

    if (editingTimer != null) {
        KitchenTimerEditScreen(
            timer = editingTimer!!,
            defaultSoundUri = settings.defaultSoundUri,
            topBarColor = topBarColor,
            onBack = ::closeEditor,
            onSave = { updated ->
                val next = if (editingIsNew) timers + updated
                    else timers.map { if (it.id == updated.id) updated else it }
                onTimersChange(next)
                closeEditor()
            }
        )
        return
    }

    if (settingsVisible) {
        KitchenTimerSettingsScreen(
            settings = settings,
            topBarColor = topBarColor,
            onBack = { settingsVisible = false },
            onSave = {
                onSettingsChange(it)
                settingsVisible = false
            }
        )
        return
    }

    BackHandler(enabled = selectedTimerId != null) {
        selectedTimerId = null
    }

    Scaffold(
        containerColor = LocalAppColors.current.background,
        topBar = {
            AppPageTopBar(
                backgroundColor = topBarColor,
                title = {
                    Text(
                        if (selectedTimerId != null) "Выбрано: 1" else "Таймеры",
                        style = AppTypography.screenTitleStyle()
                    )
                },
                actions = {
                    if (selectedTimerId != null) {
                        IconButton(onClick = { selectedTimerId = null }) {
                            AppIcon(NoteIcon.Close, contentDescription = "Отменить выделение")
                        }
                    }
                    IconButton(onClick = { settingsVisible = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Настройки таймеров")
                    }
                }
            )
        },
        floatingActionButton = {
            AppFloatingActions(
                layout = HomeButtonLayout.VERTICAL_PANEL,
                actions = listOf(
                    AppFloatingActionItem(
                        containerColor = LocalAppColors.current.surfaceVariant,
                        panelContainerColor = LocalAppColors.current.surface,
                        contentDescription = "Модули",
                        onClick = onOpenModules
                    ) {
                        AppIcon(NoteIcon.Modules, contentDescription = "Модули")
                    },
                    AppFloatingActionItem(
                        containerColor = addButtonColor,
                        contentDescription = "Создать таймер",
                        onClick = {
                            selectedTimerId = null
                            val nextId = newRecordId()
                            val created = KitchenTimerOperations.create(nextId)
                            editingTimer = created
                            editingIsNew = true
                        }
                    ) {
                        Text("+", fontSize = 34.sp, fontWeight = FontWeight.Light, color = noteTextColor(addButtonColor))
                    }
                )
            )
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding).cardReorderGesture(
                enabled = selectedTimerId != null,
                isDragging = reorderSession != null,
                listState = listState,
                onDragStart = { key, pointerY, grabOffset ->
                    val timer = orderedTimers.firstOrNull { it.id.toString() == key }
                    if (timer == null || orderedTimers.size < 2) {
                        false
                    } else {
                        selectedTimerId = timer.id
                        reorderSession = AdjacentReorderEngine.begin(
                            orderedTimers.map { it.id.toString() },
                            key
                        )
                        dragPointerY = pointerY
                        dragGrabOffsetPx = grabOffset
                        dragReleaseRequested = false
                        true
                    }
                },
                onDragMove = { dragPointerY = it },
                onDragRelease = { dragReleaseRequested = true },
                onDragCancel = {
                    if (reorderSession != null) resetTimerDrag()
                }
            ),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                top = AppSpacing.md,
                bottom = 88.dp
            ),
        ) {
            item(key = "kitchen_timer_reorder_anchor") {
                Spacer(Modifier.height(1.dp))
            }
            items(orderedTimers, key = { it.id.toString() }) { timer ->
                KitchenTimerCard(
                    timer = timer,
                    noteColors = noteColors,
                    dark = dark,
                    selected = selectedTimerId == timer.id,
                    showDragHandle = selectedTimerId != null,
                    onClick = {
                        if (selectedTimerId != null) {
                            selectedTimerId = if (selectedTimerId == timer.id) null else timer.id
                        } else {
                            editingTimer = timer
                            editingIsNew = false
                        }
                    },
                    onLongPress = { selectedTimerId = timer.id },
                    onChangeColor = { colorIndex ->
                        onTimersChange(timers.map {
                            if (it.id == timer.id) it.copy(colorIndex = colorIndex) else it
                        })
                    },
                    onStart = {
                        onTimersChange(timers.map {
                            if (it.id == timer.id) KitchenTimerOperations.start(it, nowMillis) else it
                        })
                    },
                    onPause = {
                        onTimersChange(timers.map {
                            if (it.id == timer.id) KitchenTimerOperations.pause(it, nowMillis) else it
                        })
                    },
                    onReset = {
                        onTimersChange(timers.map {
                            if (it.id == timer.id) KitchenTimerOperations.reset(it) else it
                        })
                    },
                    onDelete = {
                        onTimersChange(timers.filterNot { it.id == timer.id })
                        if (selectedTimerId == timer.id) selectedTimerId = null
                    }
                )
            }

        }
    }

}

@Composable
private fun KitchenTimerCard(
    timer: KitchenTimer,
    noteColors: List<androidx.compose.ui.graphics.Color>,
    dark: Boolean,
    selected: Boolean,
    showDragHandle: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onChangeColor: (Int) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit
) {
    NoteRow(
        note = timer.toRecord(),
        dark = dark,
        noteColors = noteColors,
        pinned = timer.pinned,
        selected = selected,
        onClick = onClick,
        onLongPress = onLongPress,
        colorSwipeEnabled = !showDragHandle,
        onChangeColor = onChangeColor,
        interactiveCards = true,
        onQuickAction = if (timer.status == KitchenTimerStatus.RUNNING) onPause else onStart,
        onResetAction = onReset,
        onDeleteRequest = onDelete,
        showDragHandle = showDragHandle
    )
}

@Composable
private fun KitchenTimerEditScreen(
    timer: KitchenTimer,
    defaultSoundUri: String?,
    topBarColor: androidx.compose.ui.graphics.Color,
    onBack: () -> Unit,
    onSave: (KitchenTimer) -> Unit
) {
    var title by remember(timer.id) { mutableStateOf(timer.title) }
    var hours by remember(timer.id) { mutableStateOf((timer.durationSeconds / 3600L).toString().padStart(2, '0')) }
    var minutes by remember(timer.id) { mutableStateOf(((timer.durationSeconds % 3600L) / 60L).toString().padStart(2, '0')) }
    var seconds by remember(timer.id) { mutableStateOf((timer.durationSeconds % 60L).toString().padStart(2, '0')) }
    var soundUri by remember(timer.id) { mutableStateOf(timer.soundUri) }
    val context = LocalContext.current
    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            soundUri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)?.toString()
        }
    }
    val hoursValue = hours.toLongOrNull()
    val minutesValue = minutes.toLongOrNull()
    val secondsValue = seconds.toLongOrNull()
    val duration = (hoursValue ?: 0L) * 3600L +
        (minutesValue ?: 0L) * 60L + (secondsValue ?: 0L)
    val valid = hoursValue != null && hoursValue in 0L..24L &&
        minutesValue != null && minutesValue in 0L..59L &&
        secondsValue != null && secondsValue in 0L..59L &&
        duration in 1L..TimerOperations.MAX_DURATION_SECONDS

    BackHandler(onBack = onBack)
    Scaffold(
        containerColor = LocalAppColors.current.background,
        topBar = {
            AppPageTopBar(
                backgroundColor = topBarColor,
                title = {
                    Text("Настройка таймера", style = AppTypography.screenTitleStyle())
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.md)
            ) {
                Button(
                    onClick = {
                        val now = System.currentTimeMillis()
                        val durationChanged = duration != timer.durationSeconds
                        val changed = timer.copy(
                            title = title.trim(),
                            durationSeconds = duration,
                            remainingSeconds = if (timer.status == KitchenTimerStatus.PAUSED) {
                                if (durationChanged) duration else timer.remainingSeconds
                            } else null,
                            endsAtMillis = if (timer.status == KitchenTimerStatus.RUNNING) {
                                if (durationChanged) TimerOperations.startAt(now, duration) else timer.endsAtMillis
                            } else null,
                            status = if (timer.status == KitchenTimerStatus.FINISHED && durationChanged) {
                                KitchenTimerStatus.READY
                            } else timer.status,
                            soundUri = soundUri,
                            alertStartedAtMillis = if (timer.status == KitchenTimerStatus.FINISHED && durationChanged) {
                                null
                            } else timer.alertStartedAtMillis
                        )
                        onSave(changed.normalized())
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = valid
                ) { Text("Сохранить") }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize()
                .padding(padding)
                .appPageHorizontalInsets()
                .verticalScroll(rememberScrollState())
                .padding(vertical = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Название (необязательно)") }
            )
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                Text("Длительность", style = AppTypography.emphasisBodyStyle())
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    TimerTimeField(hours, { hours = it }, Modifier.weight(1f), "ч", 2)
                    TimerTimeField(minutes, { minutes = it }, Modifier.weight(1f), "м", 2)
                    TimerTimeField(seconds, { seconds = it }, Modifier.weight(1f), "с", 2)
                }
                if (!valid) {
                    Text(
                        "Укажите время от 1 секунды до 24 часов. Минуты и секунды — от 00 до 59.",
                        color = LocalAppColors.current.error,
                        style = AppTypography.helperStyle()
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text("Звук", style = AppTypography.emphasisBodyStyle())
                OutlinedButton(
                    onClick = {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Звук таймера")
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            soundUri?.let { putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it)) }
                        }
                        soundPicker.launch(intent)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.VolumeUp, contentDescription = null)
                    Spacer(Modifier.width(AppSpacing.sm))
                    Text(if (soundUri == null) "Выбрать звук" else "Изменить звук")
                }
                val previewUri = soundUri ?: defaultSoundUri
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.toString()
                if (previewUri != null) {
                    TextButton(onClick = {
                        runCatching {
                            RingtoneManager.getRingtone(context, Uri.parse(previewUri))?.play()
                        }
                    }) { Text("Прослушать звук") }
                }
                if (soundUri != null) {
                    TextButton(onClick = { soundUri = null }) { Text("Использовать общий звук") }
                }
            }
        }
    }
}

@Composable
private fun TimerTimeField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    unit: String,
    maxLength: Int
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        BasicTextField(
            value = value,
            onValueChange = { input ->
                if (input.length <= maxLength && input.all(Char::isDigit)) onValueChange(input)
            },
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineMedium.copy(
                textAlign = TextAlign.Center,
                color = LocalAppColors.current.primaryText,
                fontWeight = FontWeight.Medium
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Text(
            unit,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalAppColors.current.secondaryText
        )
    }
}

@Composable
private fun KitchenTimerSettingsScreen(
    settings: KitchenTimerSettings,
    topBarColor: androidx.compose.ui.graphics.Color,
    onBack: () -> Unit,
    onSave: (KitchenTimerSettings) -> Unit
) {
    var mode by remember { mutableStateOf(settings.alertDurationMode) }
    var customMinutes by remember { mutableStateOf((settings.customAlertDurationSeconds / 60).toString()) }
    var customSeconds by remember { mutableStateOf((settings.customAlertDurationSeconds % 60).toString()) }
    var defaultSoundUri by remember { mutableStateOf(settings.defaultSoundUri) }
    val context = LocalContext.current
    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            defaultSoundUri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)?.toString()
        }
    }
    val alarmManager = context.getSystemService(AlarmManager::class.java)
    val exactAlarmsAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
    val customDuration = (customMinutes.toIntOrNull() ?: 0) * 60 +
        (customSeconds.toIntOrNull() ?: 0)
    val validCustomDuration = customDuration in 1..3600

    BackHandler(onBack = onBack)
    Scaffold(
        containerColor = LocalAppColors.current.background,
        topBar = {
            AppPageTopBar(
                backgroundColor = topBarColor,
                title = {
                    Text("Настройки таймеров", style = AppTypography.screenTitleStyle())
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.md)
            ) {
                Button(
                    onClick = {
                        onSave(KitchenTimerSettings(mode, customDuration.coerceIn(1, 3600), defaultSoundUri))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = mode != TimerAlertDurationMode.CUSTOM || validCustomDuration
                ) { Text("Сохранить") }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize()
                .padding(padding)
                .appPageContentInsets()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.lg)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text("Длительность сигнала", style = AppTypography.emphasisBodyStyle())
                listOf(
                    TimerAlertDurationMode.TEN_SECONDS to "10 секунд",
                    TimerAlertDurationMode.THIRTY_SECONDS to "30 секунд",
                    TimerAlertDurationMode.ONE_MINUTE to "1 минута",
                    TimerAlertDurationMode.CUSTOM to "Вручную"
                ).forEach { (value, label) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = mode == value, onClick = { mode = value })
                        Text(label)
                    }
                }
                if (mode == TimerAlertDurationMode.CUSTOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        OutlinedTextField(
                            value = customMinutes,
                            onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) customMinutes = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("Минуты") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        OutlinedTextField(
                            value = customSeconds,
                            onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) customSeconds = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("Секунды") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                    if (!validCustomDuration) {
                        Text(
                            "Укажите длительность от 1 секунды до 60 минут.",
                            color = LocalAppColors.current.error,
                            style = AppTypography.helperStyle()
                        )
                    }
                }
            }

            HorizontalDivider(color = LocalAppColors.current.divider)

            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text("Общий звук", style = AppTypography.emphasisBodyStyle())
                OutlinedButton(
                    onClick = {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Общий звук таймера")
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            defaultSoundUri?.let { putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it)) }
                        }
                        soundPicker.launch(intent)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.VolumeUp, contentDescription = null)
                    Spacer(Modifier.width(AppSpacing.sm))
                    Text(if (defaultSoundUri == null) "Выбрать звук" else "Изменить звук")
                }
                val previewUri = defaultSoundUri
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.toString()
                if (previewUri != null) {
                    TextButton(onClick = {
                        runCatching {
                            RingtoneManager.getRingtone(context, Uri.parse(previewUri))?.play()
                        }
                    }) { Text("Прослушать звук") }
                }
                if (defaultSoundUri != null) {
                    TextButton(onClick = { defaultSoundUri = null }) {
                        Text("Системный звук по умолчанию")
                    }
                }
            }

            HorizontalDivider(color = LocalAppColors.current.divider)

            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text("Точность срабатывания", style = AppTypography.emphasisBodyStyle())
                if (exactAlarmsAllowed) {
                    Text(
                        "Разрешение на точные сигналы включено.",
                        color = LocalAppColors.current.secondaryText,
                        style = AppTypography.helperStyle()
                    )
                } else {
                    Text(
                        "Для более точного срабатывания разрешите приложению точные будильники.",
                        color = LocalAppColors.current.secondaryText,
                        style = AppTypography.helperStyle()
                    )
                    OutlinedButton(
                        onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                    .setData(Uri.parse("package:" + context.packageName))
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Разрешить точные сигналы") }
                }
            }
            Spacer(Modifier.height(AppSpacing.md))
        }
    }
}
