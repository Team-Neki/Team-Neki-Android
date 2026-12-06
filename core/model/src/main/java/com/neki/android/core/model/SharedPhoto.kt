package com.neki.android.core.model

import java.time.OffsetDateTime

class SharedPhoto(
    val image: ByteArray,
    val mimeType: String?,
    val expiresAt: OffsetDateTime?,
)
