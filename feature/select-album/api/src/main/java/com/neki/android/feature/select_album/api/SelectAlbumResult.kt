package com.neki.android.feature.select_album.api

import com.neki.android.core.model.AlbumPreview

sealed interface SelectAlbumResult

data object SelectAlbumCreatedResult : SelectAlbumResult

data class SharedPhotoAlbumSelectedResult(val requestId: String, val album: AlbumPreview) : SelectAlbumResult
