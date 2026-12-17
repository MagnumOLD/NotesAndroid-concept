package com.magnumold.notes

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun NotesApp(
    activity: MainActivity,
    recordsViewModel: NotesViewModel,
    timeTrackingRepository: TimeTrackingRepository,
    recoveryDataRepository: RecoveryDataRepository,
    savedThemeMode: String,
    initialThemeColorSets: ThemeColorSets
) {
            val snapshot by recordsViewModel.snapshot.collectAsStateWithLifecycle()
            val moduleSettingsStore = remember(activity) {
                ModuleSettingsStore(activity.getSharedPreferences("notes_modules", Context.MODE_PRIVATE))
            }
            val cardInteractionStore = remember(activity) {
                CardInteractionSettingsStore(activity.getSharedPreferences("notes_card_behavior", Context.MODE_PRIVATE))
            }
            val cardPreviewStore = remember(activity) {
                CardPreviewSettingsStore(activity.getSharedPreferences("notes_card_previews", Context.MODE_PRIVATE))
            }
            var cardPreviewFields by remember(cardPreviewStore) { androidx.compose.runtime.mutableStateOf(cardPreviewStore.load()) }
            val collectionVisibilityStore = remember(activity) {
                CollectionVisibilitySettingsStore(activity.getSharedPreferences("notes_collection_visibility", Context.MODE_PRIVATE))
            }
            val homeButtonLayoutStore = remember(activity) {
                HomeButtonLayoutStore(activity.getSharedPreferences("notes_home_buttons", Context.MODE_PRIVATE))
            }
            var homeButtonLayout by remember(homeButtonLayoutStore) {
                androidx.compose.runtime.mutableStateOf(homeButtonLayoutStore.load())
            }
            val homeAddRecordTypeStore = remember(activity) {
                HomeAddRecordTypeStore(activity.getSharedPreferences("notes_home_add", Context.MODE_PRIVATE))
            }
            var homeAddRecordType by remember(homeAddRecordTypeStore) {
                androidx.compose.runtime.mutableStateOf(homeAddRecordTypeStore.load())
            }
            var homeCollectionVisible by remember(collectionVisibilityStore) {
                androidx.compose.runtime.mutableStateOf(collectionVisibilityStore.loadHomeVisible())
            }
            var interactiveCardsEnabled by remember(cardInteractionStore) {
                androidx.compose.runtime.mutableStateOf(cardInteractionStore.load())
            }
            val trashRetentionStore = remember(activity) {
                TrashRetentionStore(activity.getSharedPreferences("notes_storage", Context.MODE_PRIVATE))
            }
            var trashRetentionDays by remember(trashRetentionStore) {
                androidx.compose.runtime.mutableIntStateOf(trashRetentionStore.loadDays())
            }
            var moduleConfiguration by remember(moduleSettingsStore) {
                androidx.compose.runtime.mutableStateOf(moduleSettingsStore.load())
            }
            val moduleTextSizes = remember { ModuleTextSizeConfiguration() }
            val moduleTextBases = remember { ModuleTextBaseConfiguration() }
            val developerSettingsStore = remember(activity) {
                DeveloperSettingsStore(activity.getSharedPreferences("notes_developer_settings", Context.MODE_PRIVATE))
            }
            var developerModeEnabled by remember(developerSettingsStore) { androidx.compose.runtime.mutableStateOf(developerSettingsStore.loadEnabled()) }
            var chromeSettings by remember(developerSettingsStore) { androidx.compose.runtime.mutableStateOf(developerSettingsStore.loadChromeSettings()) }
            var topBarIconSettings by remember(developerSettingsStore) { androidx.compose.runtime.mutableStateOf(developerSettingsStore.loadTopBarIconSettings()) }
            var cardTypographySettings by remember(developerSettingsStore) {
                androidx.compose.runtime.mutableStateOf(developerSettingsStore.loadCardTypographySettings())
            }
            val themeSettings = remember(activity) {
                ThemeSettingsStore(activity.getSharedPreferences("notes_settings", Context.MODE_PRIVATE))
            }
            val homeTimelineDisplayStore = remember(activity) {
                HomeTimelineDisplayStore(activity.getSharedPreferences("notes_home_timeline", Context.MODE_PRIVATE))
            }
            var showTimelineDateHeaders by remember(homeTimelineDisplayStore) {
                androidx.compose.runtime.mutableStateOf(homeTimelineDisplayStore.loadShowDateHeaders())
            }
            var dateHeaderTextSize by remember(homeTimelineDisplayStore) {
                androidx.compose.runtime.mutableIntStateOf(homeTimelineDisplayStore.loadDateHeaderTextSize())
            }
            var manualHomeOrderIds by remember(homeTimelineDisplayStore) {
                androidx.compose.runtime.mutableStateOf(homeTimelineDisplayStore.loadManualOrder())
            }
            val noteAttachmentStore = remember(activity) { NoteAttachmentStore(activity) }
            val backupFileStore = remember(activity, timeTrackingRepository, recoveryDataRepository, noteAttachmentStore) {
                BackupFileStore(
                    contentResolver = activity.contentResolver,
                    attachmentStore = noteAttachmentStore,
                    timeTrackingStateProvider = { timeTrackingRepository.load() },
                    recoveryDataProvider = { recoveryDataRepository.exportEntries() },
                    moduleConfigurationProvider = { moduleSettingsStore.load() },
                )
            }
            val timeTrackingState by timeTrackingRepository.state.collectAsStateWithLifecycle()
            val protectionTimerScheduler = remember(activity) { ProtectionTimerScheduler(activity) }
            val recordTimerScheduler = remember(activity) { RecordTimerScheduler(activity) }
            val kitchenTimerSettings = snapshot.timerSettings
            val kitchenTimers = remember(snapshot.notes, snapshot.collections) {
                HomeTimelineOperations.records(snapshot)
                    .filter { it.type == RecordType.TIMER }
                    .sortedByDescending { it.homeOrder }
                    .map { it.toKitchenTimer() }
            }
            var pendingKitchenTimerEditId by remember { androidx.compose.runtime.mutableStateOf<Long?>(null) }
            fun updateKitchenTimers(updated: List<KitchenTimer>) {
                val currentRecords = HomeTimelineOperations.records(recordsViewModel.snapshot.value)
                    .filter { it.type == RecordType.TIMER }
                val updatedById = updated.associateBy { it.id }
                currentRecords.filterNot { it.id in updatedById }.forEach { removed ->
                    recordTimerScheduler.cancel(removed.id)
                    recordsViewModel.removeHomeRecord(removed.id)
                }
                updated.forEach { timer ->
                    val existing = currentRecords.firstOrNull { it.id == timer.id }
                    val record = timer.toRecord(existing)
                    if (existing?.timerAlertStartedAtMillis != null && timer.alertStartedAtMillis == null) {
                        recordTimerScheduler.cancel(timer.id)
                    }
                    if (existing == null) recordsViewModel.createActiveRecord(null, record)
                    else recordsViewModel.updateHomeRecord(record)
                    recordTimerScheduler.sync(record)
                }
            }

            fun reorderKitchenTimers(updated: List<KitchenTimer>) {
                val currentRecords = HomeTimelineOperations.records(recordsViewModel.snapshot.value)
                    .filter { it.type == RecordType.TIMER }
                    .sortedByDescending { it.homeOrder }
                if (updated.size != currentRecords.size ||
                    updated.map { it.id }.toSet() != currentRecords.map { it.id }.toSet()
                ) return

                // Keep the timers' existing positions in the unified home order;
                // only exchange which timer occupies each of those positions.
                val orderSlots = currentRecords.map { it.homeOrder }
                updated.forEachIndexed { index, timer ->
                    val existing = currentRecords.firstOrNull { it.id == timer.id } ?: return@forEachIndexed
                    val reordered = timer.toRecord(existing).copy(homeOrder = orderSlots[index])
                    recordsViewModel.updateHomeRecord(reordered)
                }
            }
            DisposableEffect(activity) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        if (intent?.action == KitchenTimerContract.ACTION_STATE_CHANGED) {
                            recordsViewModel.refreshTimerStatesFromRepository()
                        }
                    }
                }
                val filter = IntentFilter(KitchenTimerContract.ACTION_STATE_CHANGED)
                if (android.os.Build.VERSION.SDK_INT >= 33) {
                    activity.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("DEPRECATION")
                    activity.registerReceiver(receiver, filter)
                }
                onDispose { runCatching { activity.unregisterReceiver(receiver) } }
            }
            val activeTimerRecords = remember(snapshot.notes, snapshot.collections) {
                HomeTimelineOperations.records(snapshot).filter {
                    it.type == RecordType.TIMER &&
                        (it.timerEndsAtMillis != null || it.timerAlertStartedAtMillis != null)
                }
            }
            LaunchedEffect(activeTimerRecords.map { it.id to (it.timerEndsAtMillis to it.timerAlertStartedAtMillis) }) {
                activeTimerRecords.forEach(recordTimerScheduler::sync)
            }
            LaunchedEffect(timeTrackingState.protectionTimer) {
                val timer = timeTrackingState.protectionTimer
                if (timer == null) protectionTimerScheduler.cancel()
                else protectionTimerScheduler.schedule(timer)
            }
            fun closeActiveSessionsForRemoved(records: List<Note>) {
                if (records.isEmpty()) return
                timeTrackingRepository.update { current ->
                    syncWorkSessionsForTaskChanges(
                        oldRoots = records,
                        newRoots = emptyList(),
                        currentState = current,
                        nowMillis = System.currentTimeMillis()
                    )
                }
            }
            val systemDark = isSystemInDarkTheme()
            val themeState = remember(themeSettings, savedThemeMode, initialThemeColorSets) {
                AppThemeState(
                    initialMode = savedThemeMode,
                    initialColorSets = initialThemeColorSets,
                    initialNoteColors = themeSettings.loadNoteColors(),
                    initialNoteColorOpacities = themeSettings.loadNoteColorOpacities(),
                    initialTimelineDateColorSets = themeSettings.loadTimelineDateColorSets()
                )
            }
            val themeMode = themeState.mode
            val themeColorSets = themeState.colorSets
            val activeThemeColors = themeState.activeColors(systemDark)
            val dark = themeState.isDark(systemDark)
            val noteColors = themeState.noteColors
            val activeNoteColorOpacity = themeState.activeNoteColorOpacity(systemDark)
            val activeTimelineDateColors = themeState.activeTimelineDateColors(systemDark)
            val displayedNoteColors = remember(noteColors, activeNoteColorOpacity) {
                noteColors.map { it.copy(alpha = activeNoteColorOpacity) }
            }
            val notes = snapshot.notes
            val collections = snapshot.collections
            val navigation = remember { AppNavigationState() }
            val activeCollectionId = navigation.activeCollectionId
            val moduleCollections = if (navigation.activeModule == AppModule.ALL) {
                collections
            } else {
                collections.filter { it.isVisibleIn(navigation.activeModule) }
            }
            val screenStateHolder = rememberSaveableStateHolder()
            val notesListStateKey = when {
                activeCollectionId != null ->
                    "notes_list:${navigation.activeModule.name}:collection:$activeCollectionId"
                navigation.activeModule == AppModule.ALL -> "notes_list:home"
                else -> "notes_list:module:${navigation.activeModule.name}"
            }
            val selectedId = navigation.selectedId
            val homeTimelineMode = navigation.activeModule == AppModule.ALL && activeCollectionId == null
            val sourceNotes = when {
                activeCollectionId != null -> collections.firstOrNull { it.id == activeCollectionId }?.notes.orEmpty()
                navigation.activeModule == AppModule.PURCHASES ->
                    PurchaseOperations.recordsForList(snapshot, null)
                homeTimelineMode -> HomeTimelineOperations.records(snapshot)
                else -> notes.toList()
            }
            val activeNotes = ModuleVisibilityOperations.displayedRecords(
                records = sourceNotes,
                enabledModules = moduleConfiguration.enabled,
                activeModule = navigation.activeModule,
                collectionSelected = activeCollectionId != null
            )
            val homeDisplayNotes = activeNotes
            val allHomeRecords = remember(snapshot.notes, snapshot.collections) {
                HomeTimelineOperations.records(snapshot)
            }
            val allHomeDisplayRecords = allHomeRecords
            LaunchedEffect(showTimelineDateHeaders) {
                homeTimelineDisplayStore.saveShowDateHeaders(showTimelineDateHeaders)
            }
            LaunchedEffect(manualHomeOrderIds) {
                manualHomeOrderIds?.let(homeTimelineDisplayStore::saveManualOrder)
            }
            LaunchedEffect(showTimelineDateHeaders, allHomeDisplayRecords.map { it.id }, manualHomeOrderIds) {
                val currentOrder = manualHomeOrderIds
                if (!showTimelineDateHeaders && currentOrder != null) {
                    val validIds = allHomeDisplayRecords.map { it.id }.toSet()
                    val retained = currentOrder.filter { it in validIds }.distinct()
                    val retainedSet = retained.toSet()
                    val newIds = HomeTimelineOperations.orderedRecordsByDate(allHomeDisplayRecords)
                        .map { it.id }.filterNot { it in retainedSet }
                    val reconciled = newIds + retained
                    if (reconciled != currentOrder) manualHomeOrderIds = reconciled
                }
            }
            val autoFocusNewNote = navigation.autoFocusNewNote
            val search = navigation.search
            val searchVisible = navigation.searchVisible
            val settingsVisible = navigation.settingsVisible
            val vaultScreen = navigation.vaultScreen
            val archived = snapshot.archived
            val trash = snapshot.trash
            LaunchedEffect(trash, trashRetentionDays) {
                recordsViewModel.purgeExpiredTrash(trashRetentionDays)
            }

            val backupActions = rememberBackupActions(
                activity = activity,
                snapshot = snapshot,
                recordsViewModel = recordsViewModel,
                backupFileStore = backupFileStore,
                onModuleConfigurationImported = { importedConfiguration ->
                    if (importedConfiguration != null) {
                        moduleConfiguration = importedConfiguration.normalized()
                        if (navigation.activeModule != AppModule.ALL &&
                            navigation.activeModule !in moduleConfiguration.enabled
                        ) {
                            navigation.selectModule(AppModule.ALL)
                        }
                    }
                },
            )

            AppBackHandler(enabled = navigation.hasTopLevelBackAction) {
                navigation.handleTopLevelBack()
            }

            AppThemeEffects(
                activity = activity,
                themeMode = themeMode,
                dark = dark,
                themeColors = activeThemeColors,
                themeColorSets = themeColorSets,
                noteColors = noteColors,
                noteColorOpacities = themeState.noteColorOpacities,
                timelineDateColorSets = themeState.timelineDateColorSets,
                themeSettings = themeSettings
            )

            androidx.compose.runtime.CompositionLocalProvider(
                LocalAppChromeSettings provides chromeSettings,
                LocalTopBarIconSettings provides topBarIconSettings,
                LocalUnifiedCardTypographySettings provides cardTypographySettings
            ) {
            NotesTheme(dark, activeThemeColors) {
                val selected = activeNotes.firstOrNull { it.id == selectedId }
                if (navigation.modulesVisible && navigation.moduleManagementVisible && selected == null) {
                    ModuleManagementScreen(
                        configuration = moduleConfiguration,
                        onConfigurationChange = { updated ->
                            moduleConfiguration = updated.normalized()
                            moduleSettingsStore.save(moduleConfiguration)
                            if (navigation.activeModule != AppModule.ALL && navigation.activeModule !in moduleConfiguration.enabled) {
                                navigation.returnToHomeKeepingModuleScreens()
                            }
                        },
                        themeColors = activeThemeColors
                    )
                } else if (navigation.modulesVisible && selected == null) {
                    ModulesScreen(
                        configuration = moduleConfiguration,
                        onConfigurationChange = { updated ->
                            moduleConfiguration = updated.normalized()
                            moduleSettingsStore.save(moduleConfiguration)
                            if (navigation.activeModule != AppModule.ALL && navigation.activeModule !in moduleConfiguration.enabled) {
                                navigation.selectModule(AppModule.ALL)
                            }
                        },
                        onOpenModule = { module -> navigation.selectModule(module) },
                        onOpenManagement = { navigation.openModuleManagement() },
                        onBack = { navigation.closeModules() },
                        themeColors = activeThemeColors
                    )
                } else if (settingsVisible && selected == null && vaultScreen != null) {
                    VaultScreen(
                        title = if (navigation.vaultScreen == "archive") "Архив" else "Корзина",
                        entries = if (navigation.vaultScreen == "archive") archived else trash,
                        isTrash = navigation.vaultScreen == "trash",
                        onBack = { navigation.closeVault() },
                        onRestore = { entry ->
                            recordsViewModel.restoreVaultEntry(entry, fromArchive = navigation.vaultScreen == "archive")
                            recordsViewModel.flush()
                            val restored = HomeTimelineOperations.records(recordsViewModel.snapshot.value)
                                .firstOrNull { it.id == entry.note.id }
                            if (restored != null) recordTimerScheduler.sync(restored)
                            else recordTimerScheduler.cancel(entry.note.id)
                        },
                        onMoveToTrash = { entry ->
                            recordTimerScheduler.cancel(entry.note.id)
                            recordsViewModel.moveArchivedToTrash(entry)
                        },
                        onDeleteForever = { entry ->
                            recordTimerScheduler.cancel(entry.note.id)
                            recordsViewModel.deleteFromTrash(entry)
                        },
                        onEmptyTrash = {
                            snapshot.trash.forEach { recordTimerScheduler.cancel(it.note.id) }
                            recordsViewModel.emptyTrash()
                        },
                        themeColors = activeThemeColors
                    )
                } else if (settingsVisible && selected == null) {
                    SettingsScreen(
                        themeMode = themeMode,
                        activeColorMode = if (themeMode == "system") if (dark) "dark" else "light" else themeMode,
                        onThemeModeChange = { themeState.changeMode(it) },
                        themeColors = activeThemeColors,
                        onThemeColorChange = { key, color -> themeState.updateThemeColor(key, color, systemDark) },
                        onResetThemeColors = { themeState.resetThemeColors(systemDark) },
                        noteColors = noteColors,
                        noteColorOpacity = activeNoteColorOpacity,
                        timelineDateColors = activeTimelineDateColors,
                        onTimelineDateColorChange = { key, color -> themeState.updateTimelineDateColor(key, color, systemDark) },
                        onResetTimelineDateColors = { themeState.resetTimelineDateColors(systemDark) },
                        showTimelineDateHeaders = showTimelineDateHeaders,
                        onShowTimelineDateHeadersChange = { enabled ->
                            if (!enabled && manualHomeOrderIds == null) {
                                manualHomeOrderIds = HomeTimelineOperations.orderedRecordsByDate(allHomeRecords).map { it.id }
                            }
                            showTimelineDateHeaders = enabled
                        },
                        dateHeaderTextSize = dateHeaderTextSize,
                        onDateHeaderTextSizeChange = {
                            dateHeaderTextSize = it
                            homeTimelineDisplayStore.saveDateHeaderTextSize(it)
                        },
                        onNoteColorsChange = { themeState.replaceNoteColors(it) },
                        onNoteColorOpacityChange = { opacity -> themeState.setNoteColorOpacity(opacity, systemDark) },
                        onExport = backupActions.exportBackup,
                        onImport = backupActions.importBackup,
                        onOpenArchive = { navigation.openVault("archive") },
                        onOpenTrash = { navigation.openVault("trash") },
                        trashRetentionDays = trashRetentionDays,
                        interactiveCardsEnabled = interactiveCardsEnabled,
                        cardPreviewFields = cardPreviewFields,
                        onCardPreviewFieldsChange = { fields -> cardPreviewFields = fields; cardPreviewStore.save(fields) },
                        homeCollectionVisible = homeCollectionVisible,
                        onHomeCollectionVisibilityChange = { visible ->
                            homeCollectionVisible = visible
                            collectionVisibilityStore.saveHomeVisible(visible)
                        },
                        homeButtonLayout = homeButtonLayout,
                        onHomeButtonLayoutChange = { layout ->
                            homeButtonLayout = layout
                            homeButtonLayoutStore.save(layout)
                        },
                        homeAddRecordType = homeAddRecordType,
                        onHomeAddRecordTypeChange = { type ->
                            homeAddRecordType = type
                            homeAddRecordTypeStore.save(type)
                        },
                        onInteractiveCardsEnabledChange = { enabled ->
                            interactiveCardsEnabled = enabled
                            cardInteractionStore.save(enabled)
                        },
                        onTrashRetentionDaysChange = { days ->
                            trashRetentionDays = days
                            trashRetentionStore.saveDays(days)
                        },
                        developerModeEnabled = developerModeEnabled,
                         onDeveloperModeToggle = {
                             developerModeEnabled = !developerModeEnabled
                             developerSettingsStore.saveEnabled(developerModeEnabled)
                         },
                         chromeSettings = chromeSettings,
                         onChromeSettingsChange = { updated ->
                             chromeSettings = updated.normalized()
                             developerSettingsStore.saveChromeSettings(chromeSettings)
                         },
                         topBarIconSettings = topBarIconSettings,
                         onTopBarIconSettingsChange = { updated ->
                             topBarIconSettings = updated.normalized()
                             developerSettingsStore.saveTopBarIconSettings(topBarIconSettings)
                         },
                         cardTypographySettings = cardTypographySettings,
                         onCardTypographySettingsChange = { updated ->
                             cardTypographySettings = updated.normalized()
                             developerSettingsStore.saveCardTypographySettings(cardTypographySettings)
                         },
                         buildVersion = BuildConfig.VERSION_NAME,
                        buildCommit = BuildConfig.GIT_COMMIT,
                        isDebugBuild = BuildConfig.DEBUG,
                        onBack = { navigation.closeSettings() }
                    )
                } else if (
                    navigation.activeModule == AppModule.TIMERS &&
                    activeCollectionId == null &&
                    selected == null
                ) {
                    ModuleTextScaleProvider(AppModule.TIMERS, moduleTextSizes, moduleTextBases) {
                        KitchenTimersScreen(
                            timers = kitchenTimers,
                        settings = kitchenTimerSettings,
                        initialEditingTimerId = pendingKitchenTimerEditId,
                        onEditorExit = {
                            pendingKitchenTimerEditId = null
                            navigation.returnFromTimerEditor()
                        },
                        topBarColor = activeThemeColors.topBar,
                        addButtonColor = activeThemeColors.addButton,
                        noteColors = displayedNoteColors,
                        dark = dark,
                        onTimersChange = ::updateKitchenTimers,
                        onReorderTimers = ::reorderKitchenTimers,
                        onSettingsChange = recordsViewModel::updateTimerSettings,
                        onRefresh = { recordsViewModel.refreshTimerStatesFromRepository() },
                            onOpenModules = { navigation.openModules() }
                        )
                    }
                } else if (selected == null) {
                    screenStateHolder.SaveableStateProvider(notesListStateKey) {
                    NotesHome(
                        notes = homeDisplayNotes, search = search, searchVisible = searchVisible,
                        noteColors = displayedNoteColors,
                        themeColors = activeThemeColors,
                        timelineDateColors = activeTimelineDateColors,
                        showTimelineDateHeaders = showTimelineDateHeaders,
                        dateHeaderTextSize = dateHeaderTextSize,
                        manualHomeOrderIds = manualHomeOrderIds,
                        collections = moduleCollections, activeCollectionId = activeCollectionId,
                        allCollections = collections,
                        onSelectCollection = { navigation.selectCollection(it) },
                        onCreateCollection = { name ->
                            val id = newRecordId()
                            recordsViewModel.createCollection(id, name, navigation.activeModule)
                            navigation.selectCollection(id)
                        },
                        onRenameCollection = { id, name ->
                            recordsViewModel.renameCollection(id, name)
                        },
                        onDeleteCollection = { id ->
                            if (recordsViewModel.deleteCollection(id) && navigation.activeCollectionId == id) {
                                navigation.selectCollection(null)
                            }
                        },
                        onMoveCollection = { id, delta ->
                            recordsViewModel.moveCollection(id, delta)
                        },
                        activeModule = navigation.activeModule,
                        moduleTextSizes = moduleTextSizes,
                        moduleTextBases = moduleTextBases,
                        onSetCollectionSharing = { id, modules ->
                            val collection = collections.firstOrNull { it.id == id }
                            recordsViewModel.setCollectionSharing(id, modules)
                            if (
                                activeCollectionId == id &&
                                navigation.activeModule != AppModule.ALL &&
                                collection != null &&
                                collection.ownerModule != navigation.activeModule &&
                                navigation.activeModule !in modules
                            ) {
                                navigation.selectCollection(null)
                            }
                        },
                        onTransferSelected = { ids, targetId ->
                            if (targetId != activeCollectionId) {
                                recordsViewModel.transferRecords(activeCollectionId, targetId, ids)
                            }
                        },
                        onSearch = { navigation.updateSearch(it) },
                        onToggleSearch = { navigation.toggleSearch() },
                        dark = dark,
                        onOpenSettings = { navigation.openSettings() },
                        onOpen = { id ->
                            val record = homeDisplayNotes.firstOrNull { it.id == id }
                            if (record?.type == RecordType.TIMER) {
                                pendingKitchenTimerEditId = id
                                navigation.openTimerEditorFromHome()
                            } else navigation.openRecord(id)
                        },
                        onArchiveSelected = { ids ->
                            val recordIds = ids.toSet()
                            val selectedRecords = activeNotes.filter { it.id in recordIds }
                            closeActiveSessionsForRemoved(selectedRecords)
                            selectedRecords.filter { it.type == RecordType.TIMER }
                                .forEach { recordTimerScheduler.cancel(it.id) }
                            if (recordIds.isNotEmpty()) {
                                if (homeTimelineMode) recordsViewModel.moveHomeRecordsToVault(recordIds, toTrash = false)
                                else recordsViewModel.moveActiveRecordsToVault(activeCollectionId, recordIds, toTrash = false)
                            }
                        },
                        onDeleteSelected = { ids ->
                            val recordIds = ids.toSet()
                            val selectedRecords = activeNotes.filter { it.id in recordIds }
                            closeActiveSessionsForRemoved(selectedRecords)
                            selectedRecords.filter { it.type == RecordType.TIMER }
                                .forEach { recordTimerScheduler.cancel(it.id) }
                            if (recordIds.isNotEmpty()) {
                                if (homeTimelineMode) recordsViewModel.moveHomeRecordsToVault(recordIds, toTrash = true)
                                else recordsViewModel.moveActiveRecordsToVault(activeCollectionId, recordIds, toTrash = true)
                            }
                        },
                        onMoveSelected = { ids, afterId, freeOrderMode ->
                            if (homeTimelineMode && freeOrderMode) {
                                val currentVisibleOrder = HomeTimelineOperations.orderedVisibleRecordsManually(
                                    homeDisplayNotes, manualHomeOrderIds
                                )
                                val reorderedVisible = NoteReorderModel.moveSelectedInCurrentOrder(
                                    currentVisibleOrder, ids, afterId
                                )
                                val visibleIds = homeDisplayNotes.filter { it.showOnHome }.map { it.id }.toSet()
                                val allIds = allHomeDisplayRecords.map { it.id }.toSet()
                                val fullOrder = (
                                    manualHomeOrderIds.orEmpty() +
                                        HomeTimelineOperations.orderedRecordsByDate(allHomeDisplayRecords).map { it.id }
                                    ).distinct().filter { it in allIds }
                                val reorderedIds = reorderedVisible.map { it.id }
                                val reorderedIterator = reorderedIds.iterator()
                                manualHomeOrderIds = fullOrder.map { id ->
                                    if (id in visibleIds && reorderedIterator.hasNext()) reorderedIterator.next() else id
                                }
                            } else {
                                val recordIds = ids.toSet()
                                if (recordIds.isNotEmpty()) {
                                    val recordAfterId = afterId
                                    if (homeTimelineMode) {
                                        recordsViewModel.reorderHomeRecords(recordIds, recordAfterId)
                                    } else if (navigation.activeModule == AppModule.PURCHASES && activeCollectionId == null) {
                                        recordsViewModel.reorderPurchases(recordIds, recordAfterId)
                                    } else {
                                        recordsViewModel.reorderActiveRecords(activeCollectionId, recordIds, recordAfterId)
                                    }
                                }
                            }
                        },
                        onTogglePinned = { ids ->
                            if (homeTimelineMode) recordsViewModel.toggleHomeRecordsPinned(ids)
                            else recordsViewModel.toggleActiveRecordsPinned(activeCollectionId, ids)
                        },
                        onToggleFavorite = { ids -> recordsViewModel.toggleRecordsFavorite(ids) },
                        onSetShowOnHome = { ids, show -> recordsViewModel.setRecordsShowOnHome(ids, show) },
                        onChangeNoteColor = { noteId, colorIndex ->
                            if (homeTimelineMode) recordsViewModel.changeHomeRecordColor(noteId, colorIndex)
                            else recordsViewModel.changeActiveRecordColor(activeCollectionId, noteId, colorIndex)
                        },
                        screenTitle = navigation.activeModule.title,
                        onOpenModules = { navigation.openModules() },
                        timelineMode = homeTimelineMode,
                        interactiveCards = interactiveCardsEnabled,
                        cardPreviewFields = cardPreviewFields,
                        showCollections = if (navigation.activeModule == AppModule.ALL) {
                            homeCollectionVisible
                        } else {
                            true
                        },
                        collectionsAvailable = moduleCollections.isNotEmpty() || activeCollectionId != null,
                        enabledModules = moduleConfiguration.enabledInOrder(),
                        homeButtonLayout = homeButtonLayout,
                        homeAddRecordType = homeAddRecordType,
                        isMainHome = navigation.activeModule == AppModule.ALL,
                        onQuickAction = { record ->
                            val now = System.currentTimeMillis()
                            if (record.type == RecordType.TIMER) {
                                val timer = record.toKitchenTimer()
                                val changed = if (timer.status == KitchenTimerStatus.RUNNING) {
                                    KitchenTimerOperations.pause(timer, now)
                                } else KitchenTimerOperations.start(timer, now)
                                updateKitchenTimers(kitchenTimers.map { if (it.id == record.id) changed else it })
                                return@NotesHome
                            }
                            val changed = CardInteractionOperations.applyQuickAction(record, now) ?: return@NotesHome
                            if (record.type == RecordType.TASK) {
                                timeTrackingRepository.update { current ->
                                    syncWorkSessionsForTaskChanges(
                                        oldRoots = listOf(record),
                                        newRoots = listOf(changed),
                                        currentState = current,
                                        nowMillis = now
                                    )
                                }
                            }
                            val updated = changed.copy(updated = now)
                            if (homeTimelineMode) recordsViewModel.updateHomeRecord(updated)
                            else recordsViewModel.updateActiveRecord(activeCollectionId, updated)
                            if (record.type == RecordType.TIMER) recordTimerScheduler.sync(updated)
                        },
                        onResetTimer = { record ->
                            if (record.type == RecordType.TIMER) {
                                val reset = KitchenTimerOperations.reset(record.toKitchenTimer())
                                updateKitchenTimers(kitchenTimers.map { if (it.id == record.id) reset else it })
                                return@NotesHome
                            }
                            val now = System.currentTimeMillis()
                            val reset = record.copy(
                                timerEndsAtMillis = null,
                                timerRemainingSeconds = record.timerDurationSeconds,
                                status = RecordStatus.WAITING,
                                updated = now
                            )
                            if (homeTimelineMode) recordsViewModel.updateHomeRecord(reset)
                            else recordsViewModel.updateActiveRecord(activeCollectionId, reset)
                            recordTimerScheduler.sync(reset)
                        },
                        onCreate = { requestedType ->
                            val type = navigation.activeModule.recordType ?: requestedType
                            if (type == RecordType.TIMER) {
                                val created = KitchenTimerOperations.create(newRecordId())
                                updateKitchenTimers(kitchenTimers + created)
                                pendingKitchenTimerEditId = created.id
                                navigation.openTimerEditorFromHome()
                            } else {
                                val now = System.currentTimeMillis()
                                val id = newRecordId()
                                recordsViewModel.createActiveRecord(activeCollectionId, Note(id, "", listOf(NoteBlock()), now, created = now, type = type))
                                navigation.openNewRecord(id)
                            }
                        }
                    )
                    }
                } else {
                    ModuleTextScaleProvider(moduleForRecordType(selected.type), moduleTextSizes, moduleTextBases) {
                        if (selected.type == RecordType.WORKOUT) {
                            WorkoutRecordEditor(
                        note = selected,
                        topBarColor = activeThemeColors.topBar,
                        onBack = {
                            if (!selected.hasContent()) {
                                if (homeTimelineMode) recordsViewModel.removeHomeRecord(selected.id)
                                else recordsViewModel.removeActiveRecord(activeCollectionId, selected.id)
                            }
                            navigation.closeEditor()
                        },
                        onChange = { changed ->
                            val updated = changed.copy(updated = System.currentTimeMillis())
                            if (homeTimelineMode) recordsViewModel.updateHomeRecord(updated)
                            else recordsViewModel.updateActiveRecord(activeCollectionId, updated)
                        }
                    )
                } else if (selected.type == RecordType.PURCHASE) {
                    PurchaseRecordEditor(
                        note = selected,
                        topBarColor = activeThemeColors.topBar,
                        onBack = {
                            if (!selected.hasContent()) {
                                if (homeTimelineMode) recordsViewModel.removeHomeRecord(selected.id)
                                else recordsViewModel.removeActiveRecord(activeCollectionId, selected.id)
                            }
                            navigation.closeEditor()
                        },
                        onChange = { changed ->
                            val updated = changed.copy(updated = System.currentTimeMillis())
                            if (homeTimelineMode) recordsViewModel.updateHomeRecord(updated)
                            else recordsViewModel.updateActiveRecord(activeCollectionId, updated)
                        }
                    )
                } else if (selected.type == RecordType.NUTRITION) {
                    NutritionRecordEditor(
                        note = selected,
                        products = snapshot.nutritionProducts,
                        onProductsChange = recordsViewModel::updateNutritionProducts,
                        topBarColor = activeThemeColors.topBar,
                        addButtonColor = activeThemeColors.addButton,
                        onBack = {
                            if (!selected.hasContent()) {
                                if (homeTimelineMode) recordsViewModel.removeHomeRecord(selected.id)
                                else recordsViewModel.removeActiveRecord(activeCollectionId, selected.id)
                            }
                            navigation.closeEditor()
                        },
                        onSaved = { navigation.closeEditor() },
                        onChange = { changed ->
                            val updated = changed.copy(updated = System.currentTimeMillis())
                            if (homeTimelineMode) recordsViewModel.updateHomeRecord(updated)
                            else recordsViewModel.updateActiveRecord(activeCollectionId, updated)
                        }
                    )
                } else if (selected.type == RecordType.TIMER) {
                    TimerRecordEditor(
                        note = selected,
                        topBarColor = activeThemeColors.topBar,
                        onBack = {
                            if (!selected.hasContent()) {
                                if (homeTimelineMode) recordsViewModel.removeHomeRecord(selected.id)
                                else recordsViewModel.removeActiveRecord(activeCollectionId, selected.id)
                            }
                            navigation.closeEditor()
                        },
                        onChange = { changed ->
                            val updated = changed.copy(updated = System.currentTimeMillis())
                            if (homeTimelineMode) recordsViewModel.updateHomeRecord(updated)
                            else recordsViewModel.updateActiveRecord(activeCollectionId, updated)
                            recordTimerScheduler.sync(updated)
                        }
                    )
                } else {
                    NoteEditor(
                        note = selected,
                        dark = dark,
                        topBarColor = activeThemeColors.topBar,
                        addButtonColor = activeThemeColors.addButton,
                        selectionColor = activeThemeColors.selection,
                        autoFocus = autoFocusNewNote,
                        attachmentStore = noteAttachmentStore,
                        timeTrackingState = timeTrackingState,
                        onTimeTrackingStateChange = { updated ->
                            timeTrackingRepository.update { current ->
                                mergeTimeTrackingUiChange(current, timeTrackingState, updated)
                            }
                        },
                        onBack = {
                            if (!selected.hasContent()) {
                                if (homeTimelineMode) recordsViewModel.removeHomeRecord(selected.id)
                                else recordsViewModel.removeActiveRecord(activeCollectionId, selected.id)
                            }
                            navigation.closeEditor()
                        },
                        onChange = { changed ->
                            val previous = activeNotes.firstOrNull { it.id == changed.id } ?: selected
                            val now = System.currentTimeMillis()
                            timeTrackingRepository.update { current ->
                                syncWorkSessionsForTaskChanges(
                                    oldRoots = listOf(previous),
                                    newRoots = listOf(changed),
                                    currentState = current,
                                    nowMillis = now
                                )
                            }
                            val index = activeNotes.indexOfFirst { it.id == changed.id }
                            if (index >= 0) {
                                val updated = changed.copy(updated = now)
                                if (homeTimelineMode) recordsViewModel.updateHomeRecord(updated)
                                else recordsViewModel.updateActiveRecord(activeCollectionId, updated)
                            }
                        },
                        onDelete = { promoteChildren ->
                            closeActiveSessionsForRemoved(listOf(selected))
                            if (homeTimelineMode) recordsViewModel.moveHomeRecordsToVault(setOf(selected.id), toTrash = true)
                            else recordsViewModel.moveActiveRecordsToVault(activeCollectionId, setOf(selected.id), toTrash = true)
                            navigation.closeEditor()
                        },
                        onShare = { activity.shareNote(selected) }
                    )
                        }
                    }
                }
            }
            }
}
