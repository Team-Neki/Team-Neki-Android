package com.neki.android.feature.archive.impl.shared_photo

import com.neki.android.core.model.SharedPhoto

internal sealed interface SharedPhotoState {
    data object Loading : SharedPhotoState
    class Loaded(val photo: SharedPhoto) : SharedPhotoState
    data object Unavailable : SharedPhotoState
    data object LoadFailed : SharedPhotoState
}

internal sealed interface SharedPhotoIntent {
    class OpenLink(val token: String?, val refresh: Boolean) : SharedPhotoIntent
    data object Retry : SharedPhotoIntent
    data object Back : SharedPhotoIntent
}

internal sealed interface SharedPhotoEffect {
    data object NavigateBack : SharedPhotoEffect
}
