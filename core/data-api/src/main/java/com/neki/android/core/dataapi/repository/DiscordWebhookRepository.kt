package com.neki.android.core.dataapi.repository

interface DiscordWebhookRepository {
    suspend fun logUnsupportedBrandQR(scannedUrl: String)
    suspend fun logWebViewExitWithoutImage(scannedUrl: String)
    suspend fun logQrHtmlUploadSuccess(scannedUrl: String)
    suspend fun logQrHtmlUploadFailure(scannedUrl: String)
}
