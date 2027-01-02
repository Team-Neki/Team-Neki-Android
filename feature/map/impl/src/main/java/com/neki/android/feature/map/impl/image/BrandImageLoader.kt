package com.neki.android.feature.map.impl.image

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import coil3.imageLoader
import coil3.memory.MemoryCache
import coil3.toBitmap
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** 브랜드 로고는 공유 Coil 로더의 메모리·디스크 캐시로 관리한다. */
internal class BrandImageLoader(
    private val context: Context,
) {
    private val imageLoader = context.imageLoader

    suspend fun preload(imageUrls: List<String>) = coroutineScope {
        val urls = imageUrls.filter { it.isNotBlank() }.distinct()
        urls.forEach { url ->
            launch {
                val request = createBrandImageRequest(context, url)
                imageLoader.execute(request)
            }
        }
    }

    fun getCached(imageUrl: String): ImageBitmap? {
        if (imageUrl.isBlank()) return null
        val bitmap = imageLoader.memoryCache?.get(MemoryCache.Key(imageUrl))?.image?.toBitmap()
            ?.takeUnless { it.config == Bitmap.Config.HARDWARE }
        return bitmap?.asImageBitmap()
    }
}
