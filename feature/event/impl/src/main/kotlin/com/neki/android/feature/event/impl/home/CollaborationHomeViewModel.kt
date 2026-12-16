package com.neki.android.feature.event.impl.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import com.neki.android.core.ui.MviIntentStore
import com.neki.android.core.ui.mviIntentStore
import com.neki.android.feature.event.impl.data.CollaborationQuery
import com.neki.android.feature.event.impl.data.CollaborationRepository
import com.neki.android.feature.event.impl.data.openCollaborationStatuses
import com.neki.android.feature.event.impl.data.selectCollaborationBanners
import com.neki.android.feature.event.impl.data.toggleSelection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
internal class CollaborationHomeViewModel @Inject constructor(
    private val repository: CollaborationRepository,
) : ViewModel() {
    private var metadataJob: Job? = null

    val store: MviIntentStore<CollaborationHomeState, CollaborationHomeIntent, CollaborationHomeEffect> =
        mviIntentStore(initialState = CollaborationHomeState(), onIntent = ::onIntent)

    @OptIn(ExperimentalCoroutinesApi::class)
    val collaborations = store.uiState
        .map { it.brandIds }
        .distinctUntilChanged()
        .flatMapLatest { repository.list(CollaborationQuery(it, openCollaborationStatuses)) }
        .cachedIn(viewModelScope)

    init {
        store.onIntent(CollaborationHomeIntent.LoadMetadata)
    }

    private fun onIntent(
        intent: CollaborationHomeIntent,
        state: CollaborationHomeState,
        reduce: (CollaborationHomeState.() -> CollaborationHomeState) -> Unit,
        postSideEffect: (CollaborationHomeEffect) -> Unit,
    ) {
        when (intent) {
            CollaborationHomeIntent.LoadMetadata -> loadMetadata(reduce)
            is CollaborationHomeIntent.ToggleBrand -> reduce {
                copy(brandIds = intent.id?.let(brandIds::toggleSelection).orEmpty())
            }
            CollaborationHomeIntent.SeeAll -> postSideEffect(CollaborationHomeEffect.OpenAll(state.brandIds.toList()))
            CollaborationHomeIntent.OpenNotifications -> postSideEffect(CollaborationHomeEffect.OpenNotifications)
            is CollaborationHomeIntent.OpenDetail -> postSideEffect(CollaborationHomeEffect.OpenDetail(intent.id))
        }
    }

    private fun loadMetadata(reduce: (CollaborationHomeState.() -> CollaborationHomeState) -> Unit) {
        if (metadataJob?.isActive == true) return
        reduce { copy(isLoadingBanners = true, hasMetadataError = false) }
        metadataJob = viewModelScope.launch {
            val brandsRequest = async { repository.brands(openCollaborationStatuses) }
            val bannersRequest = async { repository.bannerCandidates() }
            val brands = brandsRequest.await()
            val banners = bannersRequest.await()
            reduce {
                copy(
                    brands = brands.getOrDefault(this.brands),
                    banners = banners.getOrNull()?.let { selectCollaborationBanners(it, LocalDate.now()) } ?: this.banners,
                    hasMetadataError = brands.isFailure || banners.isFailure,
                    isLoadingBanners = false,
                )
            }
        }
    }
}
