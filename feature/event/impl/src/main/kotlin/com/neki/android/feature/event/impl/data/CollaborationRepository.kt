package com.neki.android.feature.event.impl.data

import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The screen depends on these queries. #349 replaces the temporary empty responses.
 */
@Singleton
internal class CollaborationRepository @Inject constructor() {
    private val enabledNotifications = mutableSetOf<Long>()

    @Suppress("UNUSED_PARAMETER")
    fun list(query: CollaborationQuery): Flow<PagingData<CollaborationSummary>> =
        flowOf(PagingData.empty())

    @Suppress("UNUSED_PARAMETER")
    suspend fun brands(statuses: Set<CollaborationStatus>): Result<List<CollaborationBrand>> =
        Result.success(emptyList())

    // Includes all recent ongoing items plus any older items needed to fill the carousel.
    suspend fun bannerCandidates(): Result<List<CollaborationSummary>> = Result.success(emptyList())

    @Suppress("UNUSED_PARAMETER")
    suspend fun detail(id: Long): Result<CollaborationDetail?> = Result.success(null)

    fun isNotificationEnabled(id: Long): Boolean = id in enabledNotifications

    fun enableNotification(id: Long) {
        enabledNotifications.add(id)
    }
}
