package com.magnumold.notes

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val LocalAppChromeSettings = staticCompositionLocalOf { AppChromeSettings() }
internal val LocalUnifiedCardTypographySettings = staticCompositionLocalOf { AppCardTypographySettings() }

/**
 * Canonical layout contract derived from the approved NotesHome screen.
 *
 * Keep these values as the single source of truth for shared geometry.
 * Screen-specific components may expose semantic aliases, but must not
 * redefine the underlying measurements independently.
 *
 * NotesHome intentionally remains unchanged while this contract is introduced:
 * its current literal dimensions match these values exactly.
 */
internal object AppLayoutContract {
    // Base spacing scale.
    val space2xs = 4.dp
    val spaceXs = 8.dp
    val spaceSm = 12.dp
    val spaceMd = 16.dp
    val spaceLg = 20.dp
    val spaceXl = 24.dp
    val space2xl = 32.dp

    // Main page guides and toolbar geometry.
    val pageHorizontalInset = spaceLg
    val pageVerticalInset = spaceMd
    val toolbarLeadingInset = pageHorizontalInset
    val toolbarActionInset = spaceLg
    val toolbarHeight = 64.dp

    // Main list geometry from the approved NotesHome layout.
    // Shared standard height for every Secondary Bar.
    val secondaryBarHeight = 48.dp
    // Shared compact row height for collection navigation and section headers.
    val compactSectionRowHeight = secondaryBarHeight
    val collectionRowHeight = compactSectionRowHeight
    val timeTrackingHeaderRowHeight = compactSectionRowHeight
    val mainCardMinHeight = 62.dp
    val mainCardHorizontalInset = spaceLg
    val mainCardVerticalInset = spaceLg
    val mainCardTextSize = 16.sp
    val pageTitleSize = 18.sp
    val collectionLabelSize = 14.sp

    // Typography roles shared by all features.
    val editorTitleSize = 18.sp
    val sectionHeadingSize = 17.sp
    val bodyTextSize = 16.sp
    val cardPreviewLineHeight = 22.sp
    val helperTextSize = 13.sp
    val helperLineHeight = 18.sp
    val cardDescriptionTextSize = 14.sp
    val cardDescriptionLineHeight = 20.sp
    val screenDescriptionTextSize = 14.sp
    val screenDescriptionLineHeight = 20.sp
    val bodyLineHeight = 24.sp
    val sectionLabelSize = collectionLabelSize
    val sectionLabelLineHeight = 24.sp
    val metadataTextSize = 12.sp
    val metadataLineHeight = 18.sp
    // Compact creation-date label is intentionally smaller to fit the card side rail.
    val cardMetadataTextSize = 9.sp
    val cardMetadataLineHeight = 12.sp

    // Semantic editor geometry.
    val editorTitleMinHeight = 48.dp
    val editorDescriptionMinHeight = 72.dp
    val editorBodyMinHeight = 160.dp

    // Shared row geometry; gaps remain role-specific.
    val controlTouchTarget = 40.dp
    val statusGlyphSlot = 22.dp
    val taskStatusToTextGap = 9.dp
    val taskTextToHandleGap = 22.dp
    val purchaseTextToCheckboxGap = 12.dp
    val purchaseCheckboxToHandleGap = 14.dp
    val nestedRowVerticalInset = spaceMd
    // Nested rows retain their existing 72.dp minimum independently of primary cards.
    val nestedRowMinHeight = 72.dp
    val nestedRowContentMinHeight = nestedRowMinHeight - nestedRowVerticalInset * 2f

    // Main-card geometry.
    val mainCardDividerThickness = 1.dp
    val mainCardHeaderFirstLineHeight = 22.dp
    val cardIconSlotStartInset = spaceMd
    val cardIconSlotWidth = 12.dp
    val cardIconSlotHeight = 24.dp
    val nestedGroupMinHeight = nestedRowMinHeight

    // Primary add control geometry.
    val primaryAddButtonDiameter = 56.dp
    val primaryAddButtonVerticalOffset = (-65).dp
}

/** Shared geometry for every primary circular add button. */
internal object PrimaryAddButtonDimensions {
    val diameter = AppLayoutContract.primaryAddButtonDiameter
    val verticalOffset = AppLayoutContract.primaryAddButtonVerticalOffset
}

/**
 * Compatibility names for existing screens.
 * New layout code should prefer AppLayoutContract or semantic dimensions below.
 */
internal object AppSpacing {
    val xxs = AppLayoutContract.space2xs
    val xs = AppLayoutContract.spaceXs
    val sm = AppLayoutContract.spaceSm
    val md = AppLayoutContract.spaceMd
    val lg = AppLayoutContract.spaceLg
    val xl = AppLayoutContract.spaceXl
    val xxl = AppLayoutContract.space2xl

    val screenHorizontal = AppLayoutContract.pageHorizontalInset
    val screenVertical = AppLayoutContract.pageVerticalInset
    val toolbarControlInset = AppLayoutContract.toolbarActionInset
    // Material3 ListItem has a 16.dp default content inset; 4.dp outside
    // aligns its visible content with the app's 20.dp page guide.
    val settingsListItemOuterInset = xxs
}

/**
 * App-wide typography tokens. Screen-specific hierarchy may differ, but the
 * underlying sizes and line heights are defined here rather than duplicated.
 */
internal object AppTypography {
    val screenTitle = AppLayoutContract.pageTitleSize
    val editorTitle = AppLayoutContract.editorTitleSize
    val sectionHeading = AppLayoutContract.sectionHeadingSize
    val body = AppLayoutContract.bodyTextSize
    val cardPreview = AppLayoutContract.mainCardTextSize
    val cardPreviewLineHeight = AppLayoutContract.cardPreviewLineHeight
    val helper = AppLayoutContract.helperTextSize
    val helperLineHeight = AppLayoutContract.helperLineHeight
    val bodyLineHeight = AppLayoutContract.bodyLineHeight
    val sectionLabel = AppLayoutContract.sectionLabelSize
    val sectionLabelLineHeight = AppLayoutContract.sectionLabelLineHeight
    val metadata = AppLayoutContract.metadataTextSize
    val metadataLineHeight = AppLayoutContract.metadataLineHeight
    val cardMetadata = AppLayoutContract.cardMetadataTextSize
    val cardMetadataLineHeight = AppLayoutContract.cardMetadataLineHeight

    // Semantic text styles are aliases of the app-wide Material typography.
    // This keeps screen code from rebuilding equivalent TextStyle values.
    @Composable
    fun screenTitleStyle(): TextStyle {
        val size = (AppLayoutContract.pageTitleSize.value + LocalAppChromeSettings.current.topBarFontOffsetSp).sp
        return MaterialTheme.typography.titleLarge.copy(fontSize = size, lineHeight = LocalAppChromeSettings.current.topBarLineHeightSp.sp)
    }

    @Composable
    fun editorTitleStyle(): TextStyle = MaterialTheme.typography.titleLarge

    @Composable
    fun sectionHeadingStyle(): TextStyle =
        (LocalModuleTextMetrics.current?.style(ModuleTextRole.SECTION_HEADING, MaterialTheme.typography.bodyLarge)
            ?: MaterialTheme.typography.bodyLarge.copy(fontSize = sectionHeading, lineHeight = 24.sp))
            .copy(fontWeight = FontWeight.Medium)

    @Composable
    fun bodyStyle(): TextStyle = MaterialTheme.typography.bodyLarge

    @Composable
    fun cardPreviewStyle(): TextStyle =
        LocalModuleTextMetrics.current?.style(ModuleTextRole.CARD_PRIMARY, MaterialTheme.typography.bodyLarge)
            ?: MaterialTheme.typography.bodyLarge.copy(lineHeight = cardPreviewLineHeight)

    /**
     * Fixed style for the seven primary text elements in record cards.
     * Intentionally independent from per-module scaling and CARD_PRIMARY.
     */
    @Composable
    fun unifiedCardTitleStyle(): TextStyle = AppMaterialTypography.bodyLarge.copy(
        fontSize = LocalUnifiedCardTypographySettings.current.primaryFontSizeSp.sp,
        lineHeight = LocalUnifiedCardTypographySettings.current.primaryLineHeightSp.sp,
        fontWeight = FontWeight.Normal
    )

    /**
     * Fixed style for approved secondary text inside selected record cards.
     * Intentionally independent from per-module scaling and CARD_SECONDARY.
     */
    @Composable
    fun unifiedCardSecondaryStyle(): TextStyle = AppMaterialTypography.bodyMedium.copy(
        fontSize = LocalUnifiedCardTypographySettings.current.secondaryFontSizeSp.sp,
        lineHeight = LocalUnifiedCardTypographySettings.current.secondaryLineHeightSp.sp,
        fontWeight = FontWeight.Normal
    )

    @Composable
    fun sectionLabelStyle(): TextStyle =
        LocalModuleTextMetrics.current?.style(ModuleTextRole.SECTION_LABEL, MaterialTheme.typography.labelLarge)
            ?: MaterialTheme.typography.bodyLarge.copy(fontSize = sectionLabel, lineHeight = sectionLabelLineHeight)

    @Composable
    fun sectionLabelEmphasisStyle(): TextStyle = sectionLabelStyle().copy(fontWeight = FontWeight.Medium)

    /**
     * Collection and timeline navigation labels intentionally ignore per-module
     * text scaling so every Secondary Bar uses the same app-wide typography.
     */
    @Composable
    fun collectionLabelStyle(selected: Boolean): TextStyle =
        MaterialTheme.typography.bodyLarge.copy(
            fontSize = (sectionLabel.value + LocalAppChromeSettings.current.secondaryBarFontOffsetSp).sp,
            lineHeight = LocalAppChromeSettings.current.secondaryBarLineHeightSp.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )

    @Composable
    fun secondaryStyle(): TextStyle = MaterialTheme.typography.bodyMedium

    @Composable
    fun helperStyle(): TextStyle = MaterialTheme.typography.bodySmall

    @Composable
    fun cardDescriptionStyle(): TextStyle = secondaryStyle()

    @Composable
    fun screenDescriptionStyle(): TextStyle = secondaryStyle()

    @Composable
    fun cardSecondaryStyle(): TextStyle =
        LocalModuleTextMetrics.current?.style(ModuleTextRole.CARD_SECONDARY, MaterialTheme.typography.bodySmall)
            ?: MaterialTheme.typography.bodySmall

    @Composable
    fun emphasisBodyStyle(): TextStyle = bodyStyle().copy(fontWeight = FontWeight.Medium)

    @Composable
    fun compactBodyStyle(): TextStyle = MaterialTheme.typography.bodyMedium

    @Composable
    fun emphasisCompactBodyStyle(): TextStyle = compactBodyStyle().copy(fontWeight = FontWeight.Medium)

    @Composable
    fun smallBodyStyle(): TextStyle = MaterialTheme.typography.bodySmall

    @Composable
    fun compactTitleStyle(): TextStyle = MaterialTheme.typography.titleSmall

    @Composable
    fun smallLabelStyle(): TextStyle = MaterialTheme.typography.labelSmall

    @Composable
    fun metadataStyle(): TextStyle =
        LocalModuleTextMetrics.current?.style(ModuleTextRole.METADATA, MaterialTheme.typography.bodySmall)
            ?: MaterialTheme.typography.bodySmall.copy(fontSize = metadata, lineHeight = metadataLineHeight)

    @Composable
    fun cardMetadataStyle(): TextStyle =
        LocalModuleTextMetrics.current?.style(ModuleTextRole.CARD_METADATA, MaterialTheme.typography.bodySmall)
            ?: MaterialTheme.typography.bodySmall.copy(fontSize = cardMetadata, lineHeight = cardMetadataLineHeight)
}

/** Semantic dimensions for the common page and list structures. */
internal object AppPageLayout {
    // Keep editor list rhythm identical in normal and multi-selection states.
    val editorListItemSpacing = AppSpacing.xxs
    val editorListContentPadding = PaddingValues(
        top = AppSpacing.sm,
        bottom = AppSpacing.lg
    )
    val standardListContentPadding = PaddingValues(vertical = AppSpacing.xs)
    val toolbarHeight = AppLayoutContract.toolbarHeight
}

/** Semantic minimum sizes used inside record editors; visual values stay unchanged. */
internal object AppEditorDimensions {
    val taskTitleMinHeight = AppLayoutContract.editorTitleMinHeight
    val descriptionMinHeight = AppLayoutContract.editorDescriptionMinHeight
    val bodyMinHeight = AppLayoutContract.editorBodyMinHeight
}

internal object AppCollectionRowDimensions {
    val height = AppLayoutContract.collectionRowHeight
}

internal object AppSecondaryBarDimensions {
    val height = AppLayoutContract.secondaryBarHeight
}

/** Shared row geometry; leading/trailing controls may differ by row semantics. */
internal object AppRowDimensions {
    val statusGlyphSlot = AppLayoutContract.statusGlyphSlot
    val controlTouchTarget = AppLayoutContract.controlTouchTarget
    val taskStatusToTextGap = AppLayoutContract.taskStatusToTextGap
    val taskTextToHandleGap = AppLayoutContract.taskTextToHandleGap
    val purchaseTextToCheckboxGap = AppLayoutContract.purchaseTextToCheckboxGap
    val purchaseCheckboxTouchTarget = AppLayoutContract.controlTouchTarget
    val purchaseCheckboxToHandleGap = AppLayoutContract.purchaseCheckboxToHandleGap
}

@Composable
internal fun AppToolbarSurface(
    backgroundColor: Color,
    startInset: Dp = AppLayoutContract.toolbarLeadingInset,
    endInset: Dp = AppLayoutContract.toolbarActionInset,
    content: @Composable RowScope.() -> Unit
) {
    CompositionLocalProvider(
        LocalDensity provides LocalAppBaseDensity.current,
        LocalModuleTextMetrics provides null
    ) {
        MaterialTheme(typography = AppMaterialTypography) {
            Surface(
                color = backgroundColor,
                contentColor = noteTextColor(backgroundColor)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .height((AppLayoutContract.toolbarHeight.value + LocalAppChromeSettings.current.topBarHeightOffsetDp).dp)
                        .padding(start = startInset, end = endInset),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
        }
    }
}

/**
 * A reusable strip directly below the Top Bar. Every instance shares the same
 * default geometry and surface treatment while keeping its own content.
 */
@Composable
internal fun AppSecondaryBar(
    modifier: Modifier = Modifier,
    height: Dp = AppSecondaryBarDimensions.height,
    backgroundColor: Color = LocalAppColors.current.background,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        color = backgroundColor,
        contentColor = noteTextColor(backgroundColor)
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.fillMaxWidth().height(height + LocalAppChromeSettings.current.secondaryBarHeightOffsetDp.dp)
        ) {
            content()
        }
    }
}

/**
 * Shared page frame. Feature screens provide content and actions; this layer
 * owns the common Scaffold contract without taking ownership of feature state.
 */
@Composable
internal fun AppPageScaffold(
    modifier: Modifier = Modifier,
    containerColor: Color,
    topBar: @Composable () -> Unit = {},
    secondaryBars: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        modifier = modifier,
        containerColor = containerColor,
        topBar = {
            Column {
                topBar()
                secondaryBars()
            }
        },
        bottomBar = bottomBar,
        floatingActionButton = floatingActionButton,
        content = content
    )
}

/**
 * Shared top-bar surface and Material3 behavior for page-level headers.
 * Feature-specific title fields and actions remain supplied through slots.
 */
@Composable
internal fun AppPageTopBar(
    backgroundColor: Color,
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    navigationIcon: @Composable () -> Unit = {}
) {
    AppToolbarSurface(backgroundColor = backgroundColor) {
        navigationIcon()
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            title()
        }
        actions()
    }
}

@Composable
internal fun AppEditorTopBar(
    title: String,
    backgroundColor: Color,
    actions: @Composable RowScope.() -> Unit
) {
    AppPageTopBar(
        backgroundColor = backgroundColor,
        title = {
            Text(
                title,
                style = AppTypography.screenTitleStyle()
            )
        },
        actions = actions
    )
}

internal fun Modifier.appPageHorizontalInsets(): Modifier =
    padding(horizontal = AppSpacing.screenHorizontal)

internal fun Modifier.appPageVerticalInsets(): Modifier =
    padding(vertical = AppSpacing.screenVertical)

internal fun Modifier.appPageContentInsets(): Modifier =
    padding(
        horizontal = AppSpacing.screenHorizontal,
        vertical = AppSpacing.screenVertical
    )

/**
 * Shared main-list card dimensions.
 * contentHeight is a minimum; long first lines can increase the measured row height.
 */
internal object CardDimensions {
    val contentHeight = AppLayoutContract.mainCardMinHeight
    val horizontalInset = AppLayoutContract.mainCardHorizontalInset
    val verticalInset = AppLayoutContract.mainCardVerticalInset
    val dividerThickness = AppLayoutContract.mainCardDividerThickness
    val rowHeight = contentHeight + dividerThickness

    // Align the visible icon slot with the first title line.
    // Keep a 40dp touch target centered on the icon's visual center.
    val headerFirstLineHeight = AppLayoutContract.mainCardHeaderFirstLineHeight
    val handleTouchTargetSize = AppLayoutContract.controlTouchTarget
    val handleHitTargetTopOffset =
        AppLayoutContract.mainCardVerticalInset + (headerFirstLineHeight - handleTouchTargetSize) / 2f
    // Keep the 40dp hit target centered on the handle, whose right edge now
    // aligns directly with the card metadata/date guide.
    val handleVisualWidth = AppLayoutContract.cardIconSlotWidth
    val handleVisualHeight = AppLayoutContract.cardIconSlotHeight
    val iconSlotStartInset = AppLayoutContract.cardIconSlotStartInset
    val handleDrawingSize = 24.dp
    val handleHitTargetRightInset =
        horizontalInset - (handleTouchTargetSize - handleVisualWidth) / 2f
    // The side rail shares the drag target's visual center while keeping its
    // controls compact and reserving only the width needed by the rail.
    val sideRailWidth = 32.dp
    val sideRailControlSize = 28.dp
    val sideRailTopInset =
        handleHitTargetTopOffset + (handleTouchTargetSize - sideRailControlSize) / 2f
    // Modules use a taller measured title line box than the 22dp main-card header contract.
    // Keep both the visible handle and its 40dp hit target centered on that line.
    val moduleHandleVerticalAdjustment = 10.5.dp
    val moduleHandleHitTargetTopOffset = handleHitTargetTopOffset + moduleHandleVerticalAdjustment
    val moduleSideRailTopInset = sideRailTopInset + moduleHandleVerticalAdjustment
    val sideRailEndInset =
        handleHitTargetRightInset + (handleTouchTargetSize - sideRailWidth) / 2f
    val sideRailReservedWidth = sideRailWidth + sideRailEndInset
    // A 12dp-wide visual slot only; the parent card row owns the shared 20dp trailing inset.
    // The 40dp drag target is independently hit-tested by cardReorderGesture.
    val reorderableIconSlotWidth = iconSlotStartInset + handleVisualWidth
    // Kept for the independent quick-action controls that still use a 48dp side column.
    val reorderableRailWidth = handleTouchTargetSize + 8.dp
    // The nested hit target is centered on the same visible glyph at the row's right edge.
    val nestedHandleHitTargetRightOverhang =
        (handleTouchTargetSize - handleVisualWidth) / 2f
    val nestedRowVerticalInset = AppLayoutContract.nestedRowVerticalInset
    val nestedRowContentMinHeight = AppLayoutContract.nestedRowContentMinHeight
    val nestedRowMinHeight = AppLayoutContract.nestedRowMinHeight
    val nestedGroupMinHeight = AppLayoutContract.nestedGroupMinHeight
}

internal fun formatNoteCreationDate(timestamp: Long): String {
    val locale = java.util.Locale("ru")
    val date = java.util.Date(timestamp)
    val target = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
    val today = java.util.Calendar.getInstance()
    val sameDay = target.get(java.util.Calendar.YEAR) == today.get(java.util.Calendar.YEAR) &&
        target.get(java.util.Calendar.DAY_OF_YEAR) == today.get(java.util.Calendar.DAY_OF_YEAR)
    if (sameDay) return "Сегодня"

    val yesterday = (today.clone() as java.util.Calendar).apply {
        add(java.util.Calendar.DAY_OF_YEAR, -1)
    }
    val isYesterday = target.get(java.util.Calendar.YEAR) == yesterday.get(java.util.Calendar.YEAR) &&
        target.get(java.util.Calendar.DAY_OF_YEAR) == yesterday.get(java.util.Calendar.DAY_OF_YEAR)
    if (isYesterday) return "Вчера"

    val pattern = if (target.get(java.util.Calendar.YEAR) == today.get(java.util.Calendar.YEAR)) {
        "EEE. dd.MM"
    } else {
        "EEE. dd.MM.yyyy"
    }
    return java.text.SimpleDateFormat(pattern, locale).format(date)
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
}
