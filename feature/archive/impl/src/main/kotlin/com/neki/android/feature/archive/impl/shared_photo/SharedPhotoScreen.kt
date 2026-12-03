package com.neki.android.feature.archive.impl.shared_photo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neki.android.core.designsystem.DevicePreview
import com.neki.android.core.designsystem.button.NekiTextButton
import com.neki.android.core.designsystem.topbar.BackTitleTopBar
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.core.ui.component.LoadingIndicator
import com.neki.android.core.ui.compose.collectWithLifecycle
import com.neki.android.feature.archive.impl.photo_detail.PhotoDetailIntent
import com.neki.android.feature.archive.impl.photo_detail.PhotoDetailScreen
import com.neki.android.feature.archive.impl.photo_detail.SharedPhotoContent

@Composable
fun SharedPhotoRoute(viewModel: SharedPhotoViewModel, navigateBack: () -> Unit) {
    val state by viewModel.store.uiState.collectAsStateWithLifecycle()
    BackHandler { viewModel.store.onIntent(SharedPhotoIntent.Back) }
    viewModel.store.sideEffects.collectWithLifecycle { navigateBack() }
    SharedPhotoScreen(state = state, onIntent = viewModel.store::onIntent)
}

@Composable
private fun SharedPhotoScreen(
    state: SharedPhotoState,
    onIntent: (SharedPhotoIntent) -> Unit = {},
) {
    var imageFailed by remember(state) { mutableStateOf(false) }
    if (state is SharedPhotoState.Loaded && !imageFailed) {
        PhotoDetailScreen(
            modifier = Modifier.safeDrawingPadding(),
            sharedPhoto = SharedPhotoContent(state.image, onImageError = { imageFailed = true }),
            onIntent = { intent ->
                if (intent == PhotoDetailIntent.ClickBackIcon) onIntent(SharedPhotoIntent.Back)
            },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NekiTheme.colorScheme.white)
            .safeDrawingPadding(),
    ) {
        BackTitleTopBar(title = "", onBack = { onIntent(SharedPhotoIntent.Back) })
        Box(
            modifier = Modifier.fillMaxSize().padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                state is SharedPhotoState.Loading -> LoadingIndicator()
                state is SharedPhotoState.Unavailable -> SharedPhotoMessage("만료되었거나 삭제된 공유 링크예요.")
                else -> SharedPhotoMessage(
                    message = "사진을 불러오지 못했어요.",
                    onRetry = { onIntent(SharedPhotoIntent.Retry) },
                )
            }
        }
    }
}

@Composable
private fun SharedPhotoMessage(message: String, onRetry: (() -> Unit)? = null) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = message, color = NekiTheme.colorScheme.gray800, style = NekiTheme.typography.body16SemiBold)
        if (onRetry != null) {
            NekiTextButton(onClick = onRetry) {
                Text(text = "다시 시도", color = NekiTheme.colorScheme.primary500)
            }
        }
    }
}

@DevicePreview
@Composable
private fun SharedPhotoUnavailablePreview() {
    NekiTheme {
        SharedPhotoScreen(state = SharedPhotoState.Unavailable)
    }
}
