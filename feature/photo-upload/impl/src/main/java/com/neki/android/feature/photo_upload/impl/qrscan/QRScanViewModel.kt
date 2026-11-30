package com.neki.android.feature.photo_upload.impl.qrscan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neki.android.core.common.coroutine.di.ApplicationScope
import com.neki.android.core.dataapi.repository.DiscordWebhookRepository
import com.neki.android.core.dataapi.repository.QrDumpRepository
import com.neki.android.core.ui.MviIntentStore
import com.neki.android.core.ui.mviIntentStore
import com.neki.android.feature.photo_upload.impl.qrscan.util.QRUrlMatcher
import com.neki.android.feature.photo_upload.impl.qrscan.util.QrHtmlCapture
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import timber.log.Timber

@HiltViewModel
internal class QRScanViewModel @Inject constructor(
    private val discordWebhookRepository: DiscordWebhookRepository,
    private val qrDumpRepository: QrDumpRepository,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {

    private var webViewEnteredUrl: String? = null
    private var imageDetected: Boolean = false
    private var isDownloadRequiredBrand: Boolean = false
    private val loggedUnsupportedUrls = mutableSetOf<String>()
    private val capturedQrUrls = ConcurrentHashMap.newKeySet<String>()
    private val qrDumpInProgress = AtomicBoolean(false)

    val store: MviIntentStore<QRScanState, QRScanIntent, QRScanSideEffect> =
        mviIntentStore(
            initialState = QRScanState(),
            onIntent = ::onIntent,
        )

    private fun onIntent(
        intent: QRScanIntent,
        state: QRScanState,
        reduce: (QRScanState.() -> QRScanState) -> Unit,
        postSideEffect: (QRScanSideEffect) -> Unit,
    ) {
        when (intent) {
            QRScanIntent.RequestCameraPermission -> postSideEffect(QRScanSideEffect.RequestCameraPermission)
            QRScanIntent.GrantCameraPermission -> reduce { copy(isCameraPermissionGranted = true) }
            QRScanIntent.DenyCameraPermissionOnce -> reduce {
                copy(
                    isPermissionRationaleDialogShown = true,
                    isCameraPermissionGranted = false,
                )
            }

            QRScanIntent.DenyCameraPermissionPermanent -> reduce {
                copy(
                    isOpenAppSettingDialogShown = true,
                    isCameraPermissionGranted = false,
                )
            }

            QRScanIntent.DismissPermissionRationaleDialog -> reduce { copy(isPermissionRationaleDialogShown = false) }
            QRScanIntent.ClickPermissionRationaleDialogCancel -> {
                reduce { copy(isPermissionRationaleDialogShown = false) }
                postSideEffect(QRScanSideEffect.NavigateBack)
            }

            QRScanIntent.ClickPermissionRationaleDialogConfirm -> {
                reduce { copy(isPermissionRationaleDialogShown = false) }
                postSideEffect(QRScanSideEffect.RequestCameraPermission)
            }

            QRScanIntent.DismissOpenAppSettingDialog -> reduce { copy(isOpenAppSettingDialogShown = false) }
            QRScanIntent.ClickOpenAppSettingDialogCancel -> {
                reduce { copy(isOpenAppSettingDialogShown = false) }
                postSideEffect(QRScanSideEffect.NavigateBack)
            }

            QRScanIntent.ClickOpenAppSettingDialogConfirm -> {
                reduce { copy(isOpenAppSettingDialogShown = false) }
                postSideEffect(QRScanSideEffect.MoveAppSettings)
            }

            QRScanIntent.ToggleTorch -> reduce { copy(isTorchEnabled = !this.isTorchEnabled) }
            QRScanIntent.ClickCloseQRScan -> postSideEffect(QRScanSideEffect.NavigateBack)
            is QRScanIntent.ScanQRCode -> {
                if (state.isUnSupportedBrandDialogShown || state.isDownloadNeededDialogShown || state.viewType != QRScanViewType.QR_SCAN) return
                val scannedUrl = intent.scannedUrl

                if (isSupportedBrand(scannedUrl)) {
                    if (isShouldFirstDownloadBrand(scannedUrl)) {
                        isDownloadRequiredBrand = true
                        reduce {
                            copy(
                                scannedUrl = intent.scannedUrl,
                                isDownloadNeededDialogShown = true,
                            )
                        }
                    } else {
                        webViewEnteredUrl = scannedUrl
                        reduce {
                            copy(
                                scannedUrl = intent.scannedUrl,
                                viewType = QRScanViewType.WEB_VIEW,
                            )
                        }
                    }
                } else {
                    if (loggedUnsupportedUrls.add(scannedUrl)) {
                        viewModelScope.launch {
                            discordWebhookRepository.logUnsupportedBrandQR(scannedUrl)
                        }
                    }
                    reduce { copy(isUnSupportedBrandDialogShown = true) }
                    performQrHtmlCapture(scannedUrl, reduce)
                }
            }

            is QRScanIntent.CaptureQrHtml -> handleCapturedQrHtml(intent, state, reduce)

            is QRScanIntent.SetViewType -> {
                reduce { copy(viewType = intent.viewType) }
                postSideEffect(QRScanSideEffect.ShowToast("QR코드를 인식하지 못했습니다."))
            }

            is QRScanIntent.DetectImageUrl -> {
                imageDetected = true
                postSideEffect(QRScanSideEffect.SetQRScannedResult(intent.imageUrl))
            }

            QRScanIntent.WebViewError -> {
                webViewEnteredUrl = null
                imageDetected = false
                isDownloadRequiredBrand = false
                reduce {
                    copy(
                        viewType = QRScanViewType.QR_SCAN,
                        scannedUrl = null,
                    )
                }
                postSideEffect(QRScanSideEffect.ShowToast("만료되었거나 유효하지 않은 QR코드입니다."))
            }

            QRScanIntent.DismissShouldDownloadDialog -> reduce { copy(isDownloadNeededDialogShown = false) }
            QRScanIntent.ClickGoDownload -> reduce {
                copy(
                    viewType = QRScanViewType.WEB_VIEW,
                    isDownloadNeededDialogShown = false,
                )
            }

            QRScanIntent.DismissUnSupportedBrandDialog -> reduce { copy(isUnSupportedBrandDialogShown = false) }
            QRScanIntent.ClickUploadGallery -> postSideEffect(QRScanSideEffect.SetOpenGalleryResult)
            QRScanIntent.ClickProposeBrand -> postSideEffect(QRScanSideEffect.OpenBrandProposalUrl)
        }
    }

    private fun performQrHtmlCapture(sourceUrl: String, reduce: (QRScanState.() -> QRScanState) -> Unit) {
        if (!QrHtmlCapture.isHttpUrl(sourceUrl) || sourceUrl in capturedQrUrls || !qrDumpInProgress.compareAndSet(false, true)) return
        capturedQrUrls.add(sourceUrl)
        Timber.tag("QrDump").d("HTML capture started: host=%s", URI(sourceUrl).host)
        reduce { copy(qrDumpUrl = sourceUrl) }
    }

    private fun handleCapturedQrHtml(
        intent: QRScanIntent.CaptureQrHtml,
        state: QRScanState,
        reduce: (QRScanState.() -> QRScanState) -> Unit,
    ) {
        if (state.qrDumpUrl != intent.sourceUrl) return
        reduce { copy(qrDumpUrl = null) }
        val html = intent.html
        if (html.isNullOrBlank()) {
            capturedQrUrls.remove(intent.sourceUrl)
            qrDumpInProgress.set(false)
            return
        }
        Timber.tag("QrDump").d("HTML captured")
        applicationScope.launch {
            var uploaded = false
            try {
                qrDumpRepository.uploadHtml(intent.sourceUrl, html)
                    .onSuccess {
                        uploaded = true
                        Timber.tag("QrDump").d("HTML upload completed")
                    }
                    .onFailure { Timber.tag("QrDump").w("HTML upload failed: %s", it.javaClass.simpleName) }
            } finally {
                if (!uploaded) capturedQrUrls.remove(intent.sourceUrl)
                qrDumpInProgress.set(false)
            }
            if (uploaded) {
                discordWebhookRepository.logQrHtmlUploadSuccess(intent.sourceUrl)
            } else {
                discordWebhookRepository.logQrHtmlUploadFailure(intent.sourceUrl)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        val url = webViewEnteredUrl
        if (url != null && !imageDetected && !isDownloadRequiredBrand) {
            applicationScope.launch {
                discordWebhookRepository.logWebViewExitWithoutImage(url)
            }
        }
    }

    private fun isSupportedBrand(url: String): Boolean {
        return QRUrlMatcher.isSupportedBrand(url)
    }

    private fun isShouldFirstDownloadBrand(url: String): Boolean {
        return QRUrlMatcher.isFirstDownloadRequired(url)
    }
}
