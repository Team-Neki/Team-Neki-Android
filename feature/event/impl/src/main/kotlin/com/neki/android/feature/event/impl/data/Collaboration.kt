package com.neki.android.feature.event.impl.data

import com.neki.android.core.model.CollaborationStatus
import com.neki.android.core.model.CollaborationSummary
import java.time.LocalDate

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
    val (recent, older) = ordered.partition { it.isNew(today) }
    return recent + older.take((3 - recent.size).coerceAtLeast(0))
}

internal fun CollaborationStatus.relatedStatus(): CollaborationStatus =
    if (this == CollaborationStatus.ENDED) CollaborationStatus.ONGOING else this

internal fun <T> Set<T>.toggleSelection(value: T): Set<T> =
    if (value in this) this - value else this + value
