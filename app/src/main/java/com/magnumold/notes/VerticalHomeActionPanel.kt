package com.magnumold.notes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VerticalHomeActionPanel(
    addButtonColor: Color,
    onOpenModules: () -> Unit,
    onAddClick: () -> Unit,
    onAddLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(56.dp)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .combinedClickable(
                    role = Role.Button,
                    onClick = onOpenModules,
                    onLongClick = {}
                ),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(NoteIcon.Modules, contentDescription = "Модули")
        }
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(addButtonColor)
                .combinedClickable(
                    role = Role.Button,
                    onClick = onAddClick,
                    onLongClick = onAddLongClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "+",
                fontSize = 34.sp,
                fontWeight = FontWeight.Light,
                color = noteTextColor(addButtonColor)
            )
        }
    }
}

internal fun homeAddRecordTypeForScreen(
    isMainHome: Boolean,
    homeAddRecordType: RecordType,
    activeModule: AppModule
): RecordType? = if (isMainHome) homeAddRecordType else activeModule.recordType
