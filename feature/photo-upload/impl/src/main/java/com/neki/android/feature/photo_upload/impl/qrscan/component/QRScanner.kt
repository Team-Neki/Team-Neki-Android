package com.neki.android.feature.photo_upload.impl.qrscan.component

import android.graphics.Bitmap
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.util.Size
import android.view.Surface
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.viewfinder.compose.MutableCoordinateTransformer
import androidx.camera.viewfinder.core.ImplementationMode
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.feature.photo_upload.impl.qrscan.util.QRImageAnalyzer
import com.neki.android.feature.photo_upload.impl.qrscan.util.QRCaptureController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import timber.log.Timber
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
internal fun QRScanner(
    modifier: Modifier = Modifier,
    isTorchEnabled: Boolean = false,
    isScanEnabled: Boolean = true,
    scanArea: RectF? = null,
    onQRCodeScanned: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var controller by remember { mutableStateOf<QRCaptureController?>(null) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    val displayRotation = rememberDisplayRotation()
    var scanSuccess by remember { mutableStateOf<ScanSuccess?>(null) }
    val currentIsScanEnabled by rememberUpdatedState(isScanEnabled)
    val currentScanArea by rememberUpdatedState(scanArea)

    val surfaceRequests = remember { MutableStateFlow<SurfaceRequest?>(null) }
    val surfaceRequest by surfaceRequests.collectAsState(initial = null)
    var focusTap by remember(controller, surfaceRequest) {
        mutableStateOf<FocusTap?>(null)
    }

    val coordinateTransformer = remember { MutableCoordinateTransformer() }

    LaunchedEffect(isScanEnabled) {
        // 성공 후 안내 다이얼로그가 뜨면, 닫은 뒤 이어서 스캔할 수 있게 성공 상태를 비운다.
        if (!isScanEnabled) scanSuccess = null
    }

    LaunchedEffect(lifecycleOwner, viewSize, displayRotation) {
        scanSuccess = null
        if (viewSize.width <= 0 || viewSize.height <= 0) return@LaunchedEffect
        val sessionSize = viewSize
        var provider: ProcessCameraProvider? = null
        var sessionActive = true
        val preview = Preview.Builder().setTargetRotation(displayRotation).build().apply {
            setSurfaceProvider { req ->
                if (sessionActive) surfaceRequests.value = req else req.willNotProvideSurface()
            }
        }
        val imageAnalyzer = ImageAnalysis.Builder()
            .setTargetRotation(displayRotation)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(Size(1920, 1080), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER),
                    )
                    .build(),
            )
            .build()
        try {
            provider = ProcessCameraProvider.awaitInstance(context)
            val boundCamera = provider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                UseCaseGroup.Builder()
                    .addUseCase(preview)
                    .addUseCase(imageAnalyzer)
                    .setViewPort(
                        ViewPort.Builder(Rational(sessionSize.width, sessionSize.height), displayRotation)
                            .setScaleType(ViewPort.FILL_CENTER)
                            .build(),
                    )
                    .build(),
            )
            val mainExecutor = ContextCompat.getMainExecutor(context)
            val sessionController = QRCaptureController(
                camera = boundCamera,
                scope = this,
                onCaptured = { url, image, area -> scanSuccess = ScanSuccess(url, image, area) },
            )
            val analyzer = QRImageAnalyzer(
                canAnalyze = { sessionActive && currentIsScanEnabled && scanSuccess == null },
                onFrame = { barcodes, image ->
                    val area = currentScanArea ?: return@QRImageAnalyzer false
                    sessionController.tryCapture(barcodes, image, area) { bounds ->
                        surfaceRequests.value?.let { request ->
                            focusAction(
                                Offset(bounds.centerX() * sessionSize.width, bounds.centerY() * sessionSize.height),
                                request,
                                coordinateTransformer,
                            )
                        }
                    }
                },
            )
            try {
                controller = sessionController
                imageAnalyzer.setAnalyzer(mainExecutor, analyzer)
                awaitCancellation()
            } finally {
                controller = null
                imageAnalyzer.clearAnalyzer()
                analyzer.close()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.e(error, "QR camera setup failed")
        } finally {
            sessionActive = false
            provider?.unbind(preview, imageAnalyzer)
            surfaceRequests.value = null
        }
    }

    // 재연결 시 같은 Camera가 재사용될 수 있어, 세션마다 새로 만드는 controller를 key로 쓴다.
    LaunchedEffect(isTorchEnabled, controller) {
        controller?.camera?.cameraControl?.enableTorch(isTorchEnabled)
    }

    Box(modifier = modifier.onSizeChanged { viewSize = it }) {
        surfaceRequest?.let { req ->
            CameraXViewfinder(
                surfaceRequest = req,
                implementationMode = ImplementationMode.EXTERNAL,
                coordinateTransformer = coordinateTransformer,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(controller, req) {
                        // Tap-to-focus
                        detectTapGestures { offset ->
                            val isInGuide = currentScanArea?.contains(offset.x / size.width, offset.y / size.height) == true
                            if (!isInGuide) return@detectTapGestures
                            val cam = controller?.camera ?: return@detectTapGestures
                            cam.cameraControl.startFocusAndMetering(focusAction(offset, req, coordinateTransformer))
                            focusTap = FocusTap(offset)
                        }
                    }
                    .pointerInput(controller, req) {
                        // Pinch-to-zoom
                        detectTransformGestures { _, _, zoom, _ ->
                            if (zoom == 1f) return@detectTransformGestures
                            val cam = controller?.camera ?: return@detectTransformGestures
                            val zoomState = cam.cameraInfo.zoomState.value ?: return@detectTransformGestures

                            val newRatio = (zoomState.zoomRatio * zoom).coerceIn(
                                zoomState.minZoomRatio,
                                zoomState.maxZoomRatio,
                            )

                            focusTap = null
                            controller?.onManualZoom(newRatio)
                        }
                    }
                    .pointerInput(controller) {
                        // detectTransformGestures has no end callback
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                } while (event.changes.any { it.pressed })
                            } finally {
                                controller?.onManualZoomFinished()
                            }
                        }
                    },
            )
        }
        val success = scanSuccess
        if (success != null && isScanEnabled && scanArea != null) {
            QRCaptureOverlay(
                scanImage = success.image,
                highlightArea = success.highlightArea,
                scanArea = scanArea,
                onAnimationFinished = { onQRCodeScanned(success.url) },
                modifier = Modifier.matchParentSize(),
            )
        } else {
            QRScanGuide(scanArea = scanArea, modifier = Modifier.matchParentSize())
        }
        focusTap?.let { tap ->
            key(tap) {
                QRFocusIndicator(
                    position = tap.position,
                    modifier = Modifier.matchParentSize(),
                    onFinished = { if (focusTap === tap) focusTap = null },
                )
            }
        }
    }
}

private class FocusTap(val position: Offset)

private class ScanSuccess(val url: String, val image: Bitmap?, val highlightArea: RectF)

private fun focusAction(
    offset: Offset,
    request: SurfaceRequest,
    transformer: MutableCoordinateTransformer,
): FocusMeteringAction {
    val surfacePoint = with(transformer) { offset.transform() }
    val factory = SurfaceOrientedMeteringPointFactory(
        request.resolution.width.toFloat(),
        request.resolution.height.toFloat(),
    )
    return FocusMeteringAction.Builder(
        factory.createPoint(surfacePoint.x, surfacePoint.y),
        FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
    ).setAutoCancelDuration(2, TimeUnit.SECONDS).build()
}

@Composable
private fun rememberDisplayRotation(): Int {
    val view = LocalView.current
    val context = LocalContext.current
    var rotation by remember { mutableStateOf(view.display?.rotation ?: Surface.ROTATION_0) }
    DisposableEffect(context, view) {
        val manager = context.getSystemService(DisplayManager::class.java)
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                val display = view.display
                if (display != null && displayId == display.displayId) rotation = display.rotation
            }
        }
        manager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose { manager.unregisterDisplayListener(listener) }
    }
    return rotation
}

@com.neki.android.core.designsystem.ComponentPreview
@Composable
private fun QRScannerPreview() {
    NekiTheme {
        QRScanner()
    }
}
