package com.neki.android.feature.archive.impl.photo_detail

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.kakao.sdk.share.ShareClient
import com.kakao.sdk.template.model.Button
import com.kakao.sdk.template.model.Content
import com.kakao.sdk.template.model.FeedTemplate
import com.kakao.sdk.template.model.Link
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class KakaoTalkShareException : Exception()

internal suspend fun createKakaoTalkShareIntent(
    context: Context,
    share: PhotoDetailSideEffect.LaunchKakaoTalkShare,
): Intent = suspendCancellableCoroutine { continuation ->
    val link = Link(webUrl = share.link.url, mobileWebUrl = share.link.url)
    // Keep the environment query when routing the preview through the share web host.
    val imageUrl = share.link.url.toUri().buildUpon()
        .path("/share")
        .appendPath(share.link.token)
        .build()
        .toString()
    val hasImageSize = (share.width ?: 0) > 0 && (share.height ?: 0) > 0
    val template = FeedTemplate(
        content = Content(
            title = "친구가 네컷 사진을 공유했어요",
            description = "NEKI에서 7일 동안 볼 수 있어요",
            imageUrl = imageUrl,
            imageWidth = share.width.takeIf { hasImageSize },
            imageHeight = share.height.takeIf { hasImageSize },
            link = link,
        ),
        buttons = listOf(Button("사진 보기", link)),
    )

    ShareClient.instance.shareDefault(context, template) { result, error ->
        if (result != null && error == null) {
            continuation.resume(result.intent)
        } else {
            continuation.resumeWithException(KakaoTalkShareException())
        }
    }
}
