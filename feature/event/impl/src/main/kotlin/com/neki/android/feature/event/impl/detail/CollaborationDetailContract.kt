package com.neki.android.feature.event.impl.detail

import com.neki.android.feature.event.impl.data.CollaborationBrand
import com.neki.android.feature.event.impl.data.CollaborationDetail

internal data class CollaborationDetailState(
    val detail: CollaborationDetail? = null,
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val isExpanded: Boolean = false,
    val isNotificationEnabled: Boolean = false,
)

internal sealed interface CollaborationDetailIntent {
    data object Load : CollaborationDetailIntent
    data object Back : CollaborationDetailIntent
    data object ToggleDescription : CollaborationDetailIntent
    data object ClickSource : CollaborationDetailIntent
    data object FindBooth : CollaborationDetailIntent
    data object ClickNotification : CollaborationDetailIntent
    data class NotificationPermissionResult(val isGranted: Boolean) : CollaborationDetailIntent
    data class OpenRelated(val id: Long) : CollaborationDetailIntent
}

internal sealed interface CollaborationDetailEffect {
    data object NavigateBack : CollaborationDetailEffect
    data class OpenSource(val url: String) : CollaborationDetailEffect
    data class OpenMap(val brand: CollaborationBrand) : CollaborationDetailEffect
    data object RequestNotificationPermission : CollaborationDetailEffect
    data class OpenRelated(val id: Long) : CollaborationDetailEffect
}
