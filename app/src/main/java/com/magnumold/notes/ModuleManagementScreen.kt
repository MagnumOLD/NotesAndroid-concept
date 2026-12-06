package com.magnumold.notes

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
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = CardDimensions.contentHeight)
                            .padding(
                                horizontal = AppSpacing.screenHorizontal,
                                vertical = AppLayoutContract.mainCardVerticalInset
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                module.title,
                                style = AppTypography.cardPreviewStyle()
                            )
                            Text(
                                module.subtitle,
                                style = AppTypography.cardDescriptionStyle(),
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
                HorizontalDivider(
                    color = LocalAppColors.current.divider,
                    thickness = CardDimensions.dividerThickness
                )
            }
        }
    }
}
