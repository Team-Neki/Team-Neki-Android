package com.neki.android.feature.photo_upload.impl.qrscan.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
internal fun QRFocusIndicator(
    position: Offset,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale = remember { Animatable(1.25f) }
    val opacity = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        scale.animateTo(1f, tween(160))
        delay(320)
        opacity.animateTo(0f, tween(200))
        onFinished()
    }

    Canvas(modifier = modifier) {
        val margin = 3.dp.toPx()
        val maximumSide = minOf(60.dp.toPx(), size.minDimension - 2 * margin)
        if (maximumSide <= 0f) return@Canvas
        val inset = maximumSide / 2 + margin
        val center = Offset(
            x = position.x.coerceIn(inset, size.width - inset),
            y = position.y.coerceIn(inset, size.height - inset),
        )
        val side = maximumSide * scale.value / 1.25f
        val topLeft = center - Offset(side / 2, side / 2)
        val bounds = Size(side, side)
        val radius = CornerRadius(6.dp.toPx())

        drawRoundRect(
            color = Color.Black.copy(alpha = 0.55f * opacity.value),
            topLeft = topLeft,
            size = bounds,
            cornerRadius = radius,
            style = Stroke(4.dp.toPx()),
        )
        drawRoundRect(
            color = Color.White.copy(alpha = opacity.value),
            topLeft = topLeft,
            size = bounds,
            cornerRadius = radius,
            style = Stroke(2.dp.toPx()),
        )
    }
}
