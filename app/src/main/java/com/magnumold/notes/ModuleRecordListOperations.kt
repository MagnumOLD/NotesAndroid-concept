package com.magnumold.notes

/**
 * Module-wide list operations. A module's "All" list combines unassigned
 * records with records from every collection visible in that module.
 */
internal object ModuleRecordListOperations {
    fun recordsForList(snapshot: PersistenceSnapshot, module: AppModule): List<Note> =
        snapshot.notes + snapshot.collections
            .filter { it.isVisibleIn(module) }
            .flatMap { it.notes }

    /**
     * Reordering stays inside the record's original storage list. A drag
     * between different collections does not silently change collection
     * membership; moving between collections remains an explicit transfer.
     */
    fun reorder(
        snapshot: PersistenceSnapshot,
        module: AppModule,
        ids: Set<Long>,
        afterId: Long?
    ): PersistenceSnapshot {
        if (ids.isEmpty()) return snapshot

        val matchingCollections = snapshot.collections.filter { collection ->
            collection.isVisibleIn(module) && collection.notes.any { it.id in ids }
        }
        val rootContainsSelection = snapshot.notes.any { it.id in ids }
        val ownerCount = matchingCollections.size + (if (rootContainsSelection) 1 else 0)
        if (ownerCount != 1) return snapshot

        val collectionId = matchingCollections.singleOrNull()?.id
        val ownerNotes = if (collectionId == null) snapshot.notes
            else matchingCollections.single().notes
        if (ids.any { id -> ownerNotes.none { it.id == id } }) return snapshot
        if (afterId != null && ownerNotes.none { it.id == afterId }) return snapshot

        return RecordListOperations.reorder(snapshot, collectionId, ids, afterId)
    }

    /**
     * Transfer selected records from anywhere in the module-wide list into
     * one destination. Their relative display order is retained.
     */
    fun transfer(
        snapshot: PersistenceSnapshot,
        module: AppModule,
        targetId: Long?,
        ids: Set<Long>
    ): PersistenceSnapshot {
        if (ids.isEmpty()) return snapshot
        if (targetId != null && snapshot.collections.none {
                it.id == targetId && it.isVisibleIn(module)
            }
        ) return snapshot

        val alreadyInTarget = if (targetId == null) {
            snapshot.notes.mapTo(mutableSetOf()) { it.id }
        } else {
            snapshot.collections.first { it.id == targetId }.notes.mapTo(mutableSetOf()) { it.id }
        }
        val moving = recordsForList(snapshot, module).filter {
            it.id in ids && it.id !in alreadyInTarget
        }
        if (moving.isEmpty()) return snapshot
        val movingIds = moving.mapTo(mutableSetOf()) { it.id }
        val withoutMoving = snapshot.copy(
            notes = snapshot.notes.filterNot { it.id in movingIds },
            collections = snapshot.collections.map { collection ->
                if (collection.isVisibleIn(module)) {
                    collection.copy(notes = collection.notes.filterNot { it.id in movingIds })
                } else collection
            }
        )
        val updated = if (targetId == null) {
            withoutMoving.copy(notes = moving + withoutMoving.notes)
        } else {
            withoutMoving.copy(collections = withoutMoving.collections.map { collection ->
                if (collection.id == targetId) collection.copy(notes = moving + collection.notes)
                else collection
            })
        }
        return updated.takeIf { it.hasValidIdentifiers() } ?: snapshot
    }
}
