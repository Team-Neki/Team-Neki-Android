package com.neki.android.feature.select_album.api

sealed interface SelectAlbumResult

data object SelectAlbumCreatedResult : SelectAlbumResult

data class SharedPhotoAlbumSelectedResult(val requestId: String, val folderId: Long) : SelectAlbumResult
