package com.neki.android.feature.photo_upload.impl.qrscan.util

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import androidx.camera.core.ImageProxy
import kotlin.math.ceil
import kotlin.math.floor

internal data class QRDetectedBarcode(
    val bounds: RectF,
    /** null until a URL is decoded. */
    val url: String?,
)

internal fun ImageProxy.rotatedCropRect(): RectF {
    val rotation = Matrix().apply { setRotate(imageInfo.rotationDegrees.toFloat()) }
    val fullImage = RectF(0f, 0f, width.toFloat(), height.toFloat())
    rotation.mapRect(fullImage)
    rotation.postTranslate(-fullImage.left, -fullImage.top)
    return RectF(cropRect).also(rotation::mapRect)
}

internal fun RectF.relativeTo(crop: RectF): RectF = RectF(
    (left - crop.left) / crop.width(),
    (top - crop.top) / crop.height(),
    (right - crop.left) / crop.width(),
    (bottom - crop.top) / crop.height(),
)

internal fun RectF.squareWithin(guide: RectF): RectF {
    val scale = (maxOf(width() / guide.width(), height() / guide.height()) * 1.4f).coerceAtMost(1f)
    val squareWidth = guide.width() * scale
    val squareHeight = guide.height() * scale
    val left = (centerX() - squareWidth / 2).coerceAtMost(guide.right - squareWidth).coerceAtLeast(guide.left)
    val top = (centerY() - squareHeight / 2).coerceAtMost(guide.bottom - squareHeight).coerceAtLeast(guide.top)
    return RectF(left, top, left + squareWidth, top + squareHeight)
}

internal fun ImageProxy.scanAreaBitmap(scanArea: RectF): Bitmap {
    val original = toBitmap()
    val upright = if (imageInfo.rotationDegrees == 0) original else Bitmap.createBitmap(
        original,
        0,
        0,
        original.width,
        original.height,
        Matrix().apply { postRotate(imageInfo.rotationDegrees.toFloat()) },
        true,
    )
    val crop = rotatedCropRect()
    val left = floor(crop.left + scanArea.left * crop.width()).toInt().coerceIn(0, upright.width - 1)
    val top = floor(crop.top + scanArea.top * crop.height()).toInt().coerceIn(0, upright.height - 1)
    val right = ceil(crop.left + scanArea.right * crop.width()).toInt().coerceIn(left + 1, upright.width)
    val bottom = ceil(crop.top + scanArea.bottom * crop.height()).toInt().coerceIn(top + 1, upright.height)
    return Bitmap.createBitmap(upright, left, top, right - left, bottom - top)
}
