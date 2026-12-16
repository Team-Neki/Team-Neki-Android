package com.neki.android.app.main

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import com.neki.android.app.main.component.AddPhotoMenu
import com.neki.android.app.main.component.AlbumUploadOption
import com.neki.android.app.main.component.SelectWithAlbumDialog
import com.neki.android.app.main.navigation.MapSearchSceneStrategy
import com.neki.android.app.ui.BottomNavigationBar
import com.neki.android.core.navigation.result.LocalResultEventBus
import com.neki.android.core.navigation.result.ResultEffect
import com.neki.android.core.ui.component.LoadingDialog
import com.neki.android.core.ui.compose.collectWithLifecycle
import com.neki.android.core.ui.toast.NekiToast
import com.neki.android.feature.archive.api.AddPhotoRequested
import com.neki.android.feature.archive.api.ArchiveNavKey
import com.neki.android.feature.archive.api.LocalArchiveAddPhotoMenuVisible
import com.neki.android.feature.archive.api.PhotoUploadedResult
import com.neki.android.feature.event.api.EventNavKey
import com.neki.android.feature.map.api.MapNavKey
import com.neki.android.feature.mypage.api.MyPageNavKey
import com.neki.android.feature.photo_upload.api.PhotoUploadNavKey
import com.neki.android.feature.photo_upload.api.QRScanResult
import com.neki.android.feature.pose.api.PoseNavKey
import com.neki.android.feature.select_album.api.SelectAlbumAction
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import timber.log.Timber

@Composable
fun MainRoute(
    currentKey: NavKey,
    currentTopLevelKey: NavKey,
    topLevelKeys: Set<NavKey>,
    entries: SnapshotStateList<NavEntry<NavKey>>,
    onTabSelected: (NavKey) -> Unit,
    onBack: () -> Unit,
    navigateToQRScan: () -> Unit,
    navigateToSelectAlbum: (SelectAlbumAction) -> Unit,
    pendingShareUriStrings: ImmutableList<String> = persistentListOf(),
    onShareUrisConsumed: () -> Unit = {},
    viewModel: MainViewModel = hiltViewModel(),
) {
    val uiState by viewModel.store.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val nekiToast = remember { NekiToast(context) }
    val resultBus = LocalResultEventBus.current
    val isArchiveHome = currentKey == ArchiveNavKey.Archive
    val isArchiveHomeNow by rememberUpdatedState(isArchiveHome)

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.store.onIntent(MainIntent.SelectGalleryImage(uris))
        } else {
            Timber.d("No media selected")
        }
    }

    LaunchedEffect(pendingShareUriStrings) {
        if (pendingShareUriStrings.isNotEmpty()) {
            viewModel.store.onIntent(MainIntent.ShareImageReceived(pendingShareUriStrings.map { it.toUri() }))
            onShareUrisConsumed()
        }
    }

    LaunchedEffect(isArchiveHome, uiState.isShowAddPhotoMenu) {
        if (!isArchiveHome && uiState.isShowAddPhotoMenu) {
            viewModel.store.onIntent(MainIntent.DismissAddPhotoMenu)
        }
    }

    ResultEffect<AddPhotoRequested>(resultBus) {
        if (isArchiveHomeNow) viewModel.store.onIntent(MainIntent.ShowAddPhotoMenu)
    }

    ResultEffect<QRScanResult>(resultBus) { result ->
        when (result) {
            is QRScanResult.QRCodeScanned -> viewModel.store.onIntent(MainIntent.QRCodeScanned(result.imageUrl))
            QRScanResult.OpenGallery -> viewModel.store.onIntent(MainIntent.ClickGalleryUpload)
        }
    }

    viewModel.store.sideEffects.collectWithLifecycle { sideEffect ->
        when (sideEffect) {
            MainSideEffect.NavigateToQRScan -> navigateToQRScan()
            MainSideEffect.OpenGallery -> photoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )

            is MainSideEffect.NavigateToSelectAlbum -> navigateToSelectAlbum(sideEffect.action)
            is MainSideEffect.ShowToast -> nekiToast.showToast(sideEffect.message)
            MainSideEffect.RefreshArchive -> resultBus.sendResult(result = PhotoUploadedResult, allowDuplicate = false)
        }
    }

    MainScreen(
        uiState = uiState,
        currentKey = currentKey,
        currentTopLevelKey = currentTopLevelKey,
        topLevelKeys = topLevelKeys,
        entries = entries,
        onTabSelected = onTabSelected,
        onBack = onBack,
        onIntent = viewModel.store::onIntent,
    )
}

@Composable
fun MainScreen(
    uiState: MainState,
    currentKey: NavKey,
    currentTopLevelKey: NavKey,
    topLevelKeys: Set<NavKey>,
    entries: SnapshotStateList<NavEntry<NavKey>>,
    onTabSelected: (NavKey) -> Unit,
    onBack: () -> Unit,
    onIntent: (MainIntent) -> Unit,
) {
    val isMapScene = currentKey == MapNavKey.Map || currentKey is MapNavKey.Search
    val mapBottomBar by rememberUpdatedState<@Composable () -> Unit> {
        BottomNavigationBar(
            currentTab = MapNavKey.Map,
            currentKey = MapNavKey.Map,
            onTabSelected = { onTabSelected(it.navKey) },
        )
    }
    val sceneStrategy = remember { MapSearchSceneStrategy { mapBottomBar() } }
    val shouldShowBottomBar = currentKey in topLevelKeys
    val showAddPhotoMenu = currentKey == ArchiveNavKey.Archive && uiState.isShowAddPhotoMenu &&
        !uiState.isShowSelectWithAlbumDialog && !uiState.isLoading

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (showAddPhotoMenu) {
                        Modifier.focusProperties { canFocus = false }.clearAndSetSemantics {}
                    } else {
                        Modifier
                    },
                )
                .then(
                    when (currentKey) {
                        PhotoUploadNavKey.QRScan -> Modifier
                        else -> Modifier.navigationBarsPadding()
                    },
                ),
            bottomBar = {
                if (shouldShowBottomBar && !isMapScene) {
                    BottomNavigationBar(
                        currentTab = currentTopLevelKey,
                        currentKey = currentKey,
                        onTabSelected = { onTabSelected(it.navKey) },
                    )
                }
            },
        ) { innerPadding ->
            CompositionLocalProvider(LocalArchiveAddPhotoMenuVisible provides showAddPhotoMenu) {
                NavDisplay(
                    modifier = Modifier.padding(
                        when (currentKey) {
                            ArchiveNavKey.Archive,
                            PoseNavKey.PoseMain,
                            EventNavKey.EventMain,
                            MyPageNavKey.MyPage,
                            -> innerPadding
                            is PoseNavKey.RandomPose -> PaddingValues(bottom = innerPadding.calculateBottomPadding())
                            MapNavKey.Map, is MapNavKey.Search -> PaddingValues.Zero
                            PhotoUploadNavKey.QRScan -> PaddingValues.Zero
                            else -> PaddingValues(top = innerPadding.calculateTopPadding())
                        },
                    ),
                    entries = entries,
                    sceneStrategy = sceneStrategy,
                    onBack = onBack,
                    transitionSpec = { ContentTransform(EnterTransition.None, ExitTransition.None) },
                    popTransitionSpec = { ContentTransform(EnterTransition.None, ExitTransition.None) },
                )
            }
        }

        if (showAddPhotoMenu) {
            AddPhotoMenu(
                onDismiss = { onIntent(MainIntent.DismissAddPhotoMenu) },
                onClickQRScan = { onIntent(MainIntent.ClickQRScan) },
                onClickGallery = { onIntent(MainIntent.ClickGalleryUpload) },
                modifier = Modifier.matchParentSize(),
            )
        }
    }

    BackHandler(enabled = showAddPhotoMenu) {
        onIntent(MainIntent.DismissAddPhotoMenu)
    }

    if (uiState.isLoading && !uiState.isShowSelectWithAlbumDialog) {
        LoadingDialog()
    }

    if (uiState.isShowSelectWithAlbumDialog) {
        SelectWithAlbumDialog(
            onDismissRequest = { onIntent(MainIntent.DismissSelectWithAlbumDialog) },
            onSelect = { option ->
                when (option) {
                    AlbumUploadOption.WITHOUT_ALBUM -> onIntent(MainIntent.ClickUploadWithoutAlbum)
                    AlbumUploadOption.WITH_ALBUM -> onIntent(MainIntent.ClickUploadWithAlbum)
                }
            },
        )
    }
}
