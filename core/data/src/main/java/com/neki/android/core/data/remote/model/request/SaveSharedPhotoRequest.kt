package com.neki.android.core.data.remote.model.request

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SaveSharedPhotoRequest(
    @SerialName("token") val token: String,
    @SerialName("folderId") val folderId: Long? = null,
)
