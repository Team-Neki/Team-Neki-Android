package com.neki.android.core.data.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.neki.android.core.data.remote.api.CollaborationService
import com.neki.android.core.data.remote.model.request.CollaborationFilterGroupRequest
import com.neki.android.core.data.util.runSuspendCatching
import com.neki.android.core.model.CollaborationSummary
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class CollaborationPagingSource(
    private val service: CollaborationService,
    private val filterGroup: CollaborationFilterGroupRequest,
    private val pageSize: Int,
    private val loadBrandImages: suspend () -> Map<Long, String>,
) : PagingSource<Int, CollaborationSummary>() {
    private val imageLock = Mutex()
    private val loadedIdsLock = Mutex()
    private val loadedIds = mutableSetOf<Long>()
    private var fallbackImages: Map<Long, String>? = null

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, CollaborationSummary> =
        runSuspendCatching {
            val page = params.key ?: 0
            val response = service.list(filterGroup, page, pageSize)
            val images = if (response.collaborations.any { it.brandImageUrl.isNullOrBlank() }) {
                imageLock.withLock { fallbackImages ?: loadBrandImages().also { fallbackImages = it } }
            } else {
                emptyMap()
            }
            val items = response.collaborations.map { it.toModel(images) }
            val uniqueItems = loadedIdsLock.withLock {
                if (params is LoadParams.Refresh) loadedIds.clear()
                items.filter { loadedIds.add(it.id) }
            }
            LoadResult.Page(
                data = uniqueItems,
                prevKey = if (page == 0) null else page - 1,
                nextKey = if (response.hasNext && response.collaborations.isNotEmpty()) page + 1 else null,
            )
        }.getOrElse { LoadResult.Error(it) }

    override fun getRefreshKey(state: PagingState<Int, CollaborationSummary>): Int? =
        state.anchorPosition?.let { anchor ->
            state.closestPageToPosition(anchor)?.let { page -> page.prevKey?.plus(1) ?: page.nextKey?.minus(1) }
        }
}
