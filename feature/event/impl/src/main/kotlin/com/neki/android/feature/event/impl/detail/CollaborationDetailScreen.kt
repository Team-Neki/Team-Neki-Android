package com.neki.android.feature.event.impl.detail

import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.neki.android.core.common.permission.NekiPermission
import com.neki.android.core.common.permission.NotificationGuideType
import com.neki.android.core.common.permission.NotificationPermissionManager
import com.neki.android.core.designsystem.DevicePreview
import com.neki.android.core.designsystem.R as DesignR
import com.neki.android.core.designsystem.topbar.BackTitleTopBar
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.core.ui.compose.collectWithLifecycle
import com.neki.android.core.ui.compose.launchAppSettings
import com.neki.android.core.ui.compose.rememberAppSettingsLauncher
import com.neki.android.feature.event.impl.R
import com.neki.android.feature.event.impl.component.CollaborationActionButton
import com.neki.android.feature.event.impl.component.CollaborationCard
import com.neki.android.feature.event.impl.component.CollaborationEmpty
import com.neki.android.feature.event.impl.component.CollaborationIcon
import com.neki.android.feature.event.impl.component.CollaborationLoading
import com.neki.android.feature.event.impl.component.CollaborationPoster
import com.neki.android.feature.event.impl.component.CollaborationRetry
import com.neki.android.feature.event.impl.component.CollaborationRequestDialog
import com.neki.android.feature.event.impl.component.requestError
import com.neki.android.feature.event.impl.component.period
import com.neki.android.core.model.CollaborationBrand
import com.neki.android.core.model.CollaborationDetail
import com.neki.android.core.model.CollaborationSourceType
import com.neki.android.core.model.CollaborationStatus
import com.neki.android.core.model.CollaborationSummary
import com.neki.android.feature.event.impl.data.relatedStatus
import com.neki.android.feature.event.impl.list.label
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate

@Composable
internal fun CollaborationDetailRoute(
    viewModel: CollaborationDetailViewModel,
    navigateBack: () -> Unit,
    navigateToDetail: (Long) -> Unit,
    navigateToMap: (CollaborationBrand) -> Unit,
) {
    val state by viewModel.store.uiState.collectAsStateWithLifecycle()
    val onIntent = viewModel.store::onIntent
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val hasRequestedBefore by viewModel.hasRequestedNotificationPermission.collectAsStateWithLifecycle(initialValue = null)
    val requestNotification = rememberCollaborationNotificationRequest(hasRequestedBefore) { granted, fromPermissionPrompt ->
        onIntent(CollaborationDetailIntent.NotificationPermissionResult(granted, fromPermissionPrompt))
    }
    viewModel.store.sideEffects.collectWithLifecycle { effect ->
        when (effect) {
            CollaborationDetailEffect.NavigateBack -> navigateBack()
            is CollaborationDetailEffect.OpenRelated -> navigateToDetail(effect.id)
            is CollaborationDetailEffect.OpenMap -> navigateToMap(effect.brand)
            is CollaborationDetailEffect.OpenSource -> {
                val uri = Uri.parse(effect.url)
                val opened = if (uri.scheme in setOf("http", "https") && !uri.host.isNullOrEmpty()) {
                    runCatching { uriHandler.openUri(effect.url) }.isSuccess
                } else {
                    false
                }
                if (!opened) Toast.makeText(context, "원문을 열 수 없어요.", Toast.LENGTH_SHORT).show()
            }
            CollaborationDetailEffect.RequestNotificationPermission -> requestNotification()
        }
    }
    val related = viewModel.related.collectAsLazyPagingItems()
    CollaborationDetailScreen(state, related, onIntent)
    CollaborationRequestDialog(state.loadError, related.loadState.requestError())
}

@Composable
private fun rememberCollaborationNotificationRequest(
    hasRequestedBefore: Boolean?,
    onResult: (Boolean, Boolean) -> Unit,
): () -> Unit {
    val activity = LocalActivity.current
    val context = LocalContext.current
    val settingsLauncher = rememberAppSettingsLauncher {
        onResult(NotificationPermissionManager.isGrantedNotificationPermission(context), false)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onResult(granted, true)
        if (!granted && activity != null && !NotificationPermissionManager.shouldShowNotificationRationale(activity)) {
            Toast.makeText(context, "알림을 받으려면 설정에서 알림을 허용해 주세요.", Toast.LENGTH_SHORT).show()
        }
    }
    return request@{
        if (hasRequestedBefore == null || NotificationPermissionManager.isGrantedNotificationPermission(context)) return@request
        val canRequest = NotificationGuideType.canRequestNotificationPermission(
            sdkInt = Build.VERSION.SDK_INT,
            hasRequestedBefore = hasRequestedBefore,
            shouldShowRationale = activity != null && NotificationPermissionManager.shouldShowNotificationRationale(activity),
        )
        if (canRequest) {
            permissionLauncher.launch(NotificationPermissionManager.NOTIFICATION_PERMISSION)
        } else {
            settingsLauncher.launchAppSettings(context, NekiPermission.NOTIFICATION)
        }
    }
}

@Composable
internal fun CollaborationDetailScreen(
    state: CollaborationDetailState,
    related: LazyPagingItems<CollaborationSummary>,
    onIntent: (CollaborationDetailIntent) -> Unit,
) {
    val detail = state.detail
    Column(Modifier.fillMaxSize().background(NekiTheme.colorScheme.white)) {
        if (detail == null) {
            BackTitleTopBar("콜라보", onBack = { onIntent(CollaborationDetailIntent.Back) })
            when {
                state.isLoading -> CollaborationLoading()
                state.loadError != null -> CollaborationRetry({ onIntent(CollaborationDetailIntent.Load) })
                else -> CollaborationEmpty("콜라보 소식을 찾을 수 없어요.")
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                item { DetailGallery(detail, onBack = { onIntent(CollaborationDetailIntent.Back) }) }
                item {
                    DetailInfo(
                        detail = detail,
                        showNotification = detail.summary.status == CollaborationStatus.UPCOMING,
                        onNotification = { onIntent(CollaborationDetailIntent.ClickNotification) },
                    )
                }
                item { SectionDivider() }
                item {
                    DetailDescription(
                        detail,
                        state.isExpanded,
                        onExpand = { onIntent(CollaborationDetailIntent.ToggleDescription) },
                        onSource = { onIntent(CollaborationDetailIntent.ClickSource) },
                    )
                }
                if (related.itemCount > 0 || related.loadState.refresh is LoadState.Error) {
                    item {
                        SectionDivider()
                        RelatedCollaborations(detail.summary.status, related) { onIntent(CollaborationDetailIntent.OpenRelated(it)) }
                    }
                }
            }
            CollaborationActionButton(
                label = "가까운 포토부스 찾기",
                onClick = { onIntent(CollaborationDetailIntent.FindBooth) },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                icon = DesignR.drawable.icon_tabbar_pin_on,
            )
        }
    }
}

@Composable
private fun DetailGallery(detail: CollaborationDetail, onBack: () -> Unit) {
    val images = remember(detail) {
        detail.imageUrls.ifEmpty { listOfNotNull(detail.summary.imageUrl) }.distinct()
    }
    val pager = rememberPagerState { images.size.coerceAtLeast(1) }
    Box(Modifier.fillMaxWidth().aspectRatio(0.75f).background(NekiTheme.colorScheme.gray200)) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { index ->
            CollaborationPoster(images.getOrNull(index), Modifier.fillMaxSize())
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.52f)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent))),
        )
        IconButton(
            onClick = onBack,
            modifier = Modifier.padding(start = 8.dp, top = 4.dp).semantics { contentDescription = "뒤로" },
        ) {
            CollaborationIcon(DesignR.drawable.icon_arrow_left, Modifier.size(28.dp), NekiTheme.colorScheme.white)
        }
        if (images.size > 1) {
            Text(
                text = "${pager.currentPage + 1} / ${images.size}",
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
                    .background(NekiTheme.colorScheme.gray900.copy(alpha = 0.65f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                style = NekiTheme.typography.caption12SemiBold,
                color = NekiTheme.colorScheme.white,
            )
        }
    }
}

@Composable
private fun DetailInfo(detail: CollaborationDetail, showNotification: Boolean, onNotification: () -> Unit) {
    val item = detail.summary
    val colors = NekiTheme.colorScheme
    val today = LocalDate.now()
    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (item.brand.imageUrl != null) {
                CollaborationPoster(item.brand.imageUrl, Modifier.size(22.dp).clip(CircleShape))
            }
            Text(item.brand.name, style = NekiTheme.typography.body14SemiBold, color = colors.gray700)
            val status = if (item.status == CollaborationStatus.ENDED) "종료됨" else item.status.label()
            Text(
                text = status,
                modifier = Modifier.background(
                    if (item.status == CollaborationStatus.ONGOING) colors.primary400 else colors.gray75,
                    RoundedCornerShape(4.dp),
                ).padding(horizontal = 6.dp, vertical = 3.dp),
                color = if (item.status == CollaborationStatus.ONGOING) colors.white else colors.gray700,
                style = NekiTheme.typography.caption12SemiBold,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.title, Modifier.weight(1f), style = NekiTheme.typography.title20Bold, color = colors.gray900)
            if (showNotification) {
                TextButton(onClick = onNotification) {
                    Text("알림 받기", color = colors.primary500, style = NekiTheme.typography.body14SemiBold)
                }
            }
        }
        val timeLabel = when (item.status) {
            CollaborationStatus.ONGOING -> item.daysUntilEnd(today)?.let { if (it <= 0L) "오늘 종료" else "${it}일 뒤 종료" }
                ?: "마감일 원문 확인"
            CollaborationStatus.UPCOMING -> item.daysUntilStart(today)?.let { if (it <= 0L) "오늘 오픈" else "${it}일 뒤 오픈" }
            CollaborationStatus.ENDED -> "종료된 콜라보"
        }
        DetailPeriod(item.period(detail = true), timeLabel, item.status)
    }
}

@Composable
private fun DetailPeriod(period: String, label: String?, status: CollaborationStatus) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CollaborationIcon(R.drawable.icon_collaboration_calendar, Modifier.size(18.dp))
        Text(period, Modifier.weight(1f, fill = false), style = NekiTheme.typography.body14Medium, color = NekiTheme.colorScheme.gray700)
        if (label != null) {
            val ended = status == CollaborationStatus.ENDED
            Text(
                text = label,
                modifier = if (ended) Modifier.background(NekiTheme.colorScheme.gray50, RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp) else Modifier,
                style = NekiTheme.typography.caption12SemiBold,
                color = if (ended) NekiTheme.colorScheme.gray600 else NekiTheme.colorScheme.primary500,
            )
        }
    }
}

@Composable
private fun DetailDescription(
    detail: CollaborationDetail,
    expanded: Boolean,
    onExpand: () -> Unit,
    onSource: () -> Unit,
) {
    val colors = NekiTheme.colorScheme
    var canExpand by remember(detail.description) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().background(colors.gray25, RoundedCornerShape(8.dp)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CollaborationIcon(DesignR.drawable.icon_info_filled, Modifier.size(18.dp), colors.gray100)
            Text(
                "참여 가능한 지점은 브랜드 원문에서 확인해 주세요",
                style = NekiTheme.typography.body14Medium,
                color = colors.gray500,
            )
        }
        if (detail.description.isNotBlank()) {
            Text(
                text = detail.description,
                style = NekiTheme.typography.body16Regular,
                color = colors.gray900,
                maxLines = if (expanded) Int.MAX_VALUE else 5,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded) canExpand = it.hasVisualOverflow },
            )
        }
        if (canExpand || expanded) {
            val shape = RoundedCornerShape(8.dp)
            Row(
                modifier = Modifier.fillMaxWidth().height(40.dp).clip(shape).border(1.dp, colors.gray75, shape)
                    .clickable(role = Role.Button, onClick = onExpand),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            ) {
                Text(if (expanded) "접기" else "전체보기", style = NekiTheme.typography.body14SemiBold, color = colors.gray900)
                if (!expanded) CollaborationIcon(DesignR.drawable.icon_arrow_down, Modifier.size(16.dp))
            }
        }
        if (!detail.sourceUrl.isNullOrBlank()) {
            Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onSource)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("원문 보기", style = NekiTheme.typography.body16SemiBold, color = colors.gray900)
                    CollaborationIcon(R.drawable.icon_collaboration_external, Modifier.size(20.dp))
                }
                val sourceLabel = when (detail.sourceType) {
                    CollaborationSourceType.WEB -> "${detail.summary.brand.name} 웹사이트"
                    CollaborationSourceType.INSTAGRAM -> "${detail.summary.brand.name} 인스타그램"
                    null -> null
                }
                sourceLabel?.let { Text(it, style = NekiTheme.typography.body14Medium, color = colors.gray500) }
            }
        }
    }
}

@Composable
private fun RelatedCollaborations(
    status: CollaborationStatus,
    items: LazyPagingItems<CollaborationSummary>,
    onClick: (Long) -> Unit,
) {
    val title = if (status.relatedStatus() == CollaborationStatus.UPCOMING) "오픈 예정인 다른 콜라보" else "지금 진행 중인 다른 콜라보"
    Column(Modifier.padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, Modifier.padding(horizontal = 20.dp), style = NekiTheme.typography.title18Bold, color = NekiTheme.colorScheme.gray900)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items.itemCount, key = items.itemKey { it.id }) { index ->
                items[index]?.let { item ->
                    CollaborationCard(item, { onClick(item.id) }, Modifier.width(140.dp), compact = true, showDaysToEnd = true)
                }
            }
            val loadState = items.loadState
            when {
                loadState.refresh is LoadState.Error || loadState.append is LoadState.Error ->
                    item { CollaborationRetry(items::retry, Modifier.width(180.dp)) }
                loadState.append is LoadState.Loading -> item { CollaborationLoading(Modifier.width(80.dp)) }
            }
        }
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(thickness = 8.dp, color = NekiTheme.colorScheme.gray25)
}

@DevicePreview
@Composable
private fun CollaborationDetailPreview() {
    val data = remember { flowOf(PagingData.empty<CollaborationSummary>()) }
    val summary = CollaborationSummary(
        id = 1,
        brand = CollaborationBrand(1, "포토이즘"),
        title = "포토이즘 콜라보 프레임",
        imageUrl = null,
        startDate = LocalDate.of(2026, 12, 12),
        endDate = null,
        status = CollaborationStatus.ONGOING,
    )
    NekiTheme {
        CollaborationDetailScreen(
            CollaborationDetailState(
                detail = CollaborationDetail(summary, emptyList(), "콜라보 포토프레임을 만나보세요.", null, null),
                isLoading = false,
            ),
            data.collectAsLazyPagingItems(),
            {},
        )
    }
}
