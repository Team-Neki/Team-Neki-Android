package com.neki.android.core.data.remote.api

import com.neki.android.core.common.exception.CollaborationRequestException
import com.neki.android.core.data.remote.model.request.CollaborationFilterRequest
import com.neki.android.core.data.remote.model.request.CollaborationFilterGroupRequest
import com.neki.android.core.data.remote.model.request.CollaborationsRequest
import com.neki.android.core.data.remote.model.response.BasicNullableResponse
import com.neki.android.core.data.remote.model.response.BasicResponse
import com.neki.android.core.data.remote.model.response.CollaborationBannersResponse
import com.neki.android.core.data.remote.model.response.CollaborationDetailResponse
import com.neki.android.core.data.remote.model.response.CollaborationFiltersResponse
import com.neki.android.core.data.remote.model.response.CollaborationsResponse
import com.neki.android.core.data.util.runSuspendCatching
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonElement
import javax.inject.Inject

internal class CollaborationService @Inject constructor(private val client: HttpClient) {
    suspend fun list(filterGroup: CollaborationFilterGroupRequest, page: Int, size: Int): CollaborationsResponse =
        translateClientError {
            client.post(COLLABORATIONS_PATH) {
                setBody(CollaborationsRequest(filterGroup, page, size))
            }.body<BasicResponse<CollaborationsResponse>>().data
        }

    suspend fun filters(filterGroup: CollaborationFilterGroupRequest): CollaborationFiltersResponse =
        translateClientError {
            client.post("$COLLABORATIONS_PATH/filter") {
                setBody(CollaborationFilterRequest(filterGroup))
            }.body<BasicResponse<CollaborationFiltersResponse>>().data
        }

    suspend fun banners(): CollaborationBannersResponse = translateClientError {
        client.get("$COLLABORATIONS_PATH/banners").body<BasicResponse<CollaborationBannersResponse>>().data
    }

    suspend fun detail(id: Long): CollaborationDetailResponse? = translateClientError(onNotFound = { null }) {
        client.get("$COLLABORATIONS_PATH/$id").body<BasicResponse<CollaborationDetailResponse>>().data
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
}

private const val COLLABORATIONS_PATH = "/api/v1/collaborations"
