package com.neki.android.feature.archive.impl.photo_detail.instagram

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private const val INSTAGRAM_PACKAGE = "com.instagram.android"
private const val META_APP_ID = "com.facebook.sdk.ApplicationId"
private const val STORY_WIDTH = 1080
private const val STORY_HEIGHT = 1920
private const val STORY_JPEG_QUALITY = 92

class InstagramStoryFileProvider : FileProvider()

internal suspend fun shareInstagramStory(context: Context, imageUrl: String, canLaunch: () -> Boolean) {
    if (!isInstagramInstalled(context)) {
        if (canLaunch()) openInstagramStore(context)
        return
    }

    val sourceApplication = context.packageManager
        .getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
        .metaData?.getString(META_APP_ID)
    check(!sourceApplication.isNullOrBlank())

    val directory = File(context.cacheDir, "story-share")
    val file = File(directory, "story-${UUID.randomUUID()}.jpg")
    var handedOff = false
    try {
        val contentUri = withContext(Dispatchers.IO) {
            val image = loadStoryImage(context, imageUrl)
            check(directory.isDirectory || directory.mkdirs())
            writeStoryImage(image, file)
            FileProvider.getUriForFile(context, "${context.packageName}.instagram-story", file)
        }
        if (canLaunch()) {
            val intent = Intent("com.instagram.share.ADD_TO_STORY").apply {
                setPackage(INSTAGRAM_PACKAGE)
                setDataAndType(contentUri, "image/jpeg")
                putExtra("source_application", sourceApplication)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            handedOff = true
        }
    } finally {
        if (!handedOff) withContext(NonCancellable + Dispatchers.IO) { file.delete() }
    }
}

private fun isInstagramInstalled(context: Context): Boolean = try {
    context.packageManager.getPackageInfo(INSTAGRAM_PACKAGE, 0)
    true
} catch (_: PackageManager.NameNotFoundException) {
    false
}

private fun openInstagramStore(context: Context) {
    val storeIntent = Intent(Intent.ACTION_VIEW, "market://details?id=$INSTAGRAM_PACKAGE".toUri())
        .setPackage("com.android.vending")
    try {
        context.startActivity(storeIntent)
    } catch (_: ActivityNotFoundException) {
        val webUrl = "https://play.google.com/store/apps/details?id=$INSTAGRAM_PACKAGE".toUri()
        context.startActivity(Intent(Intent.ACTION_VIEW, webUrl))
    }
}

private suspend fun loadStoryImage(context: Context, imageUrl: String): Bitmap {
    val request = ImageRequest.Builder(context)
        .data(imageUrl)
        .size(STORY_WIDTH, STORY_HEIGHT)
        .scale(Scale.FIT)
        .allowHardware(false)
        .diskCachePolicy(CachePolicy.READ_ONLY)
        .build()
    val result = context.imageLoader.execute(request)
    check(result is SuccessResult)
    return result.image.toBitmap()
}

private fun writeStoryImage(image: Bitmap, file: File) {
    val story = Bitmap.createBitmap(STORY_WIDTH, STORY_HEIGHT, Bitmap.Config.ARGB_8888)
    try {
        val scale = minOf(STORY_WIDTH.toFloat() / image.width, STORY_HEIGHT.toFloat() / image.height)
        val width = image.width * scale
        val height = image.height * scale
        val left = (STORY_WIDTH - width) / 2
        val top = (STORY_HEIGHT - height) / 2
        val canvas = Canvas(story)
        canvas.drawColor(Color.BLACK)
        canvas.drawBitmap(image, null, RectF(left, top, left + width, top + height), Paint(Paint.FILTER_BITMAP_FLAG))
        file.outputStream().use { output ->
            check(story.compress(Bitmap.CompressFormat.JPEG, STORY_JPEG_QUALITY, output))
        }
    } finally {
        story.recycle()
    }
}
