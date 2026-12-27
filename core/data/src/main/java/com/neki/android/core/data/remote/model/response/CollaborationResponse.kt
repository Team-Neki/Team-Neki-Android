package com.neki.android.core.data.remote.model.response

import com.neki.android.core.data.remote.model.request.CollaborationStatusValue
import com.neki.android.core.model.CollaborationBrand
import com.neki.android.core.model.CollaborationDetail
import com.neki.android.core.model.CollaborationSourceType
import com.neki.android.core.model.CollaborationSummary
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

@Serializable
internal data class CollaborationsResponse(
    val collaborations: List<CollaborationInfo>,
    val hasNext: Boolean,
)

@Serializable
internal data class CollaborationBannersResponse(val collaborations: List<CollaborationInfo>)

@Serializable
internal data class CollaborationInfo(
    val collaborationId: Long,
    val collaborationImageUrl: String,
    val collaborationName: String,
    val brandId: Long,
    val brandName: String,
    val brandImageUrl: String? = null,
    val status: CollaborationStatusValue,
    val startDate: String? = null,
    val endDate: String? = null,
    val isNew: Boolean,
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
    val brandFilter: List<CollaborationBrandFilterInfo>,
    val statusFilter: List<CollaborationStatusFilterInfo>,
)

@Serializable
internal data class CollaborationBrandFilterInfo(
    val id: Long,
    val name: String,
    val count: Int,
)

@Serializable
internal data class CollaborationStatusFilterInfo(
    val type: CollaborationStatusValue,
    val count: Int,
)

@Serializable
internal data class CollaborationDetailResponse(
    val collaborationId: Long,
    val collaborationImages: List<CollaborationImageInfo>,
    val collaborationName: String,
    val brandId: Long,
    val brandName: String,
    val brandImageUrl: String? = null,
    val status: CollaborationStatusValue,
    val startDate: String? = null,
    val endDate: String? = null,
    val isNew: Boolean,
    val description: String? = null,
    val sourceUrl: String? = null,
    val sourceType: String? = null,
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
internal data class CollaborationImageInfo(val imageUrl: String)

private fun String?.nonBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

private val collaborationZone = ZoneId.of("Asia/Seoul")

private fun String?.toCollaborationDate(): LocalDate? {
    val value = nonBlank() ?: return null
    return runCatching { OffsetDateTime.parse(value).atZoneSameInstant(collaborationZone).toLocalDate() }
        .recoverCatching { LocalDateTime.parse(value).toLocalDate() }
        .recoverCatching { LocalDate.parse(value) }
        .getOrNull()
}
