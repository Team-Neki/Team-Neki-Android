package com.neki.android.feature.event.impl.data

import com.neki.android.core.model.CollaborationBrand
import com.neki.android.core.model.CollaborationStatus
import com.neki.android.core.model.CollaborationSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CollaborationTest {
    private val today = LocalDate.of(2026, 12, 16)

    @Test
    fun bannersKeepEveryRecentOngoingCollaboration() {
        val items = listOf(item(6, 9), item(3, 4), item(2, 2), item(4, 7), item(1, 0), item(5, -1, CollaborationStatus.UPCOMING))
        assertEquals(listOf(1L, 2L, 3L, 4L), selectCollaborationBanners(items, today).map { it.id })
    }

    @Test
    fun bannersFillToThreeWithTheMostRecentlyOpenedItems() {
        val items = listOf(item(4, 30), item(2, 10), item(1, 3), item(3, 12), item(6, 7, CollaborationStatus.ENDED), item(1, 3))
        assertEquals(listOf(1L, 2L, 3L), selectCollaborationBanners(items, today).map { it.id })
    }

    @Test
    fun bannersDoNotUseUpcomingOrEndedItemsWhenThereAreNoOngoingItems() {
        val items = listOf(item(1, -1, CollaborationStatus.UPCOMING), item(2, 2, CollaborationStatus.ENDED))
        assertTrue(selectCollaborationBanners(items, today).isEmpty())
    }

    @Test
    fun newBadgeIncludesTheOpeningDayAndSevenDayBoundary() {
        assertTrue(item(1, 0).isNew(today))
        assertTrue(item(2, 7).isNew(today))
        assertFalse(item(3, 8).isNew(today))
        assertFalse(item(4, -1).isNew(today))
    }

    @Test
    fun endedDetailQueriesOngoingRelatedItems() {
        assertEquals(CollaborationStatus.ONGOING, CollaborationStatus.ENDED.relatedStatus())
        assertEquals(CollaborationStatus.ONGOING, CollaborationStatus.ONGOING.relatedStatus())
        assertEquals(CollaborationStatus.UPCOMING, CollaborationStatus.UPCOMING.relatedStatus())
    }

    private fun item(
        id: Long,
        daysSinceOpen: Long,
        status: CollaborationStatus = CollaborationStatus.ONGOING,
    ) = CollaborationSummary(
        id = id,
        brand = CollaborationBrand(1, "포토이즘"),
        title = "콜라보",
        imageUrl = null,
        startDate = today.minusDays(daysSinceOpen),
        endDate = null,
        status = status,
    )
}
