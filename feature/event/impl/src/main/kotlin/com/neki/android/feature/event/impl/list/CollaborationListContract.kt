package com.neki.android.feature.event.impl.list

import com.neki.android.core.model.CollaborationBrand
import com.neki.android.core.model.CollaborationStatus
import com.neki.android.core.model.allCollaborationStatuses

internal data class CollaborationListState(
    val brands: List<CollaborationBrand> = emptyList(),
    val brandIds: Set<Long> = emptySet(),
    val statuses: Set<CollaborationStatus> = allCollaborationStatuses,
    val brandLoadError: Throwable? = null,
)

internal sealed interface CollaborationListIntent {
    data object LoadBrands : CollaborationListIntent
    data class ApplyBrands(val ids: Set<Long>) : CollaborationListIntent
    data class ApplyStatuses(val statuses: Set<CollaborationStatus>) : CollaborationListIntent
    data object Back : CollaborationListIntent
    data class OpenDetail(val id: Long) : CollaborationListIntent
}

internal sealed interface CollaborationListEffect {
    data object NavigateBack : CollaborationListEffect
    data class OpenDetail(val id: Long) : CollaborationListEffect
}
