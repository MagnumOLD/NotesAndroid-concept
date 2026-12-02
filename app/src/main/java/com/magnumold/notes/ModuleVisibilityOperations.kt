package com.magnumold.notes

internal object ModuleVisibilityOperations {
    fun visibleRecords(records: List<Note>, enabledModules: Set<AppModule>): List<Note> {
        val enabledTypes = enabledModules.mapNotNull { it.recordType }.toSet()
        return records.filter { it.type in enabledTypes }
    }

    /**
     * A selected collection is a shared container: its contents must remain
     * intact when viewed from another module, regardless of record type.
     * Outside a collection, keep the module's existing visibility and type rules.
     */
    fun displayedRecords(
        records: List<Note>,
        enabledModules: Set<AppModule>,
        activeModule: AppModule,
        collectionSelected: Boolean
    ): List<Note> {
        if (collectionSelected) return records

        return visibleRecords(records, enabledModules).filter { record ->
            activeModule.recordType == null || record.type == activeModule.recordType
        }
    }
}
