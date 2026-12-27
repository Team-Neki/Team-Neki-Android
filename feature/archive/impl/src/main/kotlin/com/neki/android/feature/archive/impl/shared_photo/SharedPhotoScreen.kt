package com.neki.android.feature.archive.impl.shared_photo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.compose.rememberConstraintsSizeResolver
import coil3.request.ImageRequest
import com.neki.android.core.designsystem.DevicePreview
import com.neki.android.core.designsystem.button.NekiButton
import com.neki.android.core.designsystem.button.NekiTextButton
import com.neki.android.core.designsystem.dialog.SingleButtonAlertDialog
import com.neki.android.core.designsystem.topbar.BackTitleTopBar
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.core.model.AlbumPreview
import com.neki.android.core.ui.component.AlbumUploadOption
import com.neki.android.core.ui.component.LoadingIndicator
import com.neki.android.core.ui.component.SelectWithAlbumDialog
import com.neki.android.core.ui.compose.collectWithLifecycle
import com.neki.android.core.ui.toast.NekiToast
import com.neki.android.feature.archive.impl.R
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.neki.android.core.designsystem.R as DesignR

private val shareExpiryFormat = DateTimeFormatter.ofPattern("yy.MM.dd", Locale.ROOT)

@Composable
fun SharedPhotoRoute(
    viewModel: SharedPhotoViewModel,
    isLoggedIn: Boolean,
    navigateBack: () -> Unit,
    navigateToSavedAlbum: (String, AlbumPreview) -> Boolean,
    navigateToLogin: () -> Unit,
    navigateToSelectAlbum: (String) -> Unit,
    prepareHome: () -> Unit,
    background: @Composable () -> Unit,
) {
    val state by viewModel.store.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val toast = remember(context) { NekiToast(context) }
    val unavailable = state == SharedPhotoState.Unavailable
    val onBack = { viewModel.store.onIntent(SharedPhotoIntent.Back) }

    BackHandler(onBack = onBack)
    LaunchedEffect(unavailable) {
        if (unavailable) prepareHome()
    }
    viewModel.store.sideEffects.collectWithLifecycle { effect ->
        when (effect) {
            SharedPhotoEffect.NavigateBack -> navigateBack()
            SharedPhotoEffect.NavigateToLogin -> navigateToLogin()
            is SharedPhotoEffect.NavigateToSelectAlbum -> {
                val current = viewModel.store.uiState.value
                if (current is SharedPhotoState.Loaded && current.albumSelectionId == effect.requestId) {
                    navigateToSelectAlbum(effect.requestId)
                }
            }
            is SharedPhotoEffect.NotifySaveResult -> {
                if (viewModel.isCurrentRequest(effect.requestId)) {
                    val album = effect.savedAlbum
                    if (album == null) {
                        val message = if (effect.saved) R.string.shared_photo_saved else R.string.shared_photo_save_failed
                        toast.showToast(context.getString(message))
                    } else if (navigateToSavedAlbum(effect.requestId, album)) {
                        toast.showToast(context.getString(R.string.shared_photo_selected_album_opened))
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (unavailable) background()
        when (val current = state) {
            SharedPhotoState.Unavailable -> SharedPhotoUnavailableDialog(onConfirm = onBack)
            is SharedPhotoState.Loaded -> SharedPhotoScreen(
                state = current,
                onBack = onBack,
                onSave = { viewModel.store.onIntent(SharedPhotoIntent.RequestSave(isLoggedIn)) },
                onRetry = { viewModel.store.onIntent(SharedPhotoIntent.Retry) },
            )

            SharedPhotoState.Loading, SharedPhotoState.LoadFailed -> SharedPhotoStatusScreen(
                isLoading = current == SharedPhotoState.Loading,
                onBack = onBack,
                onRetry = { viewModel.store.onIntent(SharedPhotoIntent.Retry) },
            )
        }
    }

    val loaded = state as? SharedPhotoState.Loaded
    if (isLoggedIn && loaded?.showSaveOptions == true) {
        SelectWithAlbumDialog(
            onDismissRequest = { viewModel.store.onIntent(SharedPhotoIntent.DismissSaveOptions) },
            onSelect = { option ->
                val intent = when (option) {
                    AlbumUploadOption.WITHOUT_ALBUM -> SharedPhotoIntent.SaveWithoutAlbum
                    AlbumUploadOption.WITH_ALBUM -> SharedPhotoIntent.ChooseAlbum
                }
                viewModel.store.onIntent(intent)
            },
        )
    }
}

@Composable
private fun SharedPhotoScreen(
    state: SharedPhotoState.Loaded,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
) {
    val sizeResolver = rememberConstraintsSizeResolver()
    val context = LocalContext.current
    val request = remember(context, state.photo, sizeResolver) {
        ImageRequest.Builder(context).data(state.photo.image).size(sizeResolver).build()
    }
    val painter = rememberAsyncImagePainter(request)
    val imageState by painter.state.collectAsStateWithLifecycle()

    if (imageState is AsyncImagePainter.State.Error) {
        SharedPhotoStatusScreen(isLoading = false, onBack = onBack, onRetry = onRetry)
        return
    }

    SharedPhotoLayout(
        expiresAt = state.photo.expiresAt,
        saveEnabled = imageState is AsyncImagePainter.State.Success && !state.isSaving && !state.isSaved,
        isSaving = state.isSaving,
        isSaved = state.isSaved,
        onBack = onBack,
        onSave = onSave,
    ) { modifier ->
        SharedPhotoPrint(
            painter = painter,
            isLoaded = imageState is AsyncImagePainter.State.Success,
            modifier = modifier,
            imageModifier = sizeResolver,
        )
    }
}

@Composable
private fun SharedPhotoPrint(
    painter: Painter,
    isLoaded: Boolean,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val edge = minOf(6.dp, maxWidth * 0.1f, maxHeight * 0.1f)
        val bottom = minOf(54.dp, maxHeight * 0.15f)
        val intrinsicSize = painter.intrinsicSize
        val ratio = if (isLoaded && intrinsicSize.isSpecified && !intrinsicSize.isEmpty()) {
            intrinsicSize.width / intrinsicSize.height
        } else {
            3f / 4f
        }
        val width = minOf(maxWidth - edge * 2, (maxHeight - edge - bottom) * ratio)
        val imageSize = Modifier.size(width = width, height = width / ratio)
        val framePadding = PaddingValues(start = edge, top = edge, end = edge, bottom = bottom)

        if (isLoaded) {
            Image(
                painter = painter,
                contentDescription = null,
                modifier = Modifier
                    .graphicsLayer {
                        rotationZ = -6f
                        alpha = 0.25f
                    }
                    .background(NekiTheme.colorScheme.gray100)
                    .padding(framePadding)
                    .then(imageSize),
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
            )
        } else {
            LoadingIndicator()
        }
        val printFrame = if (isLoaded) {
            Modifier.shadow(6.dp).background(NekiTheme.colorScheme.white)
        } else {
            Modifier
        }
        Image(
            painter = painter,
            contentDescription = stringResource(R.string.shared_photo_title),
            modifier = printFrame.padding(framePadding).then(imageSize).then(imageModifier),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
private fun SharedPhotoLayout(
    expiresAt: OffsetDateTime?,
    saveEnabled: Boolean,
    onBack: () -> Unit,
    onSave: () -> Unit,
    isSaving: Boolean = false,
    isSaved: Boolean = false,
    image: @Composable (Modifier) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NekiTheme.colorScheme.white)
            .safeDrawingPadding(),
    ) {
        BackTitleTopBar(title = stringResource(R.string.shared_photo_title), onBack = onBack)

        BoxWithConstraints(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 36.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            val imageHeight = minOf(390.dp, (maxHeight - 36.dp).coerceAtLeast(1.dp))
            val imageWidth = minOf(260.dp, maxWidth)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                image(Modifier.size(width = imageWidth, height = imageHeight))
                if (expiresAt != null) {
                    Text(
                        text = stringResource(R.string.shared_photo_expires, expiresAt.format(shareExpiryFormat)),
                        style = NekiTheme.typography.body14Regular,
                        color = NekiTheme.colorScheme.gray500,
                    )
                }
            }
        }

        NekiButton(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 24.dp).heightIn(min = 56.dp),
            shape = RoundedCornerShape(12.dp),
            onClick = onSave,
            enabled = saveEnabled,
            containerColor = NekiTheme.colorScheme.gray50,
            contentColor = NekiTheme.colorScheme.gray900,
            disabledContainerColor = NekiTheme.colorScheme.gray50,
            disabledContentColor = NekiTheme.colorScheme.gray300,
            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 16.dp),
        ) {
            Icon(
                painter = painterResource(DesignR.drawable.icon_download),
                contentDescription = null,
                modifier = Modifier.size(24.dp).padding(end = 4.dp),
            )
            val label = when {
                isSaving -> R.string.shared_photo_saving
                isSaved -> R.string.shared_photo_save_complete
                else -> R.string.shared_photo_save
            }
            Text(text = stringResource(label), style = NekiTheme.typography.body16SemiBold)
        }
    }
}

@Composable
private fun SharedPhotoStatusScreen(
    isLoading: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().background(NekiTheme.colorScheme.white).safeDrawingPadding()) {
        BackTitleTopBar(title = stringResource(R.string.shared_photo_title), onBack = onBack)
        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            if (isLoading) {
                LoadingIndicator()
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.shared_photo_load_failed),
                        color = NekiTheme.colorScheme.gray800,
                        style = NekiTheme.typography.body16SemiBold,
                    )
                    NekiTextButton(onClick = onRetry) {
                        Text(text = stringResource(R.string.shared_photo_retry), color = NekiTheme.colorScheme.primary500)
                    }
                }
            }
        }
    }
}

@Composable
private fun SharedPhotoUnavailableDialog(onConfirm: () -> Unit) {
    SingleButtonAlertDialog(
        title = stringResource(R.string.shared_photo_unavailable_title),
        content = stringResource(R.string.shared_photo_unavailable_message),
        buttonText = stringResource(R.string.shared_photo_confirm),
        onDismissRequest = onConfirm,
        onClick = onConfirm,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    )
}

@DevicePreview
@Composable
private fun SharedPhotoScreenPreview() {
    NekiTheme {
        SharedPhotoLayout(
            expiresAt = OffsetDateTime.parse("2026-10-23T23:59:59+09:00"),
            saveEnabled = true,
            onBack = {},
            onSave = {},
        ) { modifier ->
            SharedPhotoPrint(
                painter = ColorPainter(NekiTheme.colorScheme.gray75),
                isLoaded = true,
                modifier = modifier,
            )
        }
    }
}

@DevicePreview
@Composable
private fun SharedPhotoUnavailablePreview() {
    NekiTheme { SharedPhotoUnavailableDialog(onConfirm = {}) }
}
