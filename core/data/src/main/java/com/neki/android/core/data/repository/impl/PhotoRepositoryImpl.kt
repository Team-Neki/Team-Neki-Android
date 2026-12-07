package com.neki.android.core.data.repository.impl

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.neki.android.core.common.exception.SharedPhotoUnavailableException
import com.neki.android.core.data.paging.FavoritePhotoPagingSource
import com.neki.android.core.data.paging.PhotoPagingSource
import com.neki.android.core.data.remote.api.PhotoService
import com.neki.android.core.data.remote.model.request.DeletePhotoRequest
import com.neki.android.core.data.remote.model.request.RegisterPhotoRequest
import com.neki.android.core.data.remote.model.request.SaveSharedPhotoRequest
import com.neki.android.core.data.remote.model.request.ShareLinkRequest
import com.neki.android.core.data.util.runSuspendCatching
import com.neki.android.core.dataapi.repository.PhotoRepository
import com.neki.android.core.model.AlbumPreview
import com.neki.android.core.model.Photo
import com.neki.android.core.model.PhotoPage
import com.neki.android.core.model.PhotoShareLink
import com.neki.android.core.model.SharedPhoto
import com.neki.android.core.model.SortOrder
import com.neki.android.core.model.UploadType
import io.ktor.client.plugins.ClientRequestException
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

private const val PAGE_SIZE = 20
private const val PREFETCH_DISTANCE = 10

class PhotoRepositoryImpl @Inject constructor(
    private val photoService: PhotoService,
) : PhotoRepository {
    override suspend fun getPhotos(
        folderId: Long?,
        page: Int,
        size: Int,
    ): Result<List<Photo>> = runSuspendCatching {
        photoService.getPhotos(
            folderId = folderId,
            page = page,
            size = size,
        ).data.toModels()
    }

    override suspend fun registerPhoto(
        mediaIds: List<Long>,
        uploadType: UploadType,
        folderId: Long?,
        favorite: Boolean,
    ): Result<Unit> = runSuspendCatching {
        photoService.registerPhoto(
            requestBody = RegisterPhotoRequest(
                folderId = folderId,
                uploads = mediaIds.map { RegisterPhotoRequest.Upload(mediaId = it, uploadMethod = uploadType.value) },
                favorite = favorite,
            ),
        )
    }

    override suspend fun deletePhoto(photoId: Long): Result<Unit> = runSuspendCatching {
        photoService.deletePhoto(
            requestBody = DeletePhotoRequest(photoIds = listOf(photoId)),
        )
    }

    override suspend fun deletePhoto(photoIds: List<Long>): Result<Unit> = runSuspendCatching {
        photoService.deletePhoto(
            requestBody = DeletePhotoRequest(photoIds = photoIds),
        )
    }

    override suspend fun updateFavorite(photoId: Long, favorite: Boolean): Result<Unit> = runSuspendCatching {
        photoService.updateFavorite(photoId, favorite)
    }

    override suspend fun issueShareLink(storageKey: String): Result<PhotoShareLink> = runSuspendCatching {
        photoService.issueShareLink(ShareLinkRequest(storageKey = storageKey)).data.toModel()
    }

    override suspend fun getSharedPhoto(token: String): Result<SharedPhoto> = sharedPhotoRequest {
        photoService.getSharedPhoto(token)
    }

    override suspend fun saveSharedPhoto(token: String, folderId: Long?): Result<Unit> = sharedPhotoRequest {
        photoService.saveSharedPhoto(SaveSharedPhotoRequest(token = token, folderId = folderId))
    }

    private suspend fun <T> sharedPhotoRequest(request: suspend () -> T): Result<T> = runSuspendCatching {
        try {
            request()
        } catch (error: ClientRequestException) {
            val status = error.response.status
            if (status == HttpStatusCode.NotFound || status == HttpStatusCode.Gone) {
                throw SharedPhotoUnavailableException(status.value)
            }
            throw error
        }
    }

    override suspend fun updateMemo(photoId: Long, memo: String): Result<Unit> = runSuspendCatching {
        photoService.updateMemo(photoId, memo)
    }

    override suspend fun getPhotosPage(
        folderId: Long?,
        page: Int,
        size: Int,
        sortOrder: SortOrder,
    ): Result<PhotoPage> = runSuspendCatching {
        val response = photoService.getPhotos(folderId, page, size, sortOrder.name).data
        PhotoPage(photos = response.toModels(), hasNext = response.hasNext)
    }

    override suspend fun getFavoritePhotosPage(
        page: Int,
        size: Int,
        sortOrder: SortOrder,
    ): Result<PhotoPage> = runSuspendCatching {
        val response = photoService.getFavoritePhotos(page, size, sortOrder.name).data
        PhotoPage(photos = response.toModels(), hasNext = response.hasNext)
    }

    override suspend fun getFavoriteSummary(): Result<AlbumPreview> = runSuspendCatching {
        photoService.getFavoriteSummary().data.toModel()
    }

    override fun getPhotosFlow(folderId: Long?, sortOrder: SortOrder): Flow<PagingData<Photo>> {
        return Pager(
            config = PagingConfig(
                pageSize = PAGE_SIZE,
                initialLoadSize = PAGE_SIZE,
                prefetchDistance = PREFETCH_DISTANCE,
                enablePlaceholders = false,
            ),
            pagingSourceFactory = { PhotoPagingSource(photoService, folderId, sortOrder.name) },
        ).flow
    }

    override fun getFavoritePhotosFlow(sortOrder: SortOrder): Flow<PagingData<Photo>> {
        return Pager(
            config = PagingConfig(
                pageSize = PAGE_SIZE,
                initialLoadSize = PAGE_SIZE,
                prefetchDistance = PREFETCH_DISTANCE,
                enablePlaceholders = false,
            ),
            pagingSourceFactory = { FavoritePhotoPagingSource(photoService, sortOrder) },
        ).flow
    }
}
