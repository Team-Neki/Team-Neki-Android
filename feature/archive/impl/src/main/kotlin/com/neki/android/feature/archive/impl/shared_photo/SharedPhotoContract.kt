package com.neki.android.feature.archive.impl.shared_photo

internal sealed interface SharedPhotoState {
    data object Loading : SharedPhotoState
    class Loaded(val image: ByteArray) : SharedPhotoState
    data object Unavailable : SharedPhotoState
    data object LoadFailed : SharedPhotoState
}

internal sealed interface SharedPhotoIntent {
    class OpenLink(val token: String?, val refresh: Boolean) : SharedPhotoIntent
    data object Retry : SharedPhotoIntent
    data object Back : SharedPhotoIntent
}

internal enum class SharedPhotoEffect {
    NavigateBack,
}
