package com.neki.android.feature.event.impl.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.neki.android.core.designsystem.R as DesignR
import com.neki.android.core.designsystem.bottomsheet.BottomSheetDragHandle
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.feature.event.impl.component.CollaborationActionButton
import com.neki.android.feature.event.impl.component.CollaborationBrandChip
import com.neki.android.feature.event.impl.component.CollaborationIcon
import com.neki.android.feature.event.impl.component.CollaborationRetry
import com.neki.android.feature.event.impl.data.CollaborationStatus
import com.neki.android.feature.event.impl.data.allCollaborationStatuses
import com.neki.android.feature.event.impl.data.toggleSelection

@Composable
internal fun BrandFilterSheet(
    state: CollaborationListState,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onApply: (Set<Long>) -> Unit,
) {
    var draftIds by rememberSaveable { mutableStateOf(state.brandIds.toLongArray()) }
    FilterSheet("브랜드", onDismiss, { onApply(draftIds.toSet()) }) {
        if (state.brandLoadFailed) {
            CollaborationRetry(onRetry)
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            state.brands.forEach { brand ->
                CollaborationBrandChip(
                    brand = brand,
                    selected = brand.id in draftIds,
                    onClick = { draftIds = draftIds.toSet().toggleSelection(brand.id).toLongArray() },
                    outlined = true,
                )
            }
        }
    }
}

@Composable
internal fun StatusFilterSheet(
    statuses: Set<CollaborationStatus>,
    onDismiss: () -> Unit,
    onApply: (Set<CollaborationStatus>) -> Unit,
) {
    var draftNames by rememberSaveable {
        mutableStateOf(statuses.takeUnless { it == allCollaborationStatuses }.orEmpty().map { it.name }.toTypedArray())
    }
    val draftStatuses = draftNames.map(CollaborationStatus::valueOf).toSet()
    FilterSheet("진행 상태", onDismiss, { onApply(draftStatuses) }) {
        StatusRow("전체", draftStatuses.isEmpty() || draftStatuses == allCollaborationStatuses) {
            draftNames = emptyArray()
        }
        val isAll = draftStatuses.isEmpty() || draftStatuses == allCollaborationStatuses
        CollaborationStatus.entries.forEach { status ->
            StatusRow(status.label(), !isAll && status in draftStatuses) {
                val updated = if (isAll) setOf(status) else draftStatuses.toggleSelection(status)
                draftNames = updated.map { it.name }.toTypedArray()
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(52.dp)
            .toggleable(selected, role = Role.Checkbox, onValueChange = { onClick() }),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (selected) CollaborationIcon(DesignR.drawable.icon_check, Modifier.size(24.dp), NekiTheme.colorScheme.primary500)
        Text(
            text = label,
            color = if (selected) NekiTheme.colorScheme.gray900 else NekiTheme.colorScheme.gray600,
            style = if (selected) NekiTheme.typography.body16SemiBold else NekiTheme.typography.body16Medium,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(
    title: String,
    onDismiss: () -> Unit,
    onApply: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = NekiTheme.colorScheme.white,
        dragHandle = { BottomSheetDragHandle() },
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            Text(title, style = NekiTheme.typography.title20SemiBold, color = NekiTheme.colorScheme.gray900)
            Spacer(Modifier.height(16.dp))
            content()
            Spacer(Modifier.height(16.dp))
            CollaborationActionButton("적용", onApply)
        }
    }
}
