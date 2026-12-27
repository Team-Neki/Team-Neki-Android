package com.neki.android.feature.archive.impl.shared_photo

import androidx.paging.PagingData
import com.neki.android.core.common.exception.SharedPhotoUnavailableException
import com.neki.android.core.dataapi.repository.PhotoRepository
import com.neki.android.core.model.AlbumPreview
import com.neki.android.core.model.Photo
import com.neki.android.core.model.PhotoPage
import com.neki.android.core.model.PhotoShareLink
import com.neki.android.core.model.SharedPhoto
import com.neki.android.core.model.SortOrder
import com.neki.android.core.model.UploadType
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SharedPhotoViewModelTest {
    private val repository = FakePhotoRepository()
    private val album = AlbumPreview(id = 42L, title = "테스트 앨범")
    private lateinit var viewModel: SharedPhotoViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        viewModel = SharedPhotoViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun selectedAlbumIsReportedOnlyAfterSaveSucceeds() = runTest {
        val effects = collectEffects()
        openPhoto()
        startAlbumSave(effects)

        assertEquals(listOf(SaveRequest(FIRST_LINK, album.id)), repository.requests)
        assertTrue(loadedState().isSaving)
        assertTrue(effects.isEmpty())

        repository.saveResult.complete(Result.success(Unit))
        runCurrent()

        assertTrue(loadedState().isSaved)
        val effect = effects.single() as SharedPhotoEffect.NotifySaveResult
        assertTrue(effect.saved)
        assertEquals(album, effect.savedAlbum)
    }

    @Test
    fun saveWithoutAlbumReportsSuccessWithoutAlbumDestination() = runTest {
        val effects = collectEffects()
        openPhoto()
        viewModel.store.onIntent(SharedPhotoIntent.RequestSave(isLoggedIn = true))
        viewModel.store.onIntent(SharedPhotoIntent.SaveWithoutAlbum)
        runCurrent()

        assertEquals(listOf(SaveRequest(FIRST_LINK, null)), repository.requests)
        repository.saveResult.complete(Result.success(Unit))
        runCurrent()

        assertTrue(loadedState().isSaved)
        val effect = effects.single() as SharedPhotoEffect.NotifySaveResult
        assertTrue(effect.saved)
        assertNull(effect.savedAlbum)
    }

    @Test
    fun expiredLinkDuringSaveBecomesUnavailableWithoutAnAlbumDestination() = runTest {
        val effects = collectEffects()
        openPhoto()
        startAlbumSave(effects)

        repository.saveResult.complete(Result.failure(SharedPhotoUnavailableException(410)))
        runCurrent()

        assertSame(SharedPhotoState.Unavailable, viewModel.store.uiState.value)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun missingLinkOpensUnavailableState() = runTest {
        val effects = collectEffects()
        repository.photos[FIRST_LINK] = Result.failure(SharedPhotoUnavailableException(404))

        viewModel.openLink(FIRST_LINK)
        runCurrent()

        assertSame(SharedPhotoState.Unavailable, viewModel.store.uiState.value)
        assertTrue(effects.isEmpty())
        assertTrue(repository.requests.isEmpty())
    }

    @Test
    fun networkFailureReportsFailureWithoutAlbumDestination() = runTest {
        val effects = collectEffects()
        openPhoto()
        startAlbumSave(effects)

        repository.saveResult.complete(Result.failure(IOException("Connection lost")))
        runCurrent()

        assertFalse(loadedState().isSaving)
        assertFalse(loadedState().isSaved)
        val effect = effects.single() as SharedPhotoEffect.NotifySaveResult
        assertFalse(effect.saved)
        assertNull(effect.savedAlbum)
    }

    @Test
    fun previousLinkSaveDoesNotNavigateAfterAnotherLinkOpens() = runTest {
        val effects = collectEffects()
        openPhoto()
        startAlbumSave(effects)
        val nextPhoto = SharedPhoto(byteArrayOf(2), expiresAt = null)
        repository.photos[SECOND_LINK] = Result.success(nextPhoto)
        viewModel.openLink(SECOND_LINK)
        runCurrent()

        repository.saveResult.complete(Result.success(Unit))
        runCurrent()

        assertSame(nextPhoto, loadedState().photo)
        assertFalse(loadedState().isSaved)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun savingWhileSignedOutRequestsLoginWithoutSaving() = runTest {
        val effects = collectEffects()
        openPhoto()

        viewModel.store.onIntent(SharedPhotoIntent.RequestSave(isLoggedIn = false))
        runCurrent()

        assertSame(SharedPhotoEffect.NavigateToLogin, effects.single())
        assertTrue(repository.requests.isEmpty())
        assertFalse(loadedState().showSaveOptions)
    }

    private fun TestScope.collectEffects(): MutableList<SharedPhotoEffect> {
        val effects = mutableListOf<SharedPhotoEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.store.sideEffects.toList(effects)
        }
        return effects
    }

    private fun TestScope.openPhoto() {
        repository.photos[FIRST_LINK] = Result.success(SharedPhoto(byteArrayOf(1), expiresAt = null))
        viewModel.openLink(FIRST_LINK)
        runCurrent()
    }

    private fun TestScope.startAlbumSave(effects: MutableList<SharedPhotoEffect>) {
        viewModel.store.onIntent(SharedPhotoIntent.RequestSave(isLoggedIn = true))
        viewModel.store.onIntent(SharedPhotoIntent.ChooseAlbum)
        runCurrent()
        val picker = effects.single() as SharedPhotoEffect.NavigateToSelectAlbum
        effects.clear()

        viewModel.saveInAlbum(picker.requestId, album)
        runCurrent()
    }

    private fun loadedState(): SharedPhotoState.Loaded =
        viewModel.store.uiState.value as SharedPhotoState.Loaded

    private data class SaveRequest(val token: String, val folderId: Long?)

    private class FakePhotoRepository : PhotoRepository {
        val photos = mutableMapOf<String, Result<SharedPhoto>>()
        val requests = mutableListOf<SaveRequest>()
        val saveResult = CompletableDeferred<Result<Unit>>()

        override suspend fun getSharedPhoto(token: String): Result<SharedPhoto> = photos.getValue(token)

        override suspend fun saveSharedPhoto(token: String, folderId: Long?): Result<Unit> {
            requests += SaveRequest(token, folderId)
            return saveResult.await()
        }

        override suspend fun getPhotos(folderId: Long?, page: Int, size: Int): Result<List<Photo>> = unused()

        override suspend fun registerPhoto(
            mediaIds: List<Long>,
            uploadType: UploadType,
            folderId: Long?,
            favorite: Boolean,
        ): Result<Unit> = unused()

        override suspend fun deletePhoto(photoId: Long): Result<Unit> = unused()
        override suspend fun deletePhoto(photoIds: List<Long>): Result<Unit> = unused()
        override suspend fun updateFavorite(photoId: Long, favorite: Boolean): Result<Unit> = unused()
        override suspend fun issueShareLink(storageKey: String): Result<PhotoShareLink> = unused()
        override suspend fun updateMemo(photoId: Long, memo: String): Result<Unit> = unused()

        override suspend fun getPhotosPage(
            folderId: Long?,
            page: Int,
            size: Int,
            sortOrder: SortOrder,
        ): Result<PhotoPage> = unused()

        override suspend fun getFavoritePhotosPage(
            page: Int,
            size: Int,
            sortOrder: SortOrder,
        ): Result<PhotoPage> = unused()

        override suspend fun getFavoriteSummary(): Result<AlbumPreview> = unused()
        override fun getPhotosFlow(folderId: Long?, sortOrder: SortOrder): Flow<PagingData<Photo>> = unused()
        override fun getFavoritePhotosFlow(sortOrder: SortOrder): Flow<PagingData<Photo>> = unused()

        private fun unused(): Nothing = error("Unexpected repository call")
    }

    private companion object {
        const val FIRST_LINK = "first-link"
        const val SECOND_LINK = "second-link"
    }
}
