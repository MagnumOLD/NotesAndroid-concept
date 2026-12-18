package com.magnumold.notes

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal data class AppFloatingActionItem(
    val containerColor: Color,
    val panelContainerColor: Color = containerColor,
    val contentDescription: String,
    val onClick: () -> Unit,
    val content: @Composable BoxScope.() -> Unit
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppFloatingActions(
    actions: List<AppFloatingActionItem>,
    layout: HomeButtonLayout = HomeButtonLayout.SEPARATE,
    modifier: Modifier = Modifier
) {
    if (actions.isEmpty()) return

    var faded by rememberSaveable { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (faded) 0.12f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "floatingActionsAlpha"
    )
    val sharedModifier = modifier
        .offset(y = PrimaryAddButtonDimensions.verticalOffset)
        .graphicsLayer { this.alpha = alpha }

    if (actions.size == 1) {
        FloatingActionCircle(
            action = actions.first(),
            diameter = PrimaryAddButtonDimensions.diameter,
            elevation = 6.dp,
            onLongPress = { faded = !faded },
            modifier = sharedModifier
        )
    } else if (layout == HomeButtonLayout.VERTICAL_PANEL) {
        Column(
            modifier = sharedModifier
                .width(56.dp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(LocalAppColors.current.surfaceVariant)
                .padding(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            actions.take(2).forEach { action ->
                FloatingActionCircle(
                    action = action,
                    diameter = 52.dp,
                    elevation = 0.dp,
                    onLongPress = { faded = !faded },
                    backgroundColor = action.panelContainerColor
                )
            }
        }
    } else {
        Column(
            modifier = sharedModifier,
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            actions.take(2).forEach { action ->
                FloatingActionCircle(
                    action = action,
                    diameter = PrimaryAddButtonDimensions.diameter,
                    elevation = 3.dp,
                    onLongPress = { faded = !faded }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloatingActionCircle(
    action: AppFloatingActionItem,
    diameter: androidx.compose.ui.unit.Dp,
    elevation: androidx.compose.ui.unit.Dp,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = action.containerColor
) {
    Box(
        modifier = modifier
            .size(diameter)
            .shadow(elevation, CircleShape)
            .clip(CircleShape)
            .background(backgroundColor)
            .semantics { contentDescription = action.contentDescription }
            .combinedClickable(
                role = Role.Button,
                onClick = action.onClick,
                onLongClick = onLongPress
            ),
        contentAlignment = Alignment.Center,
        content = action.content
    )
}


internal fun homeAddRecordTypeForScreen(
    isMainHome: Boolean,
    homeAddRecordType: RecordType,
    activeModule: AppModule
): RecordType? = if (isMainHome) homeAddRecordType else activeModule.recordType
