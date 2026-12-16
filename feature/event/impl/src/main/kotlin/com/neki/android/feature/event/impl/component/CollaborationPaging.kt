package com.neki.android.feature.event.impl.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.feature.event.impl.data.CollaborationSummary

internal fun LazyGridScope.collaborationCards(
    collaborations: LazyPagingItems<CollaborationSummary>,
    onClick: (Long) -> Unit,
    emptyMessage: String,
    emptyModifier: Modifier = Modifier,
    showDaysToEnd: Boolean = false,
) {
    items(
        count = collaborations.itemCount,
        key = collaborations.itemKey { it.id },
    ) { index ->
        val item = collaborations[index]
        if (item != null) {
            CollaborationCard(
                item = item,
                onClick = { onClick(item.id) },
                showDaysToEnd = showDaysToEnd,
            )
        }
    }
    val loadState = collaborations.loadState
    when {
        collaborations.itemCount == 0 && loadState.refresh is LoadState.NotLoading -> {
            item(span = { GridItemSpan(maxLineSpan) }) { CollaborationEmpty(emptyMessage, emptyModifier) }
        }
        loadState.refresh is LoadState.Error -> {
            item(span = { GridItemSpan(maxLineSpan) }) { CollaborationRetry(collaborations::retry) }
        }
        loadState.refresh is LoadState.Loading || loadState.append is LoadState.Loading -> {
            item(span = { GridItemSpan(maxLineSpan) }) { CollaborationLoading() }
        }
        loadState.append is LoadState.Error -> {
            item(span = { GridItemSpan(maxLineSpan) }) { CollaborationRetry(collaborations::retry) }
        }
    }
}

@Composable
internal fun CollaborationLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(24.dp), color = NekiTheme.colorScheme.primary500)
    }
}

@Composable
internal fun CollaborationRetry(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
        TextButton(onClick = onRetry) {
            Text("불러오지 못했어요. 다시 시도", color = NekiTheme.colorScheme.primary500)
        }
    }
}
