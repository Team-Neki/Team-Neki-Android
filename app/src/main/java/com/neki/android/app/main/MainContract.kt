package com.neki.android.app.main

import android.net.Uri
import com.neki.android.feature.select_album.api.SelectAlbumAction
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

data class MainState(
    val isLoading: Boolean = false,
    val isShowAddPhotoMenu: Boolean = false,
    val isShowSelectWithAlbumDialog: Boolean = false,
    val selectedUris: ImmutableList<Uri> = persistentListOf(),
    val scannedImageUrl: String? = null,
) {
    @Deprecated("Use isShowAddPhotoMenu.", ReplaceWith("isShowAddPhotoMenu"))
    val isShowAddPhotoBottomSheet: Boolean
        get() = isShowAddPhotoMenu
}

sealed interface MainIntent {
    data object EnterMainScreen : MainIntent
    data object ShowAddPhotoMenu : MainIntent
    data object DismissAddPhotoMenu : MainIntent

    @Deprecated("Use DismissAddPhotoMenu.", ReplaceWith("MainIntent.DismissAddPhotoMenu"))
    data object DismissAddPhotoBottomSheet : MainIntent

    data object ClickQRScan : MainIntent
    data object ClickGalleryUpload : MainIntent
    data class SelectGalleryImage(val uris: List<Uri>) : MainIntent
    data class ShareImageReceived(val uris: List<Uri>) : MainIntent
    data class QRCodeScanned(val imageUrl: String) : MainIntent
    data object DismissSelectWithAlbumDialog : MainIntent
    data object ClickUploadWithAlbum : MainIntent
    data object ClickUploadWithoutAlbum : MainIntent
}

sealed interface MainSideEffect {
    data object NavigateToQRScan : MainSideEffect
    data object OpenGallery : MainSideEffect
    data class NavigateToSelectAlbum(val action: SelectAlbumAction) : MainSideEffect
    data class ShowToast(val message: String) : MainSideEffect
    data object RefreshArchive : MainSideEffect
}
