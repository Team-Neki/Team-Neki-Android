package com.neki.android.core.data.remote.model.request

import com.neki.android.core.model.CollaborationQuery
import com.neki.android.core.model.CollaborationStatus
import com.neki.android.core.model.allCollaborationStatuses
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class CollaborationsRequest(
    @SerialName("filterGroup") val filterGroup: CollaborationFilterGroupRequest,
    @SerialName("page") val page: Int,
    @SerialName("size") val size: Int,
)

@Serializable
internal data class CollaborationFilterRequest(
    @SerialName("filterGroup") val filterGroup: CollaborationFilterGroupRequest,
)

@Serializable
internal data class CollaborationFilterGroupRequest(
    @SerialName("brandFilter") val brandFilter: CollaborationBrandFilterRequest? = null,
    @SerialName("statusFilter") val statusFilter: CollaborationStatusFilterRequest? = null,
    @SerialName("excludeCollaborationFilter") val excludeCollaborationFilter: CollaborationExcludeFilterRequest? = null,
)

@Serializable
internal data class CollaborationBrandFilterRequest(
    @SerialName("brands") val brands: List<CollaborationBrandRequest>,
)

@Serializable
internal data class CollaborationBrandRequest(
    @SerialName("brandId") val brandId: Long,
)

@Serializable
internal data class CollaborationStatusFilterRequest(
    @SerialName("statuses") val statuses: List<CollaborationStatusRequest>,
)

@Serializable
internal data class CollaborationStatusRequest(
    @SerialName("type") val type: CollaborationStatusValue,
)

@Serializable
internal data class CollaborationExcludeFilterRequest(
    @SerialName("collaborations") val collaborations: List<CollaborationExcludeRequest>,
)

@Serializable
internal data class CollaborationExcludeRequest(
    @SerialName("collaborationId") val collaborationId: Long,
)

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
