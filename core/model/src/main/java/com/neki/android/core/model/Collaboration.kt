package com.neki.android.core.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class CollaborationStatus {
    ONGOING,
    UPCOMING,
    ENDED,
}

val openCollaborationStatuses = setOf(CollaborationStatus.ONGOING, CollaborationStatus.UPCOMING)
val allCollaborationStatuses = CollaborationStatus.entries.toSet()

data class CollaborationBrand(
    val id: Long,
    val name: String,
    val imageUrl: String? = null,
)

data class CollaborationSummary(
    val id: Long,
    val brand: CollaborationBrand,
    val title: String,
    val imageUrl: String?,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val status: CollaborationStatus,
    val serverIsNew: Boolean? = null,
) {
    fun daysUntilEnd(today: LocalDate): Long? = endDate?.let { ChronoUnit.DAYS.between(today, it) }

    fun daysUntilStart(today: LocalDate): Long? = startDate?.let { ChronoUnit.DAYS.between(today, it) }

    fun isNew(today: LocalDate): Boolean = status == CollaborationStatus.ONGOING &&
        (serverIsNew ?: (startDate?.let { ChronoUnit.DAYS.between(it, today) in 0..7 } == true))
}

data class CollaborationDetail(
    val summary: CollaborationSummary,
    val imageUrls: List<String>,
    val description: String,
    val sourceUrl: String?,
    val sourceType: CollaborationSourceType?,
)

enum class CollaborationSourceType { WEB, INSTAGRAM }

data class CollaborationFilters(
    val brands: List<CollaborationBrand>,
    val statusCounts: Map<CollaborationStatus, Int>,
)

data class CollaborationQuery(
    val brandIds: Set<Long> = emptySet(),
    val statuses: Set<CollaborationStatus> = allCollaborationStatuses,
    val excludedId: Long? = null,
)
