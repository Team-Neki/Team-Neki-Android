package com.neki.android.feature.event.impl.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import com.neki.android.core.ui.MviIntentStore
import com.neki.android.core.ui.mviIntentStore
import com.neki.android.feature.event.api.EventNavKey
import com.neki.android.core.model.CollaborationQuery
import com.neki.android.core.dataapi.repository.CollaborationRepository
import com.neki.android.core.model.allCollaborationStatuses
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = CollaborationListViewModel.Factory::class)
internal class CollaborationListViewModel @AssistedInject constructor(
    @Assisted key: EventNavKey.EventList,
    private val repository: CollaborationRepository,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(key: EventNavKey.EventList): CollaborationListViewModel
    }

    private var brandJob: Job? = null

    val store: MviIntentStore<CollaborationListState, CollaborationListIntent, CollaborationListEffect> = mviIntentStore(
        initialState = CollaborationListState(brandIds = key.brandIds.toSet()),
        onIntent = ::onIntent,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val collaborations = store.uiState
        .map { CollaborationQuery(it.brandIds, it.statuses) }
        .distinctUntilChanged()
        .flatMapLatest(repository::list)
        .cachedIn(viewModelScope)

    init {
        store.onIntent(CollaborationListIntent.LoadBrands)
    }

    private fun onIntent(
        intent: CollaborationListIntent,
        state: CollaborationListState,
        reduce: (CollaborationListState.() -> CollaborationListState) -> Unit,
        postSideEffect: (CollaborationListEffect) -> Unit,
    ) {
        when (intent) {
            CollaborationListIntent.LoadBrands -> if (state.brands.isEmpty()) loadBrands(reduce)
            is CollaborationListIntent.ApplyBrands -> reduce { copy(brandIds = intent.ids) }
            is CollaborationListIntent.ApplyStatuses -> reduce {
                copy(statuses = intent.statuses.ifEmpty { allCollaborationStatuses })
            }
            CollaborationListIntent.Back -> postSideEffect(CollaborationListEffect.NavigateBack)
            is CollaborationListIntent.OpenDetail -> postSideEffect(CollaborationListEffect.OpenDetail(intent.id))
        }
    }

    private fun loadBrands(reduce: (CollaborationListState.() -> CollaborationListState) -> Unit) {
        if (brandJob?.isActive == true) return
        reduce { copy(brandLoadError = null) }
        brandJob = viewModelScope.launch {
            repository.filters(allCollaborationStatuses)
                .onSuccess { filters -> reduce { copy(brands = filters.brands, brandLoadError = null) } }
                .onFailure { error -> reduce { copy(brandLoadError = error) } }
        }
    }
}
