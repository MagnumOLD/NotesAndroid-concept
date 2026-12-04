package com.magnumold.notes

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

internal object PurchaseOperations {
    /**
     * Returns purchases for the currently selected purchase list.
     * With no selected collection, includes unassigned purchases and every
     * collection visible in the Purchases module.
     */
    fun recordsForList(snapshot: PersistenceSnapshot, collectionId: Long?): List<Note> {
        val source = if (collectionId != null) {
            snapshot.collections.firstOrNull {
                it.id == collectionId && it.isVisibleIn(AppModule.PURCHASES)
            }?.notes.orEmpty()
        } else {
            snapshot.notes + snapshot.collections
                .filter { it.isVisibleIn(AppModule.PURCHASES) }
                .flatMap { it.notes }
        }
        return source.filter { it.type == RecordType.PURCHASE }
            .let { records ->
                if (collectionId == null) records.sortedByDescending { it.homeOrder } else records
            }
    }

    /**
     * Reorders the unified Purchases view without moving records out of their
     * original notebook or collection. The shared homeOrder field persists the
     * cross-source order while preserving each record's ownership.
     */
    fun reorder(snapshot: PersistenceSnapshot, ids: Set<Long>, afterId: Long?): PersistenceSnapshot {
        if (ids.isEmpty()) return snapshot
        val current = recordsForList(snapshot, collectionId = null)
            .sortedByDescending { it.pinned }
        val reordered = NoteReorderModel.moveSelected(current, ids, afterId)
        if (reordered == current) return snapshot

        val orderBase = System.currentTimeMillis()
        val orderById = reordered.mapIndexed { index, note ->
            note.id to (orderBase + reordered.size - index)
        }.toMap()

        val updatedNotes = snapshot.notes.map { note ->
            orderById[note.id]?.let { note.copy(homeOrder = it) } ?: note
        }
        val updatedCollections = snapshot.collections.map { collection ->
            if (!collection.isVisibleIn(AppModule.PURCHASES)) collection
            else collection.copy(notes = collection.notes.map { note ->
                orderById[note.id]?.let { note.copy(homeOrder = it) } ?: note
            })
        }
        return snapshot.copy(notes = updatedNotes, collections = updatedCollections)
    }

    /**
     * Updates a purchase from the Purchases module. The unfiltered module list
     * includes purchases stored in collections, so a null collectionId must
     * search all active purchase locations instead of only snapshot.notes.
     */
    fun updateRecord(
        snapshot: PersistenceSnapshot,
        collectionId: Long?,
        note: Note
    ): PersistenceSnapshot {
        if (note.type != RecordType.PURCHASE) return snapshot
        if (collectionId != null) {
            return RecordListOperations.update(snapshot, collectionId, note)
        }

        if (snapshot.notes.any { it.id == note.id }) {
            return RecordListOperations.update(snapshot, null, note)
        }

        val collection = snapshot.collections.firstOrNull { candidate ->
            candidate.notes.any { it.id == note.id }
        } ?: return snapshot
        val updated = snapshot.copy(collections = snapshot.collections.map { candidate ->
            if (candidate.id == collection.id) {
                candidate.copy(notes = candidate.notes.map { current ->
                    if (current.id == note.id) note else current
                })
            } else candidate
        })
        return updated.takeIf { it.hasUniqueRecordIds() } ?: snapshot
    }

    fun normalizeAmount(value: Double): Double =
        if (value.isFinite()) value.coerceAtLeast(0.0) else 0.0

    private fun decimalAmount(value: Double): BigDecimal =
        BigDecimal.valueOf(normalizeAmount(value))

    fun totalCost(quantity: Double, unitPrice: Double): BigDecimal =
        decimalAmount(quantity).multiply(decimalAmount(unitPrice))

    fun sumTotalCost(records: Iterable<Note>): BigDecimal =
        records.fold(BigDecimal.ZERO) { sum, record ->
            sum.add(totalCost(record.purchaseQuantity, record.purchaseUnitPrice))
        }

    /**
     * Keeps the existing one-decimal preview for fractional amounts while
     * preserving large integral totals that do not fit in a signed Long.
     */
    fun formatAmount(value: Double, locale: Locale = Locale.getDefault()): String {
        if (!value.isFinite()) return "—"
        return formatAmount(BigDecimal.valueOf(value), locale)
    }

    /** Formats an exact aggregate without introducing Double rounding errors. */
    fun formatAmount(value: BigDecimal, locale: Locale = Locale.getDefault()): String {
        val normalized = value.max(BigDecimal.ZERO).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros()
        return NumberFormat.getNumberInstance(locale).apply {
            isGroupingUsed = false
            minimumFractionDigits = 0
            maximumFractionDigits = 1
        }.format(normalized)
    }

    /**
     * Formats the editor total with exact decimal multiplication. Imported
     * finite values can still overflow the Double range; keep that result out
     * of the UI instead of rendering a misleading infinite value.
     */
    fun formatTotalCost(
        quantity: Double,
        unitPrice: Double,
        locale: Locale = Locale.getDefault()
    ): String {
        val total = totalCost(quantity, unitPrice).setScale(2, RoundingMode.HALF_UP)
        if (total > BigDecimal.valueOf(Double.MAX_VALUE)) return "—"
        return NumberFormat.getNumberInstance(locale).apply {
            isGroupingUsed = false
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }.format(total)
    }
}
