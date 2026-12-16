package com.neki.android.core.data.remote.api

import com.neki.android.core.data.remote.model.request.DeletePhotoRequest
import com.neki.android.core.data.remote.model.request.RegisterPhotoRequest
import com.neki.android.core.data.remote.model.request.SaveSharedPhotoRequest
import com.neki.android.core.data.remote.model.request.ShareLinkRequest
import com.neki.android.core.data.remote.model.request.UpdateFavoriteRequest
import com.neki.android.core.data.remote.model.request.UpdateMemoRequest
import com.neki.android.core.data.remote.model.response.BasicNullableResponse
import com.neki.android.core.data.remote.model.response.BasicResponse
import com.neki.android.core.data.remote.model.response.FavoriteSummaryResponse
import com.neki.android.core.data.remote.model.response.PhotoResponse
import com.neki.android.core.data.remote.model.response.RegisterPhotoResponse
import com.neki.android.core.data.remote.model.response.ShareLinkResponse
import com.neki.android.core.data.remote.qualifier.SharedPhotoHttpClient
import com.neki.android.core.model.SharedPhoto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import javax.inject.Inject

class PhotoService @Inject constructor(
    private val client: HttpClient,
    @SharedPhotoHttpClient private val sharedPhotoClient: HttpClient,
) {
    // 사진 조회
    suspend fun getPhotos(
        folderId: Long? = null,
        page: Int = 0,
        size: Int = 20,
        sortOrder: String = "DESC",
    ): BasicResponse<PhotoResponse> {
        return client.get("/api/photos") {
            parameter("folderId", folderId)
            parameter("page", page)
            parameter("size", size)
            parameter("sortOrder", sortOrder)
        }.body()
    }

    // 사진 등록
    suspend fun registerPhoto(requestBody: RegisterPhotoRequest): BasicNullableResponse<RegisterPhotoResponse> {
        return client.post("/api/photos") { setBody(requestBody) }.body()
    }

    suspend fun issueShareLink(requestBody: ShareLinkRequest): BasicResponse<ShareLinkResponse> {
        return client.post(SHARE_LINK_PATH) { setBody(requestBody) }.body()
    }

    suspend fun getSharedPhoto(token: String): SharedPhoto {
        val response = sharedPhotoClient.get("$SHARE_LINK_PATH/$token")
        return SharedPhoto(
            image = response.body<ByteArray>(),
            expiresAt = response.shareExpiresAt(),
        )
    }

    suspend fun saveSharedPhoto(requestBody: SaveSharedPhotoRequest) {
        client.post(SAVE_SHARED_PHOTO_PATH) { setBody(requestBody) }
    }

    private fun HttpResponse.shareExpiresAt(): OffsetDateTime? {
        val value = headers["X-Share-Expires-At"] ?: return null
        return try {
            OffsetDateTime.parse(value)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    // 사진 삭제
    suspend fun deletePhoto(requestBody: DeletePhotoRequest): BasicNullableResponse<Unit> {
        return client.delete("/api/photos") { setBody(requestBody) }.body()
    }

    // 즐겨찾기 업데이트
    suspend fun updateFavorite(photoId: Long, favorite: Boolean): BasicNullableResponse<Unit> {
        return client.patch("/api/photos/$photoId/favorite") {
            setBody(UpdateFavoriteRequest(favorite))
        }.body()
    }

    // 메모 수정
    suspend fun updateMemo(photoId: Long, memo: String): BasicNullableResponse<Unit> {
        return client.put("/api/photos/$photoId") {
            setBody(UpdateMemoRequest(memo))
        }.body()
    }

    // 즐겨찾는 앨범 조회
    suspend fun getFavoritePhotos(
        page: Int = 0,
        size: Int = 20,
        sortOrder: String,
    ): BasicResponse<PhotoResponse> {
        return client.get("/api/photos/favorite") {
            parameter("page", page)
            parameter("size", size)
            parameter("sortOrder", sortOrder)
        }.body()
    }

    // 즐겨찾기 요약 조회
    suspend fun getFavoriteSummary(): BasicResponse<FavoriteSummaryResponse> {
        return client.get("/api/photos/favorite/summary").body()
    }

    companion object {
        internal const val SAVE_SHARED_PHOTO_PATH = "/api/photos/shared"
        internal const val SHARE_LINK_PATH = "/api/media/shares"
    }
}
