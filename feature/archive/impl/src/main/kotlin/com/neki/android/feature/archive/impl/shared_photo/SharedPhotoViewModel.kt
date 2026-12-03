package com.neki.android.feature.archive.impl.shared_photo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neki.android.core.common.exception.SharedPhotoUnavailableException
import com.neki.android.core.dataapi.repository.PhotoRepository
import com.neki.android.core.ui.mviIntentStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SharedPhotoViewModel @Inject constructor(
    private val photoRepository: PhotoRepository,
) : ViewModel() {
    private var token: String? = null
    private var loadJob: Job? = null

    internal val store = mviIntentStore<SharedPhotoState, SharedPhotoIntent, SharedPhotoEffect>(
        initialState = SharedPhotoState.Unavailable,
        onIntent = { intent, _, reduce, postSideEffect ->
            when (intent) {
                is SharedPhotoIntent.OpenLink -> {
                    if (intent.refresh || token != intent.token) {
                        token = intent.token
                        loadPhoto(intent.token, reduce)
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
                onSuccess = { SharedPhotoState.Loaded(it) },
                onFailure = {
                    if (it is SharedPhotoUnavailableException) SharedPhotoState.Unavailable
                    else SharedPhotoState.LoadFailed
                },
            )
            reduce { nextState }
        }
    }
}
