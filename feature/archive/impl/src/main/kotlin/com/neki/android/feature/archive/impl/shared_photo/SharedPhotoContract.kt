package com.neki.android.feature.archive.impl.shared_photo

import com.neki.android.core.model.AlbumPreview
import com.neki.android.core.model.SharedPhoto

internal sealed interface SharedPhotoState {
    data object Loading : SharedPhotoState
    data class Loaded(
        val photo: SharedPhoto,
        val isSaving: Boolean = false,
        val isSaved: Boolean = false,
        val showSaveOptions: Boolean = false,
        val albumSelectionId: String? = null,
    ) : SharedPhotoState
    data object Unavailable : SharedPhotoState
    data object LoadFailed : SharedPhotoState
}

internal sealed interface SharedPhotoIntent {
    class OpenLink(val token: String?, val requestId: String?) : SharedPhotoIntent
    class RequestSave(val isLoggedIn: Boolean) : SharedPhotoIntent
    data object DismissSaveOptions : SharedPhotoIntent
    data object SaveWithoutAlbum : SharedPhotoIntent
    data object ChooseAlbum : SharedPhotoIntent
    class SaveInAlbum(val requestId: String, val album: AlbumPreview) : SharedPhotoIntent
    data object Retry : SharedPhotoIntent
    data object Back : SharedPhotoIntent
}

internal sealed interface SharedPhotoEffect {
    data object NavigateBack : SharedPhotoEffect
    data object NavigateToLogin : SharedPhotoEffect
    class NavigateToSelectAlbum(val requestId: String) : SharedPhotoEffect
    class NotifySaveResult(
        val requestId: String,
        val saved: Boolean,
        val savedAlbum: AlbumPreview?,
    ) : SharedPhotoEffect
}
