package com.magnumold.notes

import android.content.SharedPreferences

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

internal enum class ModuleTextSize(val label: String) {
    SMALL("Мелкий"),
    STANDARD("Стандартный"),
    LARGE("Крупный")
}

/** Text roles exposed in the per-module base-size editor. Defaults preserve the current UI. */
internal enum class ModuleTextRole(
    val title: String,
    val defaultSp: Float,
    val minSp: Float,
    val maxSp: Float,
    val smallDelta: Float,
    val largeDelta: Float,
    val defaultLineHeightSp: Float
) {
    CARD_PRIMARY("Основной текст карточек", 16f, 10f, 28f, 1f, 2f, 22f),
    BODY("Основной текст", 16f, 10f, 28f, 1f, 2f, 24f),
    SECTION_HEADING("Заголовки разделов", 17f, 11f, 30f, 1f, 2f, 24f),
    EDITOR_TITLE("Заголовки содержимого", 18f, 12f, 32f, 1f, 2f, 24f),
    SECONDARY("Вторичный текст", 14f, 9f, 24f, 1f, 2f, 20f),
    SECTION_LABEL("Подписи полей и разделов", 14f, 9f, 24f, 1f, 2f, 24f),
    HELPER("Пояснения и подсказки", 13f, 8f, 22f, 0.5f, 1.5f, 18f),
    CARD_SECONDARY("Дополнительный текст карточек", 13f, 8f, 22f, 0.5f, 1.5f, 18f),
    METADATA("Мелкие подписи", 12f, 8f, 20f, 0.5f, 1f, 18f),
    CARD_METADATA("Метаинформация карточек", 9f, 7f, 16f, 0.5f, 1f, 12f),
    TITLE_MEDIUM("Заголовки компактных элементов", 16f, 10f, 28f, 1f, 2f, 22f),
    LABEL_SMALL("Компактные подписи", 12f, 8f, 20f, 0.5f, 1f, 16f),
    HEADLINE("Крупные заголовки", 18f, 12f, 32f, 1f, 2f, 24f),
    HEADLINE_MEDIUM("Выделенные значения", 20f, 12f, 36f, 1f, 2f, 26f),
    DISPLAY("Крупные значения и таймеры", 32f, 18f, 48f, 2f, 4f, 40f);

    val previewText: String
        get() = when (this) {
            CARD_PRIMARY -> "Текст заметки или записи"
            BODY -> "Основной текст записи"
            SECTION_HEADING -> "Заголовок раздела"
            EDITOR_TITLE -> "Название записи"
            SECONDARY -> "Дополнительная информация"
            SECTION_LABEL -> "Название поля"
            HELPER -> "Подсказка к полю"
            CARD_SECONDARY -> "Детали записи"
            METADATA -> "Дата и статус"
            CARD_METADATA -> "Создано сегодня"
            TITLE_MEDIUM -> "Итого"
            LABEL_SMALL -> "Короткая подпись"
            HEADLINE -> "20 кг · 3 × 8"
            HEADLINE_MEDIUM -> "15 минут"
            DISPLAY -> "05:30"
        }
}

/**
 * Only expose text roles that have a real consumer in the selected module.
 *
 * The remaining enum values are retained for persisted settings/backward
 * compatibility, but are intentionally not offered as sliders where they
 * cannot affect visible module content.
 */
internal fun moduleTextRoles(module: AppModule): List<ModuleTextRole> = when (module) {
    AppModule.ALL -> emptyList()
    AppModule.NOTES -> listOf(
        ModuleTextRole.CARD_PRIMARY,
        ModuleTextRole.CARD_SECONDARY,
        ModuleTextRole.BODY,
        ModuleTextRole.EDITOR_TITLE,
        ModuleTextRole.SECONDARY,
        ModuleTextRole.SECTION_LABEL,
        ModuleTextRole.HELPER
    )
    AppModule.TASKS -> listOf(
        ModuleTextRole.CARD_PRIMARY,
        ModuleTextRole.CARD_SECONDARY,
        ModuleTextRole.BODY,
        ModuleTextRole.EDITOR_TITLE,
        ModuleTextRole.SECONDARY,
        ModuleTextRole.SECTION_LABEL,
        ModuleTextRole.HELPER,
        ModuleTextRole.LABEL_SMALL
    )
    AppModule.TIMERS -> listOf(
        ModuleTextRole.CARD_PRIMARY,
        ModuleTextRole.CARD_SECONDARY,
        ModuleTextRole.BODY,
        ModuleTextRole.SECTION_HEADING,
        ModuleTextRole.SECONDARY,
        ModuleTextRole.HELPER,
        ModuleTextRole.TITLE_MEDIUM,
        ModuleTextRole.HEADLINE_MEDIUM,
        ModuleTextRole.DISPLAY
    )
    AppModule.NUTRITION -> listOf(
        ModuleTextRole.CARD_PRIMARY,
        ModuleTextRole.CARD_SECONDARY,
        ModuleTextRole.BODY,
        ModuleTextRole.SECTION_HEADING,
        ModuleTextRole.EDITOR_TITLE,
        ModuleTextRole.SECONDARY,
        ModuleTextRole.HELPER,
        ModuleTextRole.LABEL_SMALL
    )
    AppModule.WORKOUTS -> listOf(
        ModuleTextRole.CARD_PRIMARY,
        ModuleTextRole.CARD_SECONDARY,
        ModuleTextRole.BODY,
        ModuleTextRole.SECONDARY,
        ModuleTextRole.HELPER,
        ModuleTextRole.TITLE_MEDIUM,
        ModuleTextRole.HEADLINE
    )
    AppModule.PURCHASES -> listOf(
        ModuleTextRole.CARD_PRIMARY,
        ModuleTextRole.CARD_SECONDARY,
        ModuleTextRole.BODY,
        ModuleTextRole.SECONDARY,
        ModuleTextRole.HELPER,
        ModuleTextRole.TITLE_MEDIUM,
        ModuleTextRole.HEADLINE
    )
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

internal data class ModuleTextBaseConfiguration(
    val values: Map<AppModule, Map<ModuleTextRole, Float>> =
        AppModule.entries.filter { it != AppModule.ALL }.associateWith {
            ModuleTextRole.entries.associateWith(ModuleTextRole::defaultSp)
        }
) {
    fun baseSize(module: AppModule, role: ModuleTextRole): Float =
        values[module]?.get(role)?.takeIf { it.isFinite() }?.coerceIn(role.minSp, role.maxSp)
            ?: role.defaultSp

    fun effectiveSize(module: AppModule, role: ModuleTextRole, mode: ModuleTextSize): Float {
        val base = baseSize(module, role)
        val adjusted = when (mode) {
            ModuleTextSize.STANDARD -> base
            ModuleTextSize.SMALL -> base - role.smallDelta
            ModuleTextSize.LARGE -> base + role.largeDelta
        }
        return adjusted.coerceIn(role.minSp, role.maxSp)
    }

    fun withBaseSize(module: AppModule, role: ModuleTextRole, value: Float): ModuleTextBaseConfiguration {
        require(module != AppModule.ALL)
        val safeValue = value.coerceIn(role.minSp, role.maxSp)
        val moduleValues = ModuleTextRole.entries.associateWith { current ->
            if (current == role) safeValue else baseSize(module, current)
        }
        return copy(values = normalized().values + (module to moduleValues))
    }

    fun resetRole(module: AppModule, role: ModuleTextRole): ModuleTextBaseConfiguration =
        withBaseSize(module, role, role.defaultSp)

    fun resetModule(module: AppModule): ModuleTextBaseConfiguration {
        require(module != AppModule.ALL)
        return copy(values = normalized().values + (
            module to ModuleTextRole.entries.associateWith(ModuleTextRole::defaultSp)
        ))
    }

    fun normalized(): ModuleTextBaseConfiguration {
        val modules = AppModule.entries.filter { it != AppModule.ALL }
        return ModuleTextBaseConfiguration(
            modules.associateWith { module ->
                ModuleTextRole.entries.associateWith { role ->
                    values[module]?.get(role)?.takeIf { it.isFinite() }?.coerceIn(role.minSp, role.maxSp)
                        ?: role.defaultSp
                }
            }
        )
    }
}

internal class ModuleTextSizeStore(private val preferences: SharedPreferences) {
    fun load(): ModuleTextSizeConfiguration {
        val values = AppModule.entries.filter { it != AppModule.ALL }.associateWith { module ->
            preferences.getString(keyFor(module), null)
                ?.let { raw -> runCatching { ModuleTextSize.valueOf(raw) }.getOrNull() }
                ?: ModuleTextSize.STANDARD
        }
        return ModuleTextSizeConfiguration(values)
    }

    fun save(configuration: ModuleTextSizeConfiguration) {
        val editor = preferences.edit()
        configuration.normalized().sizes.forEach { (module, size) ->
            editor.putString(keyFor(module), size.name)
        }
        check(editor.commit()) { "Не удалось сохранить размеры шрифта модулей" }
    }

    private fun keyFor(module: AppModule) = "module_text_size_${module.name}"
}

internal class ModuleTextBaseSizeStore(private val preferences: SharedPreferences) {
    fun load(): ModuleTextBaseConfiguration {
        val values = AppModule.entries.filter { it != AppModule.ALL }.associateWith { module ->
            ModuleTextRole.entries.associateWith { role ->
                preferences.getString(keyFor(module, role), null)?.toFloatOrNull()
                    ?.takeIf { it.isFinite() }?.coerceIn(role.minSp, role.maxSp) ?: role.defaultSp
            }
        }
        return ModuleTextBaseConfiguration(values)
    }

    fun save(configuration: ModuleTextBaseConfiguration) {
        val editor = preferences.edit()
        configuration.normalized().values.forEach { (module, roleValues) ->
            roleValues.forEach { (role, value) -> editor.putString(keyFor(module, role), value.toString()) }
        }
        check(editor.commit()) { "Не удалось сохранить базовые размеры текста" }
    }

    /** Persist only changed roles; continuous slider dragging never blocks on disk I/O. */
    fun saveFromUi(previous: ModuleTextBaseConfiguration, configuration: ModuleTextBaseConfiguration) {
        val before = previous.normalized()
        val after = configuration.normalized()
        val editor = preferences.edit()
        var changed = false
        after.values.forEach { (module, roleValues) ->
            roleValues.forEach { (role, value) ->
                if (before.baseSize(module, role) != value) {
                    editor.putString(keyFor(module, role), value.toString())
                    changed = true
                }
            }
        }
        if (changed) editor.apply()
    }

    private fun keyFor(module: AppModule, role: ModuleTextRole) =
        "module_text_base_${module.name}_${role.name}"
}

internal data class ModuleTextMetrics(
    val module: AppModule,
    val mode: ModuleTextSize,
    val bases: ModuleTextBaseConfiguration
) {
    fun size(role: ModuleTextRole) = bases.effectiveSize(module, role, mode).sp
    fun style(role: ModuleTextRole, baseStyle: TextStyle = TextStyle.Default): TextStyle {
        val size = bases.effectiveSize(module, role, mode)
        val lineHeight = role.defaultLineHeightSp * (size / role.defaultSp)
        return baseStyle.merge(TextStyle(fontSize = size.sp, lineHeight = lineHeight.sp))
    }
}

internal val LocalModuleTextMetrics = staticCompositionLocalOf<ModuleTextMetrics?> { null }

@Composable
internal fun ModuleTextScaleProvider(
    module: AppModule,
    configuration: ModuleTextSizeConfiguration,
    baseConfiguration: ModuleTextBaseConfiguration = ModuleTextBaseConfiguration(),
    content: @Composable () -> Unit
) {
    val metrics = ModuleTextMetrics(module, configuration.sizeFor(module), baseConfiguration)
    val typography = MaterialTheme.typography
    val updatedTypography = typography.copy(
        displayLarge = typography.displayLarge.merge(metrics.style(ModuleTextRole.DISPLAY)),
        headlineSmall = typography.headlineSmall.merge(metrics.style(ModuleTextRole.HEADLINE)),
        headlineMedium = typography.headlineMedium.merge(metrics.style(ModuleTextRole.HEADLINE_MEDIUM)),
        titleLarge = typography.titleLarge.merge(metrics.style(ModuleTextRole.EDITOR_TITLE)),
        titleMedium = typography.titleMedium.merge(metrics.style(ModuleTextRole.TITLE_MEDIUM)),
        titleSmall = typography.titleSmall.merge(metrics.style(ModuleTextRole.SECONDARY)),
        bodyLarge = typography.bodyLarge.merge(metrics.style(ModuleTextRole.BODY)),
        bodyMedium = typography.bodyMedium.merge(metrics.style(ModuleTextRole.SECONDARY)),
        bodySmall = typography.bodySmall.merge(metrics.style(ModuleTextRole.HELPER)),
        labelLarge = typography.labelLarge.merge(metrics.style(ModuleTextRole.SECONDARY)),
        labelMedium = typography.labelMedium.merge(metrics.style(ModuleTextRole.HELPER)),
        labelSmall = typography.labelSmall.merge(metrics.style(ModuleTextRole.LABEL_SMALL))
    )
    CompositionLocalProvider(LocalModuleTextMetrics provides metrics) {
        MaterialTheme(typography = updatedTypography, content = content)
    }
}

internal fun moduleForRecordType(type: RecordType): AppModule =
    AppModule.entries.firstOrNull { it.recordType == type } ?: AppModule.NOTES
