package com.neki.android.core.data.repository.impl

import com.neki.android.core.data.remote.qualifier.WebhookHttpClient
import com.neki.android.core.data.util.runSuspendCatching
import com.neki.android.core.dataapi.repository.DiscordWebhookRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

class DiscordWebhookRepositoryImpl @Inject constructor(
    @WebhookHttpClient private val client: HttpClient,
) : DiscordWebhookRepository {

    override suspend fun logUnsupportedBrandQR(scannedUrl: String) {
        sendEmbed(
            description = "지원하지 않는 브랜드의 QR 코드가 스캔되었습니다.",
            color = 15548997,
            scannedUrl = scannedUrl,
        )
    }

    override suspend fun logWebViewExitWithoutImage(scannedUrl: String) {
        sendEmbed(
            description = "지원 브랜드 QR로 WebView에 진입했으나, 이미지 URL을 감지하지 못한 채 이탈했습니다.",
            color = 16776960,
            scannedUrl = scannedUrl,
        )
    }

    override suspend fun logQrHtmlUploadSuccess(scannedUrl: String) {
        sendEmbed(
            title = "QR HTML 업로드 완료 [Android]",
            description = "미지원 QR 페이지의 HTML을 S3에 저장했습니다.",
            color = 5763719,
            scannedUrl = scannedUrl,
        )
    }

    override suspend fun logQrHtmlUploadFailure(scannedUrl: String) {
        sendEmbed(
            title = "QR HTML 업로드 실패 [Android]",
            description = "미지원 QR 페이지의 HTML을 S3에 업로드하지 못했습니다.",
            color = 15548997,
            scannedUrl = scannedUrl,
        )
    }

    private suspend fun sendEmbed(
        description: String,
        color: Int,
        scannedUrl: String,
        title: String = "🚨 미지원 QR 코드 스캔 감지  [Android]",
    ) {
        val timestamp = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        val displayUrl = if (scannedUrl.length <= EMBED_FIELD_VALUE_LIMIT) {
            scannedUrl
        } else {
            scannedUrl.take(EMBED_FIELD_VALUE_LIMIT - 1).trimEnd { it.isHighSurrogate() } + "…"
        }
        val payload = """
            {
                "embeds": [{
                    "title": ${Json.encodeToString(title)},
                    "description": ${Json.encodeToString(description)},
                    "color": $color,
                    "fields": [
                        {"name": "URL", "value": ${Json.encodeToString(displayUrl)}, "inline": false}
                    ],
                    "timestamp": "$timestamp"
                }]
            }
        """.trimIndent()

        runSuspendCatching {
            val response = client.post("") {
                setBody(payload)
            }
            if (!response.status.isSuccess()) {
                Timber.w("Discord webhook 전송 실패: HTTP %d", response.status.value)
            }
        }.onFailure { e ->
            Timber.w("Discord webhook 전송 실패: %s", e.javaClass.simpleName)
        }
    }

    private companion object {
        const val EMBED_FIELD_VALUE_LIMIT = 1024
    }
}
