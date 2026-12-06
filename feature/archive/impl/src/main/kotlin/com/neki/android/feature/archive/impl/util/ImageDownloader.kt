package com.neki.android.feature.archive.impl.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.OutputStream

object ImageDownloader {

    suspend fun downloadImage(context: Context, imageUrl: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = loadBitmapFromUrl(context, imageUrl)
                saveBitmapToGallery(context, bitmap)
            }
        }

    suspend fun downloadImages(context: Context, imageUrls: List<String>): Result<Int> =
        withContext(Dispatchers.IO) {
            var successCount = 0
            imageUrls.forEach { url ->
                downloadImage(context, url).onSuccess { successCount++ }
            }
            if (successCount > 0) Result.success(successCount)
            else Result.failure(IllegalStateException("다운로드에 실패했습니다."))
        }

    private suspend fun loadBitmapFromUrl(context: Context, imageUrl: String): Bitmap {
        val imageLoader = ImageLoader(context)
        val request = ImageRequest.Builder(context)
            .data(imageUrl)
            .build()

        val result = imageLoader.execute(request)
        if (result is SuccessResult) {
            return result.image.toBitmap()
        } else {
            error("이미지 로드에 실패했습니다.")
        }
    }

    suspend fun saveOriginalImage(context: Context, image: ByteArray, mimeType: String?): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val type = mimeType ?: BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                    BitmapFactory.decodeByteArray(image, 0, image.size, this)
                }.outMimeType ?: error("이미지 형식을 확인할 수 없어요.")
                val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(type)
                    ?: error("지원하지 않는 이미지 형식이에요.")
                writeGalleryImage(context, type, extension) { output ->
                    output.write(image)
                    ensureActive()
                }
            }
        }

    private fun saveBitmapToGallery(context: Context, bitmap: Bitmap) {
        writeGalleryImage(context, "image/jpeg", "jpg") { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 100, output))
        }
    }

    private fun writeGalleryImage(
        context: Context,
        mimeType: String,
        extension: String,
        write: (OutputStream) -> Unit,
    ) {
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "NEKI_${System.currentTimeMillis()}.$extension")
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Neki")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: error("이미지 저장에 실패했습니다.")

        var published = false
        try {
            val outputStream = resolver.openOutputStream(uri) ?: error("이미지 저장에 실패했습니다.")
            outputStream.use(write)
            contentValues.clear()
            contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
            check(resolver.update(uri, contentValues, null, null) > 0)
            published = true
        } finally {
            if (!published) resolver.delete(uri, null, null)
        }
    }
}
