package com.neki.android.feature.photo_upload.impl.qrscan.util

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.camera.core.Camera
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/** Live decoding determines success; the retained frame is used only for its success animation. */
internal class QRCaptureController(
    val camera: Camera,
    private val scope: CoroutineScope,
    private val onCaptured: (url: String, scanImage: Bitmap?, highlightArea: RectF) -> Unit,
) {
    private var isManualZooming = false
    private var isAutoFocusPending = true

    fun tryCapture(
        barcodes: List<QRDetectedBarcode>,
        image: ImageProxy,
        scanArea: RectF,
        focusAction: (RectF) -> FocusMeteringAction?,
    ): Boolean {
        val target = selectCandidate(barcodes, scanArea) ?: return false
        val url = target.url
        if (url == null) {
            if (!isAutoFocusPending || isManualZooming) return false
            val action = focusAction(target.bounds) ?: return false
            isAutoFocusPending = false
            if (camera.cameraInfo.isFocusMeteringSupported(action)) {
                camera.cameraControl.startFocusAndMetering(action)
            }
            return false
        }
        val highlightArea = target.bounds.squareWithin(scanArea)
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val scanImage = try {
                withContext(Dispatchers.Default) { image.scanAreaBitmap(scanArea) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // URL은 이미 해독됐으므로 정지 이미지 없이 성공 연출을 이어간다.
                Timber.e(error, "QR frame copy failed")
                null
            } finally {
                image.close()
            }
            onCaptured(url, scanImage, highlightArea)
        }
        return true
    }

    private fun selectCandidate(barcodes: List<QRDetectedBarcode>, scanArea: RectF): QRDetectedBarcode? =
        barcodes
            .filter { !it.bounds.isEmpty && scanArea.contains(it.bounds.centerX(), it.bounds.centerY()) }
            .minWithOrNull(
                compareBy(
                    { it.url == null },
                    {
                        val dx = (it.bounds.centerX() - scanArea.centerX()) / scanArea.width()
                        val dy = (it.bounds.centerY() - scanArea.centerY()) / scanArea.height()
                        dx * dx + dy * dy
                    },
                ),
            )

    fun onManualFocus(action: FocusMeteringAction) {
        isAutoFocusPending = false
        camera.cameraControl.startFocusAndMetering(action)
    }

    fun onManualZoom(ratio: Float) {
        if (!isManualZooming) {
            isManualZooming = true
            camera.cameraControl.cancelFocusAndMetering()
        }
        camera.cameraControl.setZoomRatio(ratio)
    }

    fun onManualZoomFinished() {
        if (!isManualZooming) return
        isManualZooming = false
        isAutoFocusPending = true
    }
}
