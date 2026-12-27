package com.neki.android.feature.event.impl.data

import com.neki.android.core.model.CollaborationStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class CollaborationTest {
    @Test
    fun endedDetailQueriesOngoingRelatedItems() {
        assertEquals(CollaborationStatus.ONGOING, CollaborationStatus.ENDED.relatedStatus())
        assertEquals(CollaborationStatus.ONGOING, CollaborationStatus.ONGOING.relatedStatus())
        assertEquals(CollaborationStatus.UPCOMING, CollaborationStatus.UPCOMING.relatedStatus())
    }
}
