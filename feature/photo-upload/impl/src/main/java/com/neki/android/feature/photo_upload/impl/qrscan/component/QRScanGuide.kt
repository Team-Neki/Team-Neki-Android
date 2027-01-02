package com.neki.android.feature.photo_upload.impl.qrscan.component

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.neki.android.core.designsystem.ComponentPreview
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.feature.photo_upload.impl.qrscan.const.QRScanConst
import kotlin.math.roundToInt

@Composable
internal fun QRScanGuide(
    scanArea: RectF?,
    modifier: Modifier = Modifier,
    candidateArea: RectF? = null,
    emphasis: Float = 0f,
    flashAlpha: Float = 0f,
    scanImage: ImageBitmap? = null,
) {
    Canvas(modifier = modifier) {
        val dimColor = Color(QRScanConst.DIM_COLOR)
        if (scanArea == null || scanArea.isEmpty) {
            drawRect(dimColor)
            return@Canvas
        }

        val start = scanArea.toCanvasRect(size)
        val window = candidateArea?.let { lerp(start, it.toCanvasRect(size), emphasis) } ?: start
        val shortestSide = minOf(window.width, window.height)
        val radius = minOf(QRScanConst.FRAME_CORNER_RADIUS.dp.toPx(), shortestSide / 4)
        val roundedWindow = RoundRect(window, CornerRadius(radius))
        val outline = Path().apply { addRoundRect(roundedWindow) }
        if (scanImage != null) {
            // Keep the captured pixels in their original position as the visible window shrinks.
            clipPath(outline) {
                drawImage(
                    image = scanImage,
                    dstOffset = IntOffset(start.left.roundToInt(), start.top.roundToInt()),
                    dstSize = IntSize(start.width.roundToInt(), start.height.roundToInt()),
                )
            }
        }
        val mask = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset.Zero, size))
            addRoundRect(roundedWindow)
        }
        drawPath(mask, dimColor)
        if (flashAlpha > 0f) drawPath(outline, Color.White, alpha = flashAlpha)

        val strokeWidth = minOf(QRScanConst.FRAME_STROKE_WIDTH.dp.toPx(), shortestSide / 16).coerceAtLeast(1.dp.toPx())
        val cornerLength = minOf(QRScanConst.FRAME_CORNER_LENGTH.dp.toPx(), shortestSide / 3)
        drawGuideCorners(window, radius, strokeWidth, cornerLength)
    }
}

private fun RectF.toCanvasRect(canvasSize: Size): Rect = Rect(
    left * canvasSize.width,
    top * canvasSize.height,
    right * canvasSize.width,
    bottom * canvasSize.height,
)

private fun DrawScope.drawGuideCorners(window: Rect, radius: Float, strokeWidth: Float, length: Float) {
    val stroke = Stroke(strokeWidth)
    // 테두리가 카메라 영역을 덮지 않도록 선 전체를 window 바깥에 그린다.
    val halfStroke = strokeWidth / 2
    val outline = Path().apply { addRoundRect(RoundRect(window.inflate(halfStroke), CornerRadius(radius + halfStroke))) }
    val left = window.left - strokeWidth
    val top = window.top - strokeWidth
    val right = window.right + strokeWidth
    val bottom = window.bottom + strokeWidth

    clipRect(left, top, window.left + length, window.top + length) { drawPath(outline, Color.White, style = stroke) }
    clipRect(window.right - length, top, right, window.top + length) { drawPath(outline, Color.White, style = stroke) }
    clipRect(left, window.bottom - length, window.left + length, bottom) { drawPath(outline, Color.White, style = stroke) }
    clipRect(window.right - length, window.bottom - length, right, bottom) { drawPath(outline, Color.White, style = stroke) }
}

@ComponentPreview
@Composable
private fun QRScanGuidePreview() {
    NekiTheme {
        QRScanGuide(
            scanArea = RectF(0.08f, 0.08f, 0.92f, 0.92f),
            candidateArea = RectF(0.17f, 0.45f, 0.37f, 0.65f),
            emphasis = 1f,
            modifier = Modifier.size(320.dp).background(Color(0xFF888C92)),
        )
    }
}
