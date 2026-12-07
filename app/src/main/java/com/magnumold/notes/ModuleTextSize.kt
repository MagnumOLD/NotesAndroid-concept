package com.magnumold.notes

import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

internal enum class ModuleTextSize(val label: String, val scale: Float) {
    SMALL("Мелкий", 0.90f),
    STANDARD("Стандартный", 1.00f),
    LARGE("Крупный", 1.15f)
}

internal data class ModuleTextSizeConfiguration(
    val sizes: Map<AppModule, ModuleTextSize> = AppModule.entries
        .filter { it != AppModule.ALL }
        .associateWith { ModuleTextSize.STANDARD }
) {
    fun sizeFor(module: AppModule): ModuleTextSize =
        if (module == AppModule.ALL) ModuleTextSize.STANDARD
        else sizes[module] ?: ModuleTextSize.STANDARD

    fun withSize(module: AppModule, size: ModuleTextSize): ModuleTextSizeConfiguration {
        require(module != AppModule.ALL)
        return copy(sizes = normalized().sizes + (module to size))
    }

    fun normalized(): ModuleTextSizeConfiguration {
        val modules = AppModule.entries.filter { it != AppModule.ALL }
        return ModuleTextSizeConfiguration(
            modules.associateWith { module -> sizes[module] ?: ModuleTextSize.STANDARD }
        )
    }
}

internal class ModuleTextSizeStore(private val preferences: SharedPreferences) {
    fun load(): ModuleTextSizeConfiguration {
        val values = AppModule.entries
            .filter { it != AppModule.ALL }
            .associateWith { module ->
                preferences.getString(keyFor(module), null)
                    ?.let { raw -> runCatching { ModuleTextSize.valueOf(raw) }.getOrNull() }
                    ?: ModuleTextSize.STANDARD
            }
        return ModuleTextSizeConfiguration(values)
    }

    fun save(configuration: ModuleTextSizeConfiguration) {
        val safe = configuration.normalized()
        val editor = preferences.edit()
        safe.sizes.forEach { (module, size) -> editor.putString(keyFor(module), size.name) }
        check(editor.commit()) { "Не удалось сохранить размеры шрифта модулей" }
    }

    private fun keyFor(module: AppModule) = "module_text_size_${module.name}"
}

/**
 * Scales SP-based text only. DP geometry, icons and card dimensions remain untouched.
 * The system font scale is preserved and the module preference is applied on top.
 */
@Composable
internal fun ModuleTextScaleProvider(
    module: AppModule,
    configuration: ModuleTextSizeConfiguration,
    content: @Composable () -> Unit
) {
    val baseDensity = LocalAppBaseDensity.current
    val scale = configuration.sizeFor(module).scale
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale * scale
        ),
        content = content
    )
}

internal fun moduleForRecordType(type: RecordType): AppModule =
    AppModule.entries.firstOrNull { it.recordType == type } ?: AppModule.NOTES
