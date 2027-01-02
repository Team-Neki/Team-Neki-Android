package com.neki.android.feature.photo_upload.impl.qrscan.util

import android.graphics.RectF
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import timber.log.Timber

internal class QRImageAnalyzer(
    private val canAnalyze: () -> Boolean,
    private val onFrame: (List<QRDetectedBarcode>, ImageProxy) -> Boolean,
) : ImageAnalysis.Analyzer, AutoCloseable {
    private val qrScannerOptions: BarcodeScannerOptions = BarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .enableAllPotentialBarcodes()
        .build()

    private val scanner = BarcodeScanning.getClient(qrScannerOptions)

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = if (canAnalyze()) imageProxy.image else null
        if (mediaImage == null) {
            imageProxy.close()
            return
        }
        try {
            val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
            val crop = imageProxy.rotatedCropRect()
            scanner.process(inputImage).addOnCompleteListener { task ->
                var transferred = false
                try {
                    if (crop.isEmpty) return@addOnCompleteListener
                    if (!task.isSuccessful) {
                        Timber.e(task.exception, "Barcode scanning failed")
                        return@addOnCompleteListener
                    }
                    val detected = task.result.mapNotNull { barcode ->
                        val bounds = barcode.boundingBox ?: return@mapNotNull null
                        val url = barcode.url?.url?.takeIf { barcode.valueType == Barcode.TYPE_URL && it.isNotEmpty() }
                        // 이미 읽은 비 URL QR은 자동 초점 후보에서 제외한다.
                        if (url == null && barcode.rawValue != null) return@mapNotNull null
                        QRDetectedBarcode(bounds = RectF(bounds).relativeTo(crop), url = url)
                    }
                    transferred = onFrame(detected, imageProxy)
                } finally {
                    if (!transferred) imageProxy.close()
                }
            }
        } catch (error: Exception) {
            Timber.e(error, "Barcode analysis could not start")
            imageProxy.close()
        }
    }

    override fun close() {
        scanner.close()
    }
}
