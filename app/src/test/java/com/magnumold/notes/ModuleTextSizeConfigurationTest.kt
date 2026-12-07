package com.magnumold.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class ModuleTextSizeConfigurationTest {
    @Test
    fun defaultsEveryModuleToStandard() {
        val configuration = ModuleTextSizeConfiguration()

        AppModule.entries.filter { it != AppModule.ALL }.forEach { module ->
            assertEquals(ModuleTextSize.STANDARD, configuration.sizeFor(module))
        }
        assertEquals(ModuleTextSize.STANDARD, configuration.sizeFor(AppModule.ALL))
    }

    @Test
    fun changingOneModuleDoesNotChangeOtherModules() {
        val configuration = ModuleTextSizeConfiguration()
            .withSize(AppModule.TASKS, ModuleTextSize.LARGE)

        assertEquals(ModuleTextSize.LARGE, configuration.sizeFor(AppModule.TASKS))
        assertEquals(ModuleTextSize.STANDARD, configuration.sizeFor(AppModule.NOTES))
        assertEquals(ModuleTextSize.STANDARD, configuration.sizeFor(AppModule.PURCHASES))
    }

    @Test
    fun configurationFillsMissingModulesWithStandard() {
        val configuration = ModuleTextSizeConfiguration(
            sizes = mapOf(AppModule.NUTRITION to ModuleTextSize.SMALL)
        ).normalized()

        assertEquals(ModuleTextSize.SMALL, configuration.sizeFor(AppModule.NUTRITION))
        assertEquals(ModuleTextSize.STANDARD, configuration.sizeFor(AppModule.WORKOUTS))
        val bases = ModuleTextBaseConfiguration()
        assertEquals(13f, bases.effectiveSize(AppModule.NUTRITION, ModuleTextRole.HELPER, ModuleTextSize.STANDARD), 0.0001f)
        assertEquals(12.5f, bases.effectiveSize(AppModule.NUTRITION, ModuleTextRole.HELPER, ModuleTextSize.SMALL), 0.0001f)
        assertEquals(14.5f, bases.effectiveSize(AppModule.NUTRITION, ModuleTextRole.HELPER, ModuleTextSize.LARGE), 0.0001f)
    }

    @Test
    fun baseSizesAreIndependentByModuleAndRole() {
        val changed = ModuleTextBaseConfiguration()
            .withBaseSize(AppModule.TASKS, ModuleTextRole.BODY, 19.5f)
            .withBaseSize(AppModule.TASKS, ModuleTextRole.HELPER, 11f)

        assertEquals(19.5f, changed.baseSize(AppModule.TASKS, ModuleTextRole.BODY), 0.001f)
        assertEquals(11f, changed.baseSize(AppModule.TASKS, ModuleTextRole.HELPER), 0.001f)
        assertEquals(16f, changed.baseSize(AppModule.NOTES, ModuleTextRole.BODY), 0.001f)
        assertEquals(12f, changed.baseSize(AppModule.TASKS, ModuleTextRole.METADATA), 0.001f)
    }

    @Test
    fun smallAndLargeModesUseRoleSpecificOffsetsFromTheChosenBase() {
        val bases = ModuleTextBaseConfiguration()
            .withBaseSize(AppModule.NOTES, ModuleTextRole.BODY, 20f)
            .withBaseSize(AppModule.NOTES, ModuleTextRole.HELPER, 12f)

        assertEquals(20f, bases.effectiveSize(AppModule.NOTES, ModuleTextRole.BODY, ModuleTextSize.STANDARD), 0.001f)
        assertEquals(19f, bases.effectiveSize(AppModule.NOTES, ModuleTextRole.BODY, ModuleTextSize.SMALL), 0.001f)
        assertEquals(22f, bases.effectiveSize(AppModule.NOTES, ModuleTextRole.BODY, ModuleTextSize.LARGE), 0.001f)
        assertEquals(11.5f, bases.effectiveSize(AppModule.NOTES, ModuleTextRole.HELPER, ModuleTextSize.SMALL), 0.001f)
        assertEquals(13.5f, bases.effectiveSize(AppModule.NOTES, ModuleTextRole.HELPER, ModuleTextSize.LARGE), 0.001f)
    }

    @Test
    fun eachModuleExposesOnlyRolesUsedByItsVisibleContent() {
        assertEquals(
            listOf(
                ModuleTextRole.CARD_PRIMARY,
                ModuleTextRole.CARD_SECONDARY,
                ModuleTextRole.BODY,
                ModuleTextRole.EDITOR_TITLE,
                ModuleTextRole.SECONDARY,
                ModuleTextRole.SECTION_LABEL,
                ModuleTextRole.HELPER
            ),
            moduleTextRoles(AppModule.NOTES)
        )
        assertEquals(
            listOf(
                ModuleTextRole.CARD_PRIMARY,
                ModuleTextRole.CARD_SECONDARY,
                ModuleTextRole.BODY,
                ModuleTextRole.EDITOR_TITLE,
                ModuleTextRole.SECONDARY,
                ModuleTextRole.SECTION_LABEL,
                ModuleTextRole.HELPER,
                ModuleTextRole.LABEL_SMALL
            ),
            moduleTextRoles(AppModule.TASKS)
        )
        assertEquals(
            listOf(
                ModuleTextRole.CARD_PRIMARY,
                ModuleTextRole.CARD_SECONDARY,
                ModuleTextRole.BODY,
                ModuleTextRole.SECTION_HEADING,
                ModuleTextRole.SECONDARY,
                ModuleTextRole.HELPER,
                ModuleTextRole.TITLE_MEDIUM,
                ModuleTextRole.HEADLINE_MEDIUM,
                ModuleTextRole.DISPLAY
            ),
            moduleTextRoles(AppModule.TIMERS)
        )
        assertEquals(
            listOf(
                ModuleTextRole.CARD_PRIMARY,
                ModuleTextRole.CARD_SECONDARY,
                ModuleTextRole.BODY,
                ModuleTextRole.SECTION_HEADING,
                ModuleTextRole.EDITOR_TITLE,
                ModuleTextRole.SECONDARY,
                ModuleTextRole.HELPER,
                ModuleTextRole.LABEL_SMALL
            ),
            moduleTextRoles(AppModule.NUTRITION)
        )
        listOf(AppModule.WORKOUTS, AppModule.PURCHASES).forEach { module ->
            assertEquals(
                listOf(
                    ModuleTextRole.CARD_PRIMARY,
                    ModuleTextRole.CARD_SECONDARY,
                    ModuleTextRole.BODY,
                    ModuleTextRole.SECONDARY,
                    ModuleTextRole.HELPER,
                    ModuleTextRole.TITLE_MEDIUM,
                    ModuleTextRole.HEADLINE
                ),
                moduleTextRoles(module)
            )
        }
        assertEquals(emptyList<ModuleTextRole>(), moduleTextRoles(AppModule.ALL))
    }

    @Test
    fun resetRestoresDefaultRoleAndModuleValues() {
        val changed = ModuleTextBaseConfiguration()
            .withBaseSize(AppModule.PURCHASES, ModuleTextRole.BODY, 23f)
            .withBaseSize(AppModule.PURCHASES, ModuleTextRole.HELPER, 10f)

        val roleReset = changed.resetRole(AppModule.PURCHASES, ModuleTextRole.BODY)
        assertEquals(16f, roleReset.baseSize(AppModule.PURCHASES, ModuleTextRole.BODY), 0.001f)
        assertEquals(10f, roleReset.baseSize(AppModule.PURCHASES, ModuleTextRole.HELPER), 0.001f)

        val moduleReset = changed.resetModule(AppModule.PURCHASES)
        ModuleTextRole.entries.forEach { role ->
            assertEquals(role.defaultSp, moduleReset.baseSize(AppModule.PURCHASES, role), 0.001f)
        }
    }
}
