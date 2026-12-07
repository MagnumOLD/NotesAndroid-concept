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
        assertEquals(0.90f, configuration.sizeFor(AppModule.NUTRITION).scale, 0.0001f)
        assertEquals(1.15f, ModuleTextSize.LARGE.scale, 0.0001f)
    }
}
