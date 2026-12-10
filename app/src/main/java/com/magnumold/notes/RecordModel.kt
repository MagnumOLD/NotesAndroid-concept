package com.magnumold.notes

internal enum class RecordType {
    NOTE,
    TASK,
    PURCHASE,
    TIMER,
    NUTRITION,
    WORKOUT
}

internal enum class RecordStatus {
    WAITING,
    IN_PROGRESS,
    PAUSED,
    COMPLETED,
    CANCELLED,
    MISSED
}

internal enum class RecordDateMode {
    DATE,
    DEADLINE
}

internal object RecordStatusRules {
    fun applyDeadline(
        status: RecordStatus,
        dateMode: RecordDateMode?,
        dateAt: Long?,
        now: Long,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): RecordStatus {
        if (status == RecordStatus.COMPLETED || status == RecordStatus.PAUSED ||
            status == RecordStatus.CANCELLED || status == RecordStatus.MISSED
        ) return status
        if (dateMode != RecordDateMode.DEADLINE || dateAt == null) return status

        // DatePicker dates are UTC-midnight calendar dates, while "now" is an
        // instant. Compare calendar-day keys in the device timezone instead
        // of adding 24 hours (which breaks around timezone and DST changes).
        val deadlineDay = timelineDayKey(dateAt, isDateOnly = true)
        val currentDay = timelineDayKey(now, isDateOnly = false, timeZone = timeZone)
        return if (currentDay > deadlineDay) RecordStatus.MISSED else status
    }
}

internal data class NoteBlock(val text: String = "", val checked: Boolean = false, val isChecklist: Boolean = false, val id: String = java.util.UUID.randomUUID().toString())
internal data class Note(
    val id: Long, val title: String, val blocks: List<NoteBlock>, val updated: Long,
    val colorIndex: Int = 0, val pinned: Boolean = false, val created: Long = updated,
    val type: RecordType = RecordType.NOTE, val status: RecordStatus = RecordStatus.WAITING,
    val dateMode: RecordDateMode? = null, val dateAt: Long? = null,
    val titleEnabled: Boolean = false, val titleText: String = "",
    val descriptionEnabled: Boolean = false, val descriptionText: String = "",
    val deadlineResumeOverride: Boolean = false, val children: List<Note> = emptyList(),
    val statusBeforeAutoCompletion: RecordStatus? = null,
    val timeTrackingEnabled: Boolean = false,
    val scheduledAt: Long? = null,
    val showOnHome: Boolean = true,
    val favorite: Boolean = false,
    val homeOrder: Long = created,
    val timerDurationSeconds: Long = 300L,
    val timerEndsAtMillis: Long? = null,
    val timerRemainingSeconds: Long? = null,
    val timerSoundUri: String? = null,
    val timerAlertStartedAtMillis: Long? = null,
    val nutritionGrams: Double = 0.0,
    val nutritionCalories: Double = 0.0,
    val nutritionProtein: Double = 0.0,
    val nutritionFat: Double = 0.0,
    val nutritionCarbs: Double = 0.0,
    val nutritionItems: List<NutritionMealItem> = emptyList(),
    val purchaseQuantity: Double = 1.0,
    val purchaseUnitPrice: Double = 0.0,
    val workoutSets: Int = 3,
    val workoutReps: Int = 10,
    val workoutWeightKg: Double = 0.0,
    /** Canonical rich content for ordinary notes; null keeps legacy records lazy and compatible. */
    val document: NoteDocument? = null
)

internal data class NutritionProduct(
    val id: Long, val name: String, val caloriesPer100g: Double,
    val proteinPer100g: Double, val fatPer100g: Double, val carbsPer100g: Double
)
internal data class NutritionMealItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val productId: Long, val productName: String, val grams: Double,
    val caloriesPer100g: Double, val proteinPer100g: Double,
    val fatPer100g: Double, val carbsPer100g: Double,
    val calories: Double, val protein: Double, val fat: Double, val carbs: Double,
    val mealId: String = "legacy-meal", val mealName: String = "Приём 1"
)
internal data class NoteCollection(
    val id: Long,
    val name: String,
    val notes: List<Note> = emptyList(),
    val ownerModule: AppModule = AppModule.NOTES,
    val sharedWith: Set<AppModule> = emptySet()
) {
    fun isVisibleIn(module: AppModule): Boolean =
        if (module == AppModule.ALL) ownerModule == AppModule.ALL
        else ownerModule == module || module in sharedWith

    fun normalizedSharing(): NoteCollection = copy(
        sharedWith = sharedWith.filter { it != AppModule.ALL && it != ownerModule }.toSet()
    )
}

internal fun inferLegacyCollectionAccess(notes: List<Note>): Pair<AppModule, Set<AppModule>> {
    val modules = notes.mapNotNull { note ->
        AppModule.entries.firstOrNull { it.recordType == note.type }
    }
    val owner = modules.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        ?: AppModule.NOTES
    return owner to modules.toSet().filter { it != owner }.toSet()
}
internal data class PersistenceSnapshot(
    val notes: List<Note>,
    val collections: List<NoteCollection>,
    val archived: List<VaultNote>,
    val trash: List<VaultNote>,
    val nutritionProducts: List<NutritionProduct> = emptyList(),
    val timerSettings: KitchenTimerSettings = KitchenTimerSettings()
)
internal data class VaultNote(
    val note: Note,
    val collectionId: Long?,
    val position: Int,
    val movedAt: Long,
    val previousRecordId: Long? = null,
    val nextRecordId: Long? = null
)

/** Record IDs are global across active records, nested tasks and both vaults. */
internal fun PersistenceSnapshot.hasUniqueRecordIds(): Boolean {
    val ids = HashSet<Long>()
    fun collect(note: Note): Boolean {
        if (!ids.add(note.id)) return false
        return note.children.all(::collect)
    }
    fun collectAll(notes: List<Note>): Boolean = notes.all(::collect)

    if (!collectAll(notes)) return false
    if (!collections.all { collectAll(it.notes) }) return false
    if (!archived.all { collect(it.note) }) return false
    if (!trash.all { collect(it.note) }) return false
    return true
}

internal fun PersistenceSnapshot.hasValidIdentifiers(): Boolean =
    hasUniqueRecordIds() &&
        collections.map { it.id }.toSet().size == collections.size &&
        nutritionProducts.map { it.id }.toSet().size == nutritionProducts.size

internal fun List<NoteBlock>.toPlainText(): String = joinToString("\n\n") { block ->
    (if (block.isChecklist) (if (block.checked) "☑ " else "☐ ") else "") + block.text
}

/**
 * Rebuilds editor blocks from the plain-text representation while retaining
 * metadata and stable IDs for blocks that still occupy the same paragraph.
 * Checklist markers are part of the editor text, so toggling/removing one is
 * reflected in the model rather than silently discarded.
 */
internal fun List<NoteBlock>.withEditedPlainText(value: String): List<NoteBlock> {
    val paragraphs = value.split("\n\n")
    val oldParagraphs = map { block ->
        (if (block.isChecklist) (if (block.checked) "☑ " else "☐ ") else "") + block.text
    }

    // Match the unchanged prefix and suffix. This is linear-time and avoids
    // an expensive alignment matrix on every keystroke in long notes.
    val oldCount = oldParagraphs.size
    val newCount = paragraphs.size
    val matchedOldIndex = IntArray(newCount) { -1 }
    val sharedLimit = minOf(oldCount, newCount)

    var prefix = 0
    while (prefix < sharedLimit && oldParagraphs[prefix] == paragraphs[prefix]) {
        matchedOldIndex[prefix] = prefix
        prefix++
    }

    var suffix = 0
    while (
        suffix < oldCount - prefix &&
        suffix < newCount - prefix &&
        oldParagraphs[oldCount - suffix - 1] == paragraphs[newCount - suffix - 1]
    ) {
        val oldIndex = oldCount - suffix - 1
        val newIndex = newCount - suffix - 1
        matchedOldIndex[newIndex] = oldIndex
        suffix++
    }

    // A one-for-one middle segment represents edits to existing paragraphs.
    // If its size changes, leave it unmatched rather than transferring IDs
    // or checklist metadata to a potentially different paragraph.
    val oldMiddleCount = oldCount - prefix - suffix
    val newMiddleCount = newCount - prefix - suffix
    if (oldMiddleCount == newMiddleCount) {
        for (offset in 0 until oldMiddleCount) {
            matchedOldIndex[prefix + offset] = prefix + offset
        }
    }

    return paragraphs.mapIndexed { index, paragraph ->
        val previous = getOrNull(matchedOldIndex[index])
        val checked = paragraph.startsWith("☑ ")
        val hasChecklistMarker = checked || paragraph.startsWith("☐ ")
        val text = if (hasChecklistMarker) paragraph.substring(2) else paragraph
        if (previous != null) {
            previous.copy(
                text = text,
                checked = checked,
                isChecklist = hasChecklistMarker
            )
        } else {
            NoteBlock(
                text = text,
                checked = checked,
                isChecklist = hasChecklistMarker
            )
        }
    }
}

internal fun Note.noteDocumentOrLegacy(): NoteDocument? =
    if (type == RecordType.NOTE) document ?: NoteDocumentOperations.fromLegacy(blocks) else null

internal fun Note.matchesSearch(query: String): Boolean {
    val bodyMatches = if (type == RecordType.NOTE && document != null) {
        NoteDocumentOperations.matchesSearch(document, query)
    } else {
        blocks.any { it.text.contains(query, ignoreCase = true) }
    }
    return bodyMatches ||
        titleText.contains(query, ignoreCase = true) ||
        descriptionText.contains(query, ignoreCase = true) ||
        nutritionItems.any { it.productName.contains(query, ignoreCase = true) } ||
        children.any { it.matchesSearch(query) }
}

internal fun Note.hasContent(): Boolean {
    val bodyHasContent = if (type == RecordType.NOTE && document != null) {
        NoteDocumentOperations.hasContent(document)
    } else {
        blocks.any { it.text.isNotBlank() }
    }
    return (type == RecordType.TIMER) ||
        (type == RecordType.NUTRITION && (titleText.isNotBlank() || nutritionItems.isNotEmpty() || nutritionGrams > 0.0 || nutritionCalories > 0.0 || nutritionProtein > 0.0 || nutritionFat > 0.0 || nutritionCarbs > 0.0)) ||
        (type == RecordType.PURCHASE && (purchaseQuantity != 1.0 || purchaseUnitPrice > 0.0)) ||
        (type == RecordType.WORKOUT && (workoutSets != 3 || workoutReps != 10 || workoutWeightKg > 0.0)) ||
        bodyHasContent ||
        titleText.isNotBlank() ||
        descriptionText.isNotBlank() ||
        children.any { it.hasContent() }
}

internal fun Note.recordStatus(now: Long = System.currentTimeMillis()): RecordStatus =
    if (deadlineResumeOverride) status
    else RecordStatusRules.applyDeadline(status, dateMode, dateAt, now)

internal fun withUpdatedRecordChildren(parent: Note, children: List<Note>): Note {
    val wasAllCompleted = parent.children.isNotEmpty() &&
        parent.children.all { it.recordStatus() == RecordStatus.COMPLETED }
    val isAllCompleted = children.isNotEmpty() &&
        children.all { it.recordStatus() == RecordStatus.COMPLETED }
    return when {
        isAllCompleted && !wasAllCompleted -> parent.copy(
            children = children,
            status = RecordStatus.COMPLETED,
            statusBeforeAutoCompletion = parent.status
        )
        wasAllCompleted && !isAllCompleted && parent.statusBeforeAutoCompletion != null ->
            parent.copy(
                children = children,
                status = parent.statusBeforeAutoCompletion,
                statusBeforeAutoCompletion = null
            )
        else -> parent.copy(children = children)
    }
}

internal fun newRecordId(): Long {
    var id: Long
    do {
        id = java.util.UUID.randomUUID().mostSignificantBits and Long.MAX_VALUE
    } while (id == 0L)
    return id
}

