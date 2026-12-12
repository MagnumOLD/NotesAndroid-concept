package com.magnumold.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
internal fun ModuleManagementScreen(
    configuration: ModuleConfiguration,
    onConfigurationChange: (ModuleConfiguration) -> Unit,
    themeColors: CustomThemeColors
) {
    val orderedModules = configuration.normalized().order

    AppPageScaffold(
        containerColor = LocalAppColors.current.background,
        topBar = {
            AppPageTopBar(
                backgroundColor = themeColors.topBar,
                title = { Text("Управление модулями", style = AppTypography.screenTitleStyle()) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(
                top = AppSpacing.md,
                bottom = AppSpacing.lg
            )
        ) {
            item(key = "module_management_description") {
                Text(
                    "Выберите, какие модули должны быть доступны. Отключение не удаляет созданные записи.",
                    style = AppTypography.screenDescriptionStyle(),
                    color = LocalAppColors.current.secondaryText,
                    modifier = Modifier.padding(
                        start = AppSpacing.screenHorizontal,
                        end = AppSpacing.screenHorizontal,
                        bottom = AppSpacing.md
                    )
                )
            }
            items(orderedModules, key = { it.name }) { module ->
                val enabled = module in configuration.enabled
                RecordCardSurface(
                    background = LocalAppColors.current.background
                ) {
                    RecordCardLayout(minHeight = CardDimensions.contentHeight) {
                        RecordCardContentSlot(
                            startInset = CardDimensions.horizontalInset,
                            endInset = CardDimensions.horizontalInset,
                            topInset = CardDimensions.verticalInset,
                            bottomInset = CardDimensions.verticalInset,
                            modifier = Modifier.testTag("module-management-card-${module.name}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        module.title,
                                        style = AppTypography.unifiedCardTitleStyle()
                                    )
                                    Text(
                                        module.subtitle,
                                        style = AppTypography.unifiedCardSecondaryStyle(),
                                        color = LocalAppColors.current.secondaryText,
                                        modifier = Modifier.padding(top = AppSpacing.xs)
                                    )
                                }
                                Switch(
                                    modifier = Modifier.testTag("module-switch-${module.name}"),
                                    checked = enabled,
                                    onCheckedChange = { checked ->
                                        onConfigurationChange(
                                            configuration.copy(
                                                enabled = if (checked) configuration.enabled + module
                                                else configuration.enabled - module
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
