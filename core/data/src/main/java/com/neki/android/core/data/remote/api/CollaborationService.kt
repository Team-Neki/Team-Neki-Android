package com.neki.android.core.data.remote.api

import com.neki.android.core.data.remote.model.request.CollaborationFilterRequest
import com.neki.android.core.data.remote.model.request.CollaborationFilterGroupRequest
import com.neki.android.core.data.remote.model.request.CollaborationsRequest
import com.neki.android.core.data.remote.model.response.BasicResponse
import com.neki.android.core.data.remote.model.response.CollaborationBannersResponse
import com.neki.android.core.data.remote.model.response.CollaborationDetailResponse
import com.neki.android.core.data.remote.model.response.CollaborationFiltersResponse
import com.neki.android.core.data.remote.model.response.CollaborationsResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import javax.inject.Inject

internal class CollaborationService @Inject constructor(private val client: HttpClient) {
    suspend fun list(
        filterGroup: CollaborationFilterGroupRequest,
        page: Int,
        size: Int,
    ): BasicResponse<CollaborationsResponse> =
        client.post(COLLABORATIONS_PATH) {
            setBody(CollaborationsRequest(filterGroup, page, size))
        }.body()

    suspend fun filters(filterGroup: CollaborationFilterGroupRequest): BasicResponse<CollaborationFiltersResponse> =
        client.post("$COLLABORATIONS_PATH/filter") {
            setBody(CollaborationFilterRequest(filterGroup))
        }.body()

    suspend fun banners(): BasicResponse<CollaborationBannersResponse> =
        client.get("$COLLABORATIONS_PATH/banners").body()

    suspend fun detail(id: Long): BasicResponse<CollaborationDetailResponse> =
        client.get("$COLLABORATIONS_PATH/$id").body()
}

private const val COLLABORATIONS_PATH = "/api/v1/collaborations"
