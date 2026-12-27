package com.neki.android.feature.event.impl.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.neki.android.core.designsystem.DevicePreview
import com.neki.android.core.designsystem.R as DesignR
import com.neki.android.core.designsystem.topbar.BackTitleTopBar
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.core.ui.compose.collectWithLifecycle
import com.neki.android.feature.event.impl.component.CollaborationIcon
import com.neki.android.feature.event.impl.component.CollaborationRequestDialog
import com.neki.android.feature.event.impl.component.requestError
import com.neki.android.feature.event.impl.component.collaborationCards
import com.neki.android.core.model.CollaborationStatus
import com.neki.android.core.model.CollaborationSummary
import com.neki.android.core.model.allCollaborationStatuses
import kotlinx.coroutines.flow.flowOf

@Composable
internal fun CollaborationListRoute(
    viewModel: CollaborationListViewModel,
    navigateBack: () -> Unit,
    navigateToDetail: (Long) -> Unit,
) {
    val state by viewModel.store.uiState.collectAsStateWithLifecycle()
    viewModel.store.sideEffects.collectWithLifecycle { effect ->
        when (effect) {
            CollaborationListEffect.NavigateBack -> navigateBack()
            is CollaborationListEffect.OpenDetail -> navigateToDetail(effect.id)
        }
    }
    val collaborations = viewModel.collaborations.collectAsLazyPagingItems()
    CollaborationListScreen(state, collaborations, viewModel.store::onIntent)
    CollaborationRequestDialog(state.brandLoadError, collaborations.loadState.requestError())
}

@Composable
internal fun CollaborationListScreen(
    state: CollaborationListState,
    collaborations: LazyPagingItems<CollaborationSummary>,
    onIntent: (CollaborationListIntent) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf<CollaborationFilter?>(null) }
    val isStatusFiltered = state.statuses != allCollaborationStatuses
    val isBrandFiltered = state.brandIds.isNotEmpty()
    val brandLabel = state.brands.singleOrNull { it.id in state.brandIds && state.brandIds.size == 1 }?.name
    val statusLabel = state.statuses.singleOrNull()?.label()
    Column(Modifier.fillMaxSize().background(NekiTheme.colorScheme.white)) {
        BackTitleTopBar(title = "전체 콜라보 소식", onBack = { onIntent(CollaborationListIntent.Back) })
        Row(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterButton(
                label = if (isBrandFiltered) brandLabel ?: "브랜드 ${state.brandIds.size}개" else "브랜드 별",
                selected = isBrandFiltered,
                onClick = {
                    onIntent(CollaborationListIntent.LoadBrands)
                    filter = CollaborationFilter.BRAND
                },
            )
            FilterButton(
                label = if (isStatusFiltered) statusLabel ?: "진행 상태 ${state.statuses.size}개" else "진행 상태",
                selected = isStatusFiltered,
                onClick = { filter = CollaborationFilter.STATUS },
            )
        }
        key(state.brandIds, state.statuses) {
            BoxWithConstraints(Modifier.weight(1f)) {
                val emptyHeight = maxHeight * 0.85f
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    collaborationCards(
                        collaborations = collaborations,
                        onClick = { onIntent(CollaborationListIntent.OpenDetail(it)) },
                        emptyMessage = if (isBrandFiltered || isStatusFiltered) {
                            "콜라보 소식이 없어요.\n다른 조건으로 필터를 적용해보세요!"
                        } else {
                            "콜라보 소식이 없어요."
                        },
                        emptyModifier = Modifier.height(emptyHeight),
                    )
                }
            }
        }
    }
    when (filter) {
        CollaborationFilter.BRAND -> BrandFilterSheet(
            state = state,
            onDismiss = { filter = null },
            onRetry = { onIntent(CollaborationListIntent.LoadBrands) },
            onApply = {
                onIntent(CollaborationListIntent.ApplyBrands(it))
                filter = null
            },
        )
        CollaborationFilter.STATUS -> StatusFilterSheet(
            statuses = state.statuses,
            onDismiss = { filter = null },
            onApply = {
                onIntent(CollaborationListIntent.ApplyStatuses(it))
                filter = null
            },
        )
        null -> Unit
    }
}

@Composable
private fun FilterButton(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = NekiTheme.colorScheme
    val shape = RoundedCornerShape(6.dp)
    val color = if (selected) colors.primary500 else colors.gray600
    Row(
        modifier = Modifier.height(34.dp).clip(shape)
            .border(1.dp, if (selected) colors.primary200 else colors.gray75, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = NekiTheme.typography.body14SemiBold, color = color)
        CollaborationIcon(DesignR.drawable.icon_arrow_down, Modifier.size(12.dp), color)
    }
}

internal fun CollaborationStatus.label(): String = when (this) {
    CollaborationStatus.ONGOING -> "진행 중"
    CollaborationStatus.UPCOMING -> "오픈 예정"
    CollaborationStatus.ENDED -> "종료"
}

private enum class CollaborationFilter { BRAND, STATUS }

@DevicePreview
@Composable
private fun CollaborationListPreview() {
    val data = remember { flowOf(PagingData.empty<CollaborationSummary>()) }
    NekiTheme {
        CollaborationListScreen(
            state = CollaborationListState(statuses = setOf(CollaborationStatus.ONGOING)),
            collaborations = data.collectAsLazyPagingItems(),
            onIntent = {},
        )
    }
}
