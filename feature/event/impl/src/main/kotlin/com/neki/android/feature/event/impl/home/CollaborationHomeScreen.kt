package com.neki.android.feature.event.impl.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.neki.android.core.designsystem.DevicePreview
import com.neki.android.core.designsystem.R as DesignR
import com.neki.android.core.designsystem.topbar.NekiLeftTitleTopBar
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.core.ui.compose.collectWithLifecycle
import com.neki.android.feature.event.impl.component.CollaborationBrandChip
import com.neki.android.feature.event.impl.component.CollaborationIcon
import com.neki.android.feature.event.impl.component.CollaborationLoading
import com.neki.android.feature.event.impl.component.CollaborationRetry
import com.neki.android.feature.event.impl.component.CollaborationRequestDialog
import com.neki.android.feature.event.impl.component.requestError
import com.neki.android.feature.event.impl.component.collaborationCards
import com.neki.android.core.model.CollaborationSummary
import kotlinx.coroutines.flow.flowOf

@Composable
internal fun CollaborationHomeRoute(
    navigateToList: (List<Long>) -> Unit,
    navigateToDetail: (Long) -> Unit,
    navigateToNotifications: () -> Unit,
    viewModel: CollaborationHomeViewModel = hiltViewModel(),
) {
    val state by viewModel.store.uiState.collectAsStateWithLifecycle()
    viewModel.store.sideEffects.collectWithLifecycle { effect ->
        when (effect) {
            is CollaborationHomeEffect.OpenAll -> navigateToList(effect.brandIds)
            is CollaborationHomeEffect.OpenDetail -> navigateToDetail(effect.id)
            CollaborationHomeEffect.OpenNotifications -> navigateToNotifications()
        }
    }
    val collaborations = viewModel.collaborations.collectAsLazyPagingItems()
    CollaborationHomeScreen(
        state = state,
        collaborations = collaborations,
        onIntent = viewModel.store::onIntent,
    )
    CollaborationRequestDialog(*state.metadataErrors.toTypedArray(), collaborations.loadState.requestError())
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CollaborationHomeScreen(
    state: CollaborationHomeState,
    collaborations: LazyPagingItems<CollaborationSummary>,
    onIntent: (CollaborationHomeIntent) -> Unit,
) {
    val grid = rememberLazyGridState()
    var previousBrandIds by remember { mutableStateOf(state.brandIds) }
    LaunchedEffect(state.brandIds) {
        if (previousBrandIds != state.brandIds && grid.firstVisibleItemIndex > NEWS_HEADER_INDEX) {
            grid.scrollToItem(NEWS_HEADER_INDEX)
        }
        previousBrandIds = state.brandIds
    }
    val openDetail: (Long) -> Unit = { onIntent(CollaborationHomeIntent.OpenDetail(it)) }
    BoxWithConstraints(Modifier.fillMaxSize().background(NekiTheme.colorScheme.white)) {
        val screenWidth = maxWidth
        Column(Modifier.fillMaxSize()) {
            CollaborationHomeHeader { onIntent(CollaborationHomeIntent.OpenNotifications) }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = grid,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(11.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        if (state.isLoadingBanners && state.banners.isEmpty()) {
                            CollaborationLoading()
                        } else {
                            CollaborationCarousel(state.banners, openDetail, Modifier.requiredWidth(screenWidth))
                        }
                        if (state.metadataErrors.isNotEmpty()) {
                            CollaborationRetry({ onIntent(CollaborationHomeIntent.LoadMetadata) })
                        }
                    }
                }
                stickyHeader {
                    CollaborationNewsHeader(
                        onSeeAll = { onIntent(CollaborationHomeIntent.SeeAll) },
                        modifier = Modifier.requiredWidth(screenWidth),
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    CollaborationBrandRow(state, onIntent)
                }
                collaborationCards(
                    collaborations = collaborations,
                    onClick = openDetail,
                    emptyMessage = "콜라보 소식이 없어요.",
                    showDaysToEnd = true,
                )
            }
        }
    }
}

@Composable
private fun CollaborationNewsHeader(onSeeAll: () -> Unit, modifier: Modifier = Modifier) {
    val colors = NekiTheme.colorScheme
    Row(
        modifier = modifier.background(colors.white).padding(start = 20.dp, top = 8.dp, end = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("전체 콜라보 소식", style = NekiTheme.typography.title18Bold, color = colors.gray900)
        Row(
            modifier = Modifier.clickable(role = Role.Button, onClick = onSeeAll).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text("더보기", style = NekiTheme.typography.body14SemiBold, color = colors.gray500)
            CollaborationIcon(DesignR.drawable.icon_arrow_right, Modifier.size(16.dp), colors.gray500)
        }
    }
}

@Composable
private fun CollaborationBrandRow(
    state: CollaborationHomeState,
    onIntent: (CollaborationHomeIntent) -> Unit,
) {
    val rowState = rememberLazyListState()
    val backgroundColor = NekiTheme.colorScheme.white
    Box {
        LazyRow(state = rowState, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            item {
                CollaborationBrandChip(null, state.brandIds.isEmpty(), { onIntent(CollaborationHomeIntent.ToggleBrand(null)) })
            }
            items(state.brands, key = { it.id }) { brand ->
                CollaborationBrandChip(
                    brand = brand,
                    selected = brand.id in state.brandIds,
                    onClick = { onIntent(CollaborationHomeIntent.ToggleBrand(brand.id)) },
                )
            }
        }
        if (rowState.canScrollForward) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(55.dp)
                    .height(36.dp)
                    .background(
                        Brush.horizontalGradient(
                            0f to backgroundColor.copy(alpha = 0f),
                            0.9375f to backgroundColor,
                            1f to backgroundColor,
                        ),
                    ),
            )
        }
    }
}

@Composable
private fun CollaborationHomeHeader(onNotifications: () -> Unit) {
    NekiLeftTitleTopBar(
        modifier = Modifier.padding(start = 20.dp, end = 10.dp),
        title = {
            Text(
                text = "콜라보",
                style = NekiTheme.typography.title20SemiBold,
                color = NekiTheme.colorScheme.gray900,
            )
        },
        actions = {
            IconButton(
                onClick = onNotifications,
                modifier = Modifier.semantics { contentDescription = "알림" },
            ) {
                CollaborationIcon(DesignR.drawable.icon_bell_fill, Modifier.size(24.dp), NekiTheme.colorScheme.gray500)
            }
        },
    )
}

@DevicePreview
@Composable
private fun CollaborationHomePreview() {
    val items = remember { flowOf(PagingData.empty<CollaborationSummary>()) }
    NekiTheme {
        CollaborationHomeScreen(
            state = CollaborationHomeState(isLoadingBanners = false),
            collaborations = items.collectAsLazyPagingItems(),
            onIntent = {},
        )
    }
}

private const val NEWS_HEADER_INDEX = 1
