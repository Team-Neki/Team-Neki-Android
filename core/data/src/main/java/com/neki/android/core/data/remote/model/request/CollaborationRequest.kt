package com.neki.android.core.data.remote.model.request

import com.neki.android.core.model.CollaborationQuery
import com.neki.android.core.model.CollaborationStatus
import com.neki.android.core.model.allCollaborationStatuses
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class CollaborationsRequest(
    val filterGroup: CollaborationFilterGroupRequest,
    val page: Int,
    val size: Int,
)

@Serializable
internal data class CollaborationFilterRequest(
    val filterGroup: CollaborationFilterGroupRequest,
)

@Serializable
internal data class CollaborationFilterGroupRequest(
    val brandFilter: CollaborationBrandFilterRequest? = null,
    val statusFilter: CollaborationStatusFilterRequest? = null,
    val excludeCollaborationFilter: CollaborationExcludeFilterRequest? = null,
)

@Serializable
internal data class CollaborationBrandFilterRequest(val brands: List<CollaborationBrandRequest>)

@Serializable
internal data class CollaborationBrandRequest(val brandId: Long)

@Serializable
internal data class CollaborationStatusFilterRequest(val statuses: List<CollaborationStatusRequest>)

@Serializable
internal data class CollaborationStatusRequest(val type: CollaborationStatusValue)

@Serializable
internal data class CollaborationExcludeFilterRequest(val collaborations: List<CollaborationExcludeRequest>)

@Serializable
internal data class CollaborationExcludeRequest(val collaborationId: Long)

@Serializable
internal enum class CollaborationStatusValue(val model: CollaborationStatus) {
    ONGOING(CollaborationStatus.ONGOING),
    UPCOMING(CollaborationStatus.UPCOMING),

    @SerialName("END")
    ENDED(CollaborationStatus.ENDED),
}

internal fun CollaborationQuery.toRequest(): CollaborationFilterGroupRequest =
    CollaborationFilterGroupRequest(
        brandFilter = brandIds.takeIf { it.isNotEmpty() }?.let { ids ->
            CollaborationBrandFilterRequest(ids.sorted().map(::CollaborationBrandRequest))
        },
        statusFilter = statuses.takeIf { it.isNotEmpty() && it != allCollaborationStatuses }?.let { values ->
            CollaborationStatusFilterRequest(
                CollaborationStatusValue.entries.filter { it.model in values }.map(::CollaborationStatusRequest),
            )
        },
        excludeCollaborationFilter = excludedId?.let {
            CollaborationExcludeFilterRequest(listOf(CollaborationExcludeRequest(it)))
        },
    )
