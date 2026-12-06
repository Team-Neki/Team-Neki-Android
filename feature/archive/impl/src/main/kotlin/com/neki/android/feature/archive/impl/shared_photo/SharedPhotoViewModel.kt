package com.neki.android.feature.archive.impl.shared_photo

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neki.android.core.common.exception.SharedPhotoUnavailableException
import com.neki.android.core.dataapi.repository.PhotoRepository
import com.neki.android.core.ui.mviIntentStore
import com.neki.android.feature.archive.impl.util.ImageDownloader
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SharedPhotoViewModel @Inject constructor(
    private val photoRepository: PhotoRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private var token: String? = null
    private var loadJob: Job? = null
    private var saveJob: Job? = null

    internal val store = mviIntentStore<SharedPhotoState, SharedPhotoIntent, SharedPhotoEffect>(
        initialState = SharedPhotoState.Unavailable,
        onIntent = { intent, state, reduce, postSideEffect ->
            when (intent) {
                is SharedPhotoIntent.OpenLink -> {
                    if (intent.refresh || token != intent.token) {
                        token = intent.token
                        loadPhoto(intent.token, reduce)
                    }
                }
                is SharedPhotoIntent.Save -> {
                    if (state is SharedPhotoState.Loaded && !state.isSaving) {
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
        saveJob?.cancel()
        if (token == null) {
            reduce { SharedPhotoState.Unavailable }
            return
        }
        reduce { SharedPhotoState.Loading }
        loadJob = viewModelScope.launch {
            val result = photoRepository.getSharedPhoto(token)
            ensureActive()
            val nextState = result.fold(
                onSuccess = { SharedPhotoState.Loaded(it) },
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
        reduce { state.copy(isSaving = true) }
        saveJob = viewModelScope.launch {
            val result = ImageDownloader.saveOriginalImage(context, state.photo.image, state.photo.mimeType)
            reduce { state }
            postSideEffect(SharedPhotoEffect.SaveResult(state.photo, result.isSuccess))
        }
    }
}
