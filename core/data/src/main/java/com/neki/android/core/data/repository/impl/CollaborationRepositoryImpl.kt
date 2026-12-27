package com.neki.android.core.data.repository.impl

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.neki.android.core.data.paging.CollaborationPagingSource
import com.neki.android.core.data.remote.api.CollaborationService
import com.neki.android.core.data.remote.api.MapService
import com.neki.android.core.data.remote.model.request.toRequest
import com.neki.android.core.data.util.runSuspendCatching
import com.neki.android.core.dataapi.repository.CollaborationRepository
import com.neki.android.core.model.CollaborationBrand
import com.neki.android.core.model.CollaborationDetail
import com.neki.android.core.model.CollaborationFilters
import com.neki.android.core.model.CollaborationQuery
import com.neki.android.core.model.CollaborationStatus
import com.neki.android.core.model.CollaborationSummary
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

internal class CollaborationRepositoryImpl @Inject constructor(
    private val service: CollaborationService,
    private val mapService: MapService,
) : CollaborationRepository {
    override fun list(query: CollaborationQuery): Flow<PagingData<CollaborationSummary>> = Pager(
        config = PagingConfig(
            pageSize = PAGE_SIZE,
            initialLoadSize = PAGE_SIZE,
            prefetchDistance = PREFETCH_DISTANCE,
            enablePlaceholders = false,
        ),
        pagingSourceFactory = {
            CollaborationPagingSource(service, query.toRequest(), PAGE_SIZE, ::fallbackBrandImages)
        },
    ).flow

    override suspend fun filters(statuses: Set<CollaborationStatus>): Result<CollaborationFilters> = runSuspendCatching {
        coroutineScope {
            val brandDirectory = async { brandDirectory() }
            val response = service.filters(CollaborationQuery(statuses = statuses).toRequest())
            val images = brandDirectory.await().toMap()
            CollaborationFilters(
                brands = response.brandFilter.map { CollaborationBrand(it.id, it.name, images[it.id]) },
                statusCounts = response.statusFilter.associate { it.type.model to it.count },
            )
        }
    }

    override suspend fun banners(): Result<List<CollaborationSummary>> = runSuspendCatching {
        val items = service.banners().collaborations
        val images = if (items.any { it.brandImageUrl.isNullOrBlank() }) fallbackBrandImages() else emptyMap()
        items.map { it.toModel(images) }
    }

    override suspend fun detail(id: Long): Result<CollaborationDetail?> = runSuspendCatching {
        val response = service.detail(id) ?: return@runSuspendCatching null
        val images = if (response.brandImageUrl.isNullOrBlank()) fallbackBrandImages() else emptyMap()
        response.toModel(images)
    }

    private suspend fun fallbackBrandImages(): Map<Long, String> =
        brandDirectory().mapNotNull { (id, image) -> image?.let { id to it } }.toMap()

    private suspend fun brandDirectory(): List<Pair<Long, String?>> = runSuspendCatching {
        mapService.getBrands().data.map { brand -> brand.id to brand.imageUrl?.trim()?.takeIf { it.isNotEmpty() } }
    }.getOrDefault(emptyList())
}

private const val PAGE_SIZE = 20
private const val PREFETCH_DISTANCE = 10
