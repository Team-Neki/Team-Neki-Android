package com.neki.android.core.data.remote.model.response

import com.neki.android.core.data.remote.model.request.CollaborationStatusValue
import com.neki.android.core.model.CollaborationBrand
import com.neki.android.core.model.CollaborationDetail
import com.neki.android.core.model.CollaborationSourceType
import com.neki.android.core.model.CollaborationSummary
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

@Serializable
internal data class CollaborationsResponse(
    @SerialName("collaborations") val collaborations: List<CollaborationInfo>,
    @SerialName("hasNext") val hasNext: Boolean,
)

@Serializable
internal data class CollaborationBannersResponse(
    @SerialName("collaborations") val collaborations: List<CollaborationInfo>,
)

@Serializable
internal data class CollaborationInfo(
    @SerialName("collaborationId") val collaborationId: Long,
    @SerialName("collaborationImageUrl") val collaborationImageUrl: String,
    @SerialName("collaborationName") val collaborationName: String,
    @SerialName("brandId") val brandId: Long,
    @SerialName("brandName") val brandName: String,
    @SerialName("brandImageUrl") val brandImageUrl: String? = null,
    @SerialName("status") val status: CollaborationStatusValue,
    @SerialName("startDate") val startDate: String? = null,
    @SerialName("endDate") val endDate: String? = null,
    @SerialName("isNew") val isNew: Boolean,
) {
    fun toModel(brandImages: Map<Long, String> = emptyMap()): CollaborationSummary =
        CollaborationSummary(
            id = collaborationId,
            brand = CollaborationBrand(brandId, brandName, brandImageUrl.nonBlank() ?: brandImages[brandId]),
            title = collaborationName,
            imageUrl = collaborationImageUrl.nonBlank(),
            startDate = startDate.toCollaborationDate(),
            endDate = endDate.toCollaborationDate(),
            status = status.model,
            isNew = isNew,
        )
}

@Serializable
internal data class CollaborationFiltersResponse(
    @SerialName("brandFilter") val brandFilter: List<CollaborationBrandFilterInfo>,
    @SerialName("statusFilter") val statusFilter: List<CollaborationStatusFilterInfo>,
)

@Serializable
internal data class CollaborationBrandFilterInfo(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("count") val count: Int,
)

@Serializable
internal data class CollaborationStatusFilterInfo(
    @SerialName("type") val type: CollaborationStatusValue,
    @SerialName("count") val count: Int,
)

@Serializable
internal data class CollaborationDetailResponse(
    @SerialName("collaborationId") val collaborationId: Long,
    @SerialName("collaborationImages") val collaborationImages: List<CollaborationImageInfo>,
    @SerialName("collaborationName") val collaborationName: String,
    @SerialName("brandId") val brandId: Long,
    @SerialName("brandName") val brandName: String,
    @SerialName("brandImageUrl") val brandImageUrl: String? = null,
    @SerialName("status") val status: CollaborationStatusValue,
    @SerialName("startDate") val startDate: String? = null,
    @SerialName("endDate") val endDate: String? = null,
    @SerialName("isNew") val isNew: Boolean,
    @SerialName("description") val description: String? = null,
    @SerialName("sourceUrl") val sourceUrl: String? = null,
    @SerialName("sourceType") val sourceType: String? = null,
) {
    fun toModel(brandImages: Map<Long, String>): CollaborationDetail {
        val images = collaborationImages.mapNotNull { it.imageUrl.nonBlank() }
        return CollaborationDetail(
            summary = CollaborationInfo(
                collaborationId = collaborationId,
                collaborationImageUrl = images.firstOrNull().orEmpty(),
                collaborationName = collaborationName,
                brandId = brandId,
                brandName = brandName,
                brandImageUrl = brandImageUrl,
                status = status,
                startDate = startDate,
                endDate = endDate,
                isNew = isNew,
            ).toModel(brandImages),
            imageUrls = images,
            description = description.orEmpty(),
            sourceUrl = sourceUrl.nonBlank(),
            sourceType = CollaborationSourceType.entries.firstOrNull { it.name == sourceType },
        )
    }
}

@Serializable
internal data class CollaborationImageInfo(
    @SerialName("imageUrl") val imageUrl: String,
)

private fun String?.nonBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

private val collaborationZone = ZoneId.of("Asia/Seoul")

private fun String?.toCollaborationDate(): LocalDate? {
    val value = nonBlank() ?: return null
    return runCatching { OffsetDateTime.parse(value).atZoneSameInstant(collaborationZone).toLocalDate() }
        .recoverCatching { LocalDateTime.parse(value).toLocalDate() }
        .recoverCatching { LocalDate.parse(value) }
        .getOrNull()
}
