package com.neki.android.feature.event.impl.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.feature.event.impl.component.CollaborationEmpty
import com.neki.android.feature.event.impl.component.CollaborationPoster
import com.neki.android.feature.event.impl.component.period
import com.neki.android.core.model.CollaborationSummary
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce

@Composable
internal fun CollaborationCarousel(
    items: List<CollaborationSummary>,
    onClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) {
        CollaborationEmpty(
            message = "지금 진행 중인 콜라보가 없어요.",
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(NekiTheme.colorScheme.gray25),
        )
        return
    }
    key(items.map { it.id }) {
        val loop = items.size > 1
        val initialPage = if (loop) (Int.MAX_VALUE / 2 / items.size) * items.size else 0
        val pager = rememberPagerState(initialPage = initialPage) { if (loop) Int.MAX_VALUE else 1 }
        var pressed by remember { mutableStateOf(false) }
        AutoAdvanceCarousel(loop, pager, { pressed }, initialPage)
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxWidth().pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        pressed = true
                        try {
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                            } while (event.changes.any { it.pressed })
                        } finally {
                            pressed = false
                        }
                    }
                },
                contentPadding = PaddingValues(horizontal = 50.dp),
                pageSpacing = 10.dp,
                userScrollEnabled = loop,
            ) { page ->
                val item = items[page % items.size]
                CollaborationHeroCard(
                    item = item,
                    modifier = Modifier.graphicsLayer {
                        val distance = (pager.currentPage - page + pager.currentPageOffsetFraction)
                            .let { kotlin.math.abs(it) }
                            .coerceIn(0f, 1f)
                        scaleY = 1f - 0.08f * distance
                        alpha = 1f - 0.4f * distance
                    },
                    onClick = { onClick(item.id) },
                )
            }
            if (loop) {
                Row(
                    modifier = Modifier.padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val selected = pager.currentPage % items.size
                    val count = minOf(items.size, VISIBLE_INDICATORS)
                    val first = (selected - count / 2).coerceIn(0, items.size - count)
                    repeat(count) { index ->
                        val current = first + index == selected
                        Box(
                            Modifier.width(if (current) 16.dp else 6.dp).height(6.dp).background(
                                if (current) NekiTheme.colorScheme.primary500 else NekiTheme.colorScheme.gray200,
                                CircleShape,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollaborationHeroCard(
    item: CollaborationSummary,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(4.dp))
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        CollaborationPoster(item.imageUrl, Modifier.fillMaxSize())
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(221f / 367f)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)))),
        )
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(item.brand.name, style = NekiTheme.typography.caption12SemiBold, color = Color.White)
            Text(
                item.title,
                style = NekiTheme.typography.title20Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                item.period(compact = true),
                modifier = Modifier.padding(top = 4.dp),
                style = NekiTheme.typography.body14Medium,
                color = Color.White,
            )
        }
    }
}

@OptIn(FlowPreview::class)
@Composable
private fun AutoAdvanceCarousel(
    loop: Boolean,
    pager: PagerState,
    isPressed: () -> Boolean,
    initialPage: Int,
) {
    LaunchedEffect(loop, pager) {
        if (!loop) return@LaunchedEffect
        snapshotFlow { pager.settledPage.takeUnless { isPressed() || pager.isScrollInProgress } }
            .debounce(4_000)
            .collect { settledPage ->
                if (settledPage == null || isPressed() || pager.isScrollInProgress || settledPage != pager.settledPage) {
                    return@collect
                }
                val nextPage = settledPage + 1
                if (nextPage < pager.pageCount) pager.animateScrollToPage(nextPage)
                else pager.scrollToPage(initialPage)
            }
    }
}

private const val VISIBLE_INDICATORS = 7
