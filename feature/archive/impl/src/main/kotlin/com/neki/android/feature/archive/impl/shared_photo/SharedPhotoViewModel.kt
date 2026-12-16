package com.neki.android.feature.archive.impl.shared_photo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neki.android.core.common.exception.SharedPhotoUnavailableException
import com.neki.android.core.dataapi.repository.PhotoRepository
import com.neki.android.core.ui.mviIntentStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SharedPhotoViewModel @Inject constructor(
    private val photoRepository: PhotoRepository,
) : ViewModel() {
    private var token: String? = null
    private var loadJob: Job? = null
    private val savingTokens = mutableSetOf<String>()

    private val archiveUpdateEvents = Channel<Unit>(Channel.CONFLATED)
    val archiveUpdates = archiveUpdateEvents.receiveAsFlow()

    internal val store = mviIntentStore<SharedPhotoState, SharedPhotoIntent, SharedPhotoEffect>(
        initialState = SharedPhotoState.Unavailable,
        onIntent = { intent, state, reduce, postSideEffect ->
            when (intent) {
                is SharedPhotoIntent.OpenLink -> {
                    val sameLink = token == intent.token
                    val isSaving = state is SharedPhotoState.Loaded && state.isSaving
                    if (!sameLink || (intent.refresh && !isSaving)) {
                        token = intent.token
                        loadPhoto(intent.token, reduce)
                    }
                }
                is SharedPhotoIntent.Save -> {
                    if (state is SharedPhotoState.Loaded && !state.isSaving && !state.isSaved) {
                        if (intent.isLoggedIn) savePhoto(state, reduce, postSideEffect)
                        else postSideEffect(SharedPhotoEffect.NavigateToLogin)
                    }
                }
                SharedPhotoIntent.Retry -> loadPhoto(token, reduce)
                SharedPhotoIntent.Back -> postSideEffect(SharedPhotoEffect.NavigateBack)
            }
        },
    )

    fun openLink(token: String?, refresh: Boolean = false) {
        store.onIntent(SharedPhotoIntent.OpenLink(token, refresh))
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
        reduce: (SharedPhotoState.() -> SharedPhotoState) -> Unit,
        postSideEffect: (SharedPhotoEffect) -> Unit,
    ) {
        val currentToken = token ?: return
        if (!savingTokens.add(currentToken)) return
        reduce { state.copy(isSaving = true) }

        viewModelScope.launch {
            val result = try {
                photoRepository.saveSharedPhoto(currentToken)
            } finally {
                savingTokens.remove(currentToken)
            }
            if (result.isSuccess) archiveUpdateEvents.trySend(Unit)

            val current = store.uiState.value as? SharedPhotoState.Loaded
            if (token != currentToken || current == null) return@launch

            if (result.exceptionOrNull() is SharedPhotoUnavailableException) {
                reduce { SharedPhotoState.Unavailable }
            } else {
                reduce { current.copy(isSaving = false, isSaved = result.isSuccess) }
                postSideEffect(SharedPhotoEffect.NotifySaveResult(current.photo, result.isSuccess))
            }
        }
    }
}
