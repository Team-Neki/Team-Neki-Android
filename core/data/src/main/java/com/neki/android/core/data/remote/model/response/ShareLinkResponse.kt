package com.neki.android.core.data.remote.model.response

import com.neki.android.core.model.PhotoShareLink
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ShareLinkResponse(
    @SerialName("token") val token: String,
    @SerialName("url") val url: String,
) {
    internal fun toModel(): PhotoShareLink = PhotoShareLink(token = token, url = url)
}
