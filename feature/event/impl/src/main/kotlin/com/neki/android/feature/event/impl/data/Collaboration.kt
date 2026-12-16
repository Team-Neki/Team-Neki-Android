package com.neki.android.feature.event.impl.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal enum class CollaborationStatus {
    ONGOING,
    UPCOMING,
    ENDED,
}

internal val openCollaborationStatuses = setOf(CollaborationStatus.ONGOING, CollaborationStatus.UPCOMING)
internal val allCollaborationStatuses = CollaborationStatus.entries.toSet()

internal data class CollaborationBrand(
    val id: Long,
    val name: String,
    val imageUrl: String? = null,
)

internal data class CollaborationSummary(
    val id: Long,
    val brand: CollaborationBrand,
    val title: String,
    val imageUrl: String?,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val status: CollaborationStatus,
) {
    fun daysUntilEnd(today: LocalDate): Long? = endDate?.let { ChronoUnit.DAYS.between(today, it) }

    fun daysUntilStart(today: LocalDate): Long? = startDate?.let { ChronoUnit.DAYS.between(today, it) }

    fun isNew(today: LocalDate): Boolean = status == CollaborationStatus.ONGOING &&
        startDate?.let { ChronoUnit.DAYS.between(it, today) in 0..7 } == true
}

internal data class CollaborationDetail(
    val summary: CollaborationSummary,
    val imageUrls: List<String>,
    val description: String,
    val sourceUrl: String?,
    val sourceName: String?,
)

internal data class CollaborationQuery(
    val brandIds: Set<Long> = emptySet(),
    val statuses: Set<CollaborationStatus> = allCollaborationStatuses,
    val excludedId: Long? = null,
)

internal fun selectCollaborationBanners(
    ongoing: List<CollaborationSummary>,
    today: LocalDate,
): List<CollaborationSummary> {
    val ordered = ongoing.asSequence()
        .filter { it.status == CollaborationStatus.ONGOING }
        .distinctBy { it.id }
        .sortedWith(
            compareByDescending<CollaborationSummary> { it.startDate }
                .thenBy { it.endDate ?: LocalDate.MAX }
                .thenBy { it.brand.name }
                .thenBy { it.id },
        )
        .toList()
    val recentCount = ordered.count { it.isNew(today) }
    return ordered.take(maxOf(recentCount, 3))
}

internal fun CollaborationStatus.relatedStatus(): CollaborationStatus =
    if (this == CollaborationStatus.ENDED) CollaborationStatus.ONGOING else this

internal fun <T> Set<T>.toggleSelection(value: T): Set<T> =
    if (value in this) this - value else this + value
