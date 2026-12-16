package com.neki.android.core.dataapi.repository

import androidx.paging.PagingData
import com.neki.android.core.model.CollaborationDetail
import com.neki.android.core.model.CollaborationFilters
import com.neki.android.core.model.CollaborationQuery
import com.neki.android.core.model.CollaborationStatus
import com.neki.android.core.model.CollaborationSummary
import kotlinx.coroutines.flow.Flow

interface CollaborationRepository {
    fun list(query: CollaborationQuery): Flow<PagingData<CollaborationSummary>>

    suspend fun filters(statuses: Set<CollaborationStatus>): Result<CollaborationFilters>

    suspend fun bannerCandidates(): Result<List<CollaborationSummary>>

    suspend fun detail(id: Long): Result<CollaborationDetail?>
}
