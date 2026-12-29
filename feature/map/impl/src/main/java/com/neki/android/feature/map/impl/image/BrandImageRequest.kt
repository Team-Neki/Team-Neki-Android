package com.neki.android.feature.map.impl.image

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Size

/** 선로딩, 일반 UI, Canvas 마커가 같은 캐시 항목을 사용한다. */
internal fun createBrandImageRequest(context: Context, imageUrl: String): ImageRequest =
    ImageRequest.Builder(context)
        .data(imageUrl)
        .memoryCacheKey(imageUrl)
        .diskCacheKey(imageUrl)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .size(Size.ORIGINAL)
        .allowHardware(false)
        .build()

@Composable
internal fun rememberBrandImageRequest(imageUrl: String): ImageRequest {
    val context = LocalContext.current
    return remember(context, imageUrl) { createBrandImageRequest(context, imageUrl) }
}
