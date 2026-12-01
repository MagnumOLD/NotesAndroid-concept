package com.magnumold.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class VerticalHomeActionPanelTest {

    @Test
    fun mainHomeUsesConfiguredAddRecordType() {
        val configuredType = AppModule.entries.first { it.recordType != null }.recordType!!
        val activeModule = AppModule.entries.first { it.recordType != null }

        assertEquals(
            configuredType,
            homeAddRecordTypeForScreen(
                isMainHome = true,
                homeAddRecordType = configuredType,
                activeModule = activeModule
            )
        )
    }

    @Test
    fun moduleHomeUsesItsOwnRecordType() {
        val homeType = AppModule.entries.first { it.recordType != null }.recordType!!

        AppModule.entries
            .filter { it.recordType != null }
            .forEach { module ->
                assertEquals(
                    module.recordType,
                    homeAddRecordTypeForScreen(
                        isMainHome = false,
                        homeAddRecordType = homeType,
                        activeModule = module
                    )
                )
            }
    }
}
