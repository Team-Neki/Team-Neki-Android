package com.neki.android.core.data.repository.impl

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.neki.android.core.common.exception.CollaborationRequestException
import com.neki.android.core.data.paging.CollaborationPagingSource
import com.neki.android.core.data.remote.api.CollaborationService
import com.neki.android.core.data.remote.api.MapService
import com.neki.android.core.data.remote.model.request.toRequest
import com.neki.android.core.data.remote.model.response.BasicNullableResponse
import com.neki.android.core.data.util.runSuspendCatching
import com.neki.android.core.dataapi.repository.CollaborationRepository
import com.neki.android.core.model.CollaborationBrand
import com.neki.android.core.model.CollaborationDetail
import com.neki.android.core.model.CollaborationFilters
import com.neki.android.core.model.CollaborationQuery
import com.neki.android.core.model.CollaborationStatus
import com.neki.android.core.model.CollaborationSummary
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonElement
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
        pagingSourceFactory = { createPagingSource(query) },
    ).flow

    internal fun createPagingSource(query: CollaborationQuery): CollaborationPagingSource {
        val filterGroup = query.toRequest()
        return CollaborationPagingSource(
            loadPage = { page -> translateClientError { service.list(filterGroup, page, PAGE_SIZE).data } },
            loadBrandImages = ::fallbackBrandImages,
        )
    }

    override suspend fun filters(statuses: Set<CollaborationStatus>): Result<CollaborationFilters> = runSuspendCatching {
        coroutineScope {
            val brandDirectory = async { brandDirectory() }
            val response = translateClientError { service.filters(CollaborationQuery(statuses = statuses).toRequest()).data }
            val images = brandDirectory.await().toMap()
            CollaborationFilters(
                brands = response.brandFilter.map { CollaborationBrand(it.id, it.name, images[it.id]) },
                statusCounts = response.statusFilter.associate { it.type.model to it.count },
            )
        }
    }

    override suspend fun banners(): Result<List<CollaborationSummary>> = runSuspendCatching {
        val items = translateClientError { service.banners().data }.collaborations
        val images = if (items.any { it.brandImageUrl.isNullOrBlank() }) fallbackBrandImages() else emptyMap()
        items.map { it.toModel(images) }
    }

    override suspend fun detail(id: Long): Result<CollaborationDetail?> = runSuspendCatching {
        val response = translateClientError(onNotFound = { null }) { service.detail(id).data }
            ?: return@runSuspendCatching null
        val images = if (response.brandImageUrl.isNullOrBlank()) fallbackBrandImages() else emptyMap()
        response.toModel(images)
    }

    private suspend fun <T> translateClientError(
        onNotFound: (() -> T)? = null,
        request: suspend () -> T,
    ): T {
        return try {
            request()
        } catch (error: ClientRequestException) {
            val status = error.response.status
            if (onNotFound != null && status == HttpStatusCode.NotFound) return onNotFound()
            if (status != HttpStatusCode.BadRequest) throw error
            val body = runSuspendCatching { error.response.body<BasicNullableResponse<JsonElement>>() }.getOrNull()
            if (onNotFound != null && body?.resultCode == "D-04") return onNotFound()
            val message = body?.message?.takeIf(String::isNotBlank) ?: throw error
            throw CollaborationRequestException(message, error)
        }
    }

    private suspend fun fallbackBrandImages(): Map<Long, String> =
        brandDirectory().mapNotNull { (id, image) -> image?.let { id to it } }.toMap()

    private suspend fun brandDirectory(): List<Pair<Long, String?>> = runSuspendCatching {
        mapService.getBrands().data.map { brand -> brand.id to brand.imageUrl?.trim()?.takeIf { it.isNotEmpty() } }
    }.getOrDefault(emptyList())
}

private const val PAGE_SIZE = 20
private const val PREFETCH_DISTANCE = 10
