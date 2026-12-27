package com.neki.android.feature.archive.impl.main

import androidx.compose.foundation.text.input.TextFieldState
import com.neki.android.core.common.permission.NotificationGuideType
import com.neki.android.core.model.AlbumPreview
import com.neki.android.core.model.Photo
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

data class ArchiveMainState(
    val isLoading: Boolean = false,
    val isFirstEntered: Boolean = false,
    val favoriteAlbum: AlbumPreview = AlbumPreview(title = "즐겨찾는사진"),
    val albums: ImmutableList<AlbumPreview> = persistentListOf(),
    val recentPhotos: ImmutableList<Photo> = persistentListOf(),
    val isShowAddAlbumBottomSheet: Boolean = false,
    val albumNameTextState: TextFieldState = TextFieldState(),
    val showCollaborationIntro: Boolean = false,
    val notificationGuideType: NotificationGuideType? = null,
    val showNotificationPermissionDeniedDialog: Boolean = false,
    val isNotificationDeniedDialogFromGuide: Boolean = false,
)

sealed interface ArchiveMainIntent {
    data object EnterArchiveMainScreen : ArchiveMainIntent
    data object RefreshArchiveMain : ArchiveMainIntent
    data object ClickScreen : ArchiveMainIntent
    data object ClickAddPhoto : ArchiveMainIntent

    // TopBar Intent
    data object DismissToolTipPopup : ArchiveMainIntent
    data object ClickQRScanIcon : ArchiveMainIntent
    data object ClickNotificationIcon : ArchiveMainIntent

    // Notification Permission Intent
    data object RequestedNotificationPermission : ArchiveMainIntent
    data object GrantNotificationPermission : ArchiveMainIntent
    data object DenyNotificationPermissionPermanent : ArchiveMainIntent
    data object DismissNotificationPermissionDialog : ArchiveMainIntent
    data object ClickMoveToNotificationAppSettings : ArchiveMainIntent

    // Album Intent
    data object ClickAllAlbumText : ArchiveMainIntent
    data object ClickFavoriteAlbum : ArchiveMainIntent
    data class ClickAlbumItem(val albumId: Long, val albumTitle: String) : ArchiveMainIntent
    data object ClickAddAlbum : ArchiveMainIntent

    // Photo Intent
    data object ClickAllPhotoText : ArchiveMainIntent
    data class ClickPhotoItem(val photo: Photo, val index: Int) : ArchiveMainIntent
    data class ClickFavoriteIcon(val photo: Photo) : ArchiveMainIntent

    // Add Album BottomSheet Intent
    data object DismissAddAlbumBottomSheet : ArchiveMainIntent
    data object ClickAddAlbumButton : ArchiveMainIntent

    // Notification Guide Intent
    data class CheckNotificationGuide(
        val isNotificationGranted: Boolean,
        val shouldShowNotificationRationale: Boolean,
        val appVersionCode: Long,
        val isAppUpdated: Boolean,
    ) : ArchiveMainIntent
    data object DismissCollaborationIntro : ArchiveMainIntent
    data object OpenCollaborationFromIntro : ArchiveMainIntent
    data class RequestNotificationsFromCollaborationIntro(
        val isGranted: Boolean,
        val shouldShowRationale: Boolean,
    ) : ArchiveMainIntent

    data object ClickNotificationGuideConfirm : ArchiveMainIntent
    data object DismissNotificationGuide : ArchiveMainIntent
    data class CompleteNotificationGuidePermission(val isGranted: Boolean) : ArchiveMainIntent
    data object DenyNotificationGuidePermissionPermanent : ArchiveMainIntent
}

sealed interface ArchiveMainSideEffect {
    data object NavigateToQRScan : ArchiveMainSideEffect
    data object NavigateToNotification : ArchiveMainSideEffect
    data object NavigateToCollaboration : ArchiveMainSideEffect
    data object RequestNotificationPermission : ArchiveMainSideEffect
    data object MoveAppSettingsForNotification : ArchiveMainSideEffect
    data object RequestNotificationGuidePermission : ArchiveMainSideEffect
    data object MoveAppSettingsForNotificationGuide : ArchiveMainSideEffect
    data object NavigateToAllAlbum : ArchiveMainSideEffect
    data class NavigateToFavoriteAlbum(val albumId: Long) : ArchiveMainSideEffect
    data class NavigateToAlbumDetail(val albumId: Long, val title: String) : ArchiveMainSideEffect
    data object NavigateToAllPhoto : ArchiveMainSideEffect
    data class NavigateToPhotoDetail(val photos: List<Photo>, val index: Int) : ArchiveMainSideEffect

    data object OpenAddPhotoMenu : ArchiveMainSideEffect
    data class ShowToastMessage(val message: String) : ArchiveMainSideEffect
}
