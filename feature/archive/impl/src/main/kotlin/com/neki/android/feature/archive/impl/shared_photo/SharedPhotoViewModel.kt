package com.neki.android.feature.archive.impl.shared_photo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neki.android.core.common.exception.SharedPhotoUnavailableException
import com.neki.android.core.dataapi.repository.PhotoRepository
import com.neki.android.core.model.AlbumPreview
import com.neki.android.core.ui.mviIntentStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class SharedPhotoViewModel @Inject constructor(
    private val photoRepository: PhotoRepository,
) : ViewModel() {
    private var token: String? = null
    private var requestId: String? = null
    private var loadJob: Job? = null
    private val savingTokens = mutableSetOf<String>()

    private val archiveUpdateEvents = Channel<Unit>(Channel.CONFLATED)
    val archiveUpdates = archiveUpdateEvents.receiveAsFlow()

    internal val store = mviIntentStore<SharedPhotoState, SharedPhotoIntent, SharedPhotoEffect>(
        initialState = SharedPhotoState.Unavailable,
        onIntent = { intent, state, reduce, postSideEffect ->
            when (intent) {
                is SharedPhotoIntent.OpenLink -> {
                    if (requestId != intent.requestId) {
                        requestId = intent.requestId
                        token = intent.token
                        loadPhoto(intent.token, reduce)
                    }
                }
                is SharedPhotoIntent.RequestSave -> {
                    if (state is SharedPhotoState.Loaded && !state.isSaving && !state.isSaved) {
                        if (intent.isLoggedIn) reduce { state.copy(showSaveOptions = true, albumSelectionId = null) }
                        else postSideEffect(SharedPhotoEffect.NavigateToLogin)
                    }
                }
                SharedPhotoIntent.DismissSaveOptions -> {
                    if (state is SharedPhotoState.Loaded) reduce { state.copy(showSaveOptions = false) }
                }
                SharedPhotoIntent.SaveWithoutAlbum -> {
                    if (state is SharedPhotoState.Loaded && state.showSaveOptions) {
                        savePhoto(state, album = null, reduce, postSideEffect)
                    }
                }
                SharedPhotoIntent.ChooseAlbum -> {
                    if (state is SharedPhotoState.Loaded && state.showSaveOptions) {
                        val requestId = UUID.randomUUID().toString()
                        reduce { state.copy(showSaveOptions = false, albumSelectionId = requestId) }
                        postSideEffect(SharedPhotoEffect.NavigateToSelectAlbum(requestId))
                    }
                }
                is SharedPhotoIntent.SaveInAlbum -> {
                    if (state is SharedPhotoState.Loaded && state.albumSelectionId == intent.requestId) {
                        savePhoto(state, intent.album, reduce, postSideEffect)
                    }
                }
                SharedPhotoIntent.Retry -> loadPhoto(token, reduce)
                SharedPhotoIntent.Back -> postSideEffect(SharedPhotoEffect.NavigateBack)
            }
        },
    )

    fun openLink(token: String?, requestId: String) {
        store.onIntent(SharedPhotoIntent.OpenLink(token, requestId))
    }

    fun closeLink() {
        store.onIntent(SharedPhotoIntent.OpenLink(token = null, requestId = null))
    }

    internal fun isCurrentRequest(requestId: String): Boolean = this.requestId == requestId

    fun saveInAlbum(requestId: String, album: AlbumPreview) {
        store.onIntent(SharedPhotoIntent.SaveInAlbum(requestId, album))
    }

    private fun loadPhoto(token: String?, reduce: (SharedPhotoState.() -> SharedPhotoState) -> Unit) {
        loadJob?.cancel()
        if (token == null) {
            reduce { SharedPhotoState.Unavailable }
            return
        }
        reduce { SharedPhotoState.Loading }
        loadJob = viewModelScope.launch {
            val result = photoRepository.getSharedPhoto(token)
            ensureActive()
            val nextState = result.fold(
                onSuccess = { SharedPhotoState.Loaded(it, isSaving = token in savingTokens) },
                onFailure = {
                    if (it is SharedPhotoUnavailableException) SharedPhotoState.Unavailable
                    else SharedPhotoState.LoadFailed
                },
            )
            reduce { nextState }
        }
    }

    private fun savePhoto(
        state: SharedPhotoState.Loaded,
        album: AlbumPreview?,
        reduce: (SharedPhotoState.() -> SharedPhotoState) -> Unit,
        postSideEffect: (SharedPhotoEffect) -> Unit,
    ) {
        val currentToken = token ?: return
        val saveRequestId = requestId ?: return
        if (!savingTokens.add(currentToken)) return
        reduce { state.copy(isSaving = true, showSaveOptions = false, albumSelectionId = null) }

        viewModelScope.launch {
            val result = try {
                photoRepository.saveSharedPhoto(currentToken, album?.id)
            } finally {
                savingTokens.remove(currentToken)
            }
            if (result.isSuccess) archiveUpdateEvents.trySend(Unit)

            val current = store.uiState.value as? SharedPhotoState.Loaded
            if (token != currentToken || current == null) return@launch
            if (!isCurrentRequest(saveRequestId)) {
                reduce { current.copy(isSaving = false) }
                return@launch
            }

            if (result.exceptionOrNull() is SharedPhotoUnavailableException) {
                reduce { SharedPhotoState.Unavailable }
            } else {
                reduce { current.copy(isSaving = false, isSaved = result.isSuccess) }
                postSideEffect(
                    SharedPhotoEffect.NotifySaveResult(
                        requestId = saveRequestId,
                        saved = result.isSuccess,
                        savedAlbum = album.takeIf { result.isSuccess },
                    ),
                )
            }
        }
    }
}
