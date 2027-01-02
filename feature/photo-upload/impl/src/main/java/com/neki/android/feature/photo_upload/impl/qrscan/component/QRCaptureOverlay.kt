package com.neki.android.feature.photo_upload.impl.qrscan.component

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap

/** Plays the success animation once, then reports completion. */
@Composable
internal fun QRCaptureOverlay(
    scanImage: Bitmap?,
    highlightArea: RectF,
    scanArea: RectF,
    onAnimationFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val emphasis = remember { Animatable(0f) }
    val flashAlpha = remember { Animatable(0f) }
    val currentOnAnimationFinished by rememberUpdatedState(onAnimationFinished)
    LaunchedEffect(Unit) {
        emphasis.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
        flashAlpha.snapTo(0.35f)
        flashAlpha.animateTo(0f, tween(100))
        currentOnAnimationFinished()
    }
    QRScanGuide(
        scanArea = scanArea,
        candidateArea = highlightArea,
        emphasis = emphasis.value,
        flashAlpha = flashAlpha.value,
        scanImage = scanImage?.asImageBitmap(),
        modifier = modifier,
    )
}
