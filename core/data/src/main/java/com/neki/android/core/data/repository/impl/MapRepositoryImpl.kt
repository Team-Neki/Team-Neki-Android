package com.neki.android.core.data.repository.impl

import androidx.paging.Pager
import androidx.paging.PagingConfig
import com.neki.android.core.data.paging.SearchPagingSource
import com.neki.android.core.data.remote.api.MapService
import com.neki.android.core.data.remote.model.request.BrandOrderChangeRequest
import com.neki.android.core.data.remote.model.request.PhotoBoothPointRequest
import com.neki.android.core.data.remote.model.request.PhotoBoothPolygonRequest
import com.neki.android.core.data.remote.model.request.UpdateFavoriteRequest
import com.neki.android.core.data.remote.model.request.SearchLocationRequest
import com.neki.android.core.data.remote.model.request.SearchRequest
import com.neki.android.core.data.remote.model.request.toCoordinate
import com.neki.android.core.data.remote.model.request.toRequest
import com.neki.android.core.data.remote.model.response.toModels
import com.neki.android.core.data.util.runSuspendCatching
import com.neki.android.core.dataapi.repository.MapRepository
import com.neki.android.core.model.Brand
import com.neki.android.core.model.PhotoBooth
import com.neki.android.core.model.SearchBrand
import com.neki.android.core.model.SearchCompletionType
import com.neki.android.core.model.SearchFilterGroup
import io.ktor.client.plugins.ClientRequestException
import io.ktor.http.HttpStatusCode
import javax.inject.Inject

private const val PAGE_SIZE = 20
private const val PREFETCH_DISTANCE = 10

class MapRepositoryImpl @Inject constructor(
    private val mapService: MapService,
) : MapRepository {
    override suspend fun getBrands(): Result<List<Brand>> = runSuspendCatching {
        mapService.getBrands().data.toModels()
    }

    override suspend fun getPhotoBoothsByPoint(
        longitude: Double?,
        latitude: Double?,
        radiusInMeters: Int,
        brandIds: List<Long>,
    ): Result<List<PhotoBooth>> = runSuspendCatching {
        mapService.getPhotoBoothsByPoint(
            request = PhotoBoothPointRequest(
                longitude = longitude,
                latitude = latitude,
                radiusInMeters = radiusInMeters,
                brandIds = brandIds,
            ),
        ).data.toModels()
    }

    override suspend fun getPhotoBoothsByPolygon(
        coordinates: List<Pair<Double, Double>>,
        brandIds: List<Long>,
        userLocation: Pair<Double, Double>?,
    ): Result<List<PhotoBooth>> = runSuspendCatching {
        val request = PhotoBoothPolygonRequest(
            coordinates = coordinates.map { it.toCoordinate() },
            brandIds = brandIds,
            userLocation = userLocation?.toCoordinate(),
        )

        try {
            mapService.getPhotoBoothsByPolygon(request).data.toModels()
        } catch (e: ClientRequestException) {
            // userLocation을 아직 모르는 서버는 알 수 없는 필드를 400으로 거절하므로, 위치 없이 한 번 더 조회한다 (모든 서버에 반영되면 제거)
            if (userLocation == null || e.response.status != HttpStatusCode.BadRequest) throw e
            mapService.getPhotoBoothsByPolygon(request.copy(userLocation = null)).data.toModels()
        }
    }

    override suspend fun saveBrandOrder(brandIds: List<Long>): Result<Unit> = runSuspendCatching {
        mapService.saveBrandOrder(
            request = BrandOrderChangeRequest(brandIds = brandIds),
        )
    }

    override suspend fun getFavoritePhotoBooths(): Result<List<PhotoBooth>> = runSuspendCatching {
        mapService.getFavoritePhotoBooths().data.toModels()
    }

    override suspend fun updatePhotoBoothFavorite(locationId: String, favorite: Boolean): Result<Unit> = runSuspendCatching {
        mapService.updatePhotoBoothFavorite(
            locationId = locationId,
            request = UpdateFavoriteRequest(favorite = favorite),
        )
    }

    override fun getSearchCompletionsFlow(
        keyword: String,
        latitude: Double?,
        longitude: Double?,
        onSearchSuccess: (Int) -> Unit,
        onLoadMoreSuccess: (SearchCompletionType, Int, Int, Boolean) -> Unit,
    ) = Pager(
        config = PagingConfig(
            pageSize = PAGE_SIZE,
            initialLoadSize = PAGE_SIZE,
            prefetchDistance = PREFETCH_DISTANCE,
            enablePlaceholders = false,
        ),
        pagingSourceFactory = {
            SearchPagingSource(
                mapService = mapService,
                keyword = keyword,
                latitude = latitude,
                longitude = longitude,
                onSearchSuccess = onSearchSuccess,
                onLoadMoreSuccess = onLoadMoreSuccess,
            )
        },
    ).flow

    override suspend fun getPhotoBoothsByKeyword(
        keyword: String,
        latitude: Double?,
        longitude: Double?,
        filterGroup: SearchFilterGroup,
    ): Result<List<PhotoBooth>> = runSuspendCatching {
        mapService.getPhotoBoothsByKeyword(
            SearchRequest(
                keyword = keyword,
                filterGroup = filterGroup.toRequest(),
                userLocation = if (latitude != null && longitude != null) {
                    SearchLocationRequest(latitude = latitude, longitude = longitude)
                } else {
                    null
                },
            ),
        ).data.items.map { it.toModel() }
    }

    override suspend fun getSearchBrandFilters(keyword: String, filterGroup: SearchFilterGroup): Result<List<SearchBrand>> = runSuspendCatching {
        mapService.getSearchBrandFilters(
            SearchRequest(keyword = keyword, filterGroup = filterGroup.toRequest()),
        ).data.brandFilter.map { it.toModel() }
    }
}
