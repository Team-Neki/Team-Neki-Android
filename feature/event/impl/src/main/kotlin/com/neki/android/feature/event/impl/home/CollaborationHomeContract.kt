package com.neki.android.feature.event.impl.home

import com.neki.android.feature.event.impl.data.CollaborationBrand
import com.neki.android.feature.event.impl.data.CollaborationSummary

internal data class CollaborationHomeState(
    val banners: List<CollaborationSummary> = emptyList(),
    val brands: List<CollaborationBrand> = emptyList(),
    val brandIds: Set<Long> = emptySet(),
    val isLoadingBanners: Boolean = true,
    val hasMetadataError: Boolean = false,
)

internal sealed interface CollaborationHomeIntent {
    data object LoadMetadata : CollaborationHomeIntent
    data class ToggleBrand(val id: Long?) : CollaborationHomeIntent
    data object SeeAll : CollaborationHomeIntent
    data object OpenNotifications : CollaborationHomeIntent
    data class OpenDetail(val id: Long) : CollaborationHomeIntent
}

internal sealed interface CollaborationHomeEffect {
    data class OpenAll(val brandIds: List<Long>) : CollaborationHomeEffect
    data class OpenDetail(val id: Long) : CollaborationHomeEffect
    data object OpenNotifications : CollaborationHomeEffect
}
