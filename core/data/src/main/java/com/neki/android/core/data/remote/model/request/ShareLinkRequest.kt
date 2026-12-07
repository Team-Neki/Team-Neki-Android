package com.neki.android.core.data.remote.model.request

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ShareLinkRequest(
    @SerialName("storageKey") val storageKey: String,
)
