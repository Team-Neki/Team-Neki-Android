package com.neki.android.feature.event.impl.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.neki.android.core.ui.MviIntentStore
import com.neki.android.core.ui.mviIntentStore
import com.neki.android.feature.event.api.EventNavKey
import com.neki.android.core.model.CollaborationQuery
import com.neki.android.core.dataapi.repository.CollaborationRepository
import com.neki.android.core.model.CollaborationStatus
import com.neki.android.feature.event.impl.data.relatedStatus
import com.neki.android.feature.event.impl.data.CollaborationNotificationSelections
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = CollaborationDetailViewModel.Factory::class)
internal class CollaborationDetailViewModel @AssistedInject constructor(
    @Assisted private val key: EventNavKey.EventDetail,
    private val repository: CollaborationRepository,
    private val notificationSelections: CollaborationNotificationSelections,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(key: EventNavKey.EventDetail): CollaborationDetailViewModel
    }

    private var loadJob: Job? = null

    val store: MviIntentStore<CollaborationDetailState, CollaborationDetailIntent, CollaborationDetailEffect> =
        mviIntentStore(
            initialState = CollaborationDetailState(isNotificationEnabled = notificationSelections.isEnabled(key.id)),
            onIntent = ::onIntent,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val related = store.uiState.map { it.detail?.summary?.status?.relatedStatus() }
        .distinctUntilChanged()
        .flatMapLatest { status ->
            if (status == null) flowOf(PagingData.empty())
            else repository.list(CollaborationQuery(statuses = setOf(status), excludedId = key.id))
        }
        .cachedIn(viewModelScope)

    init {
        store.onIntent(CollaborationDetailIntent.Load)
    }

    private fun onIntent(
        intent: CollaborationDetailIntent,
        state: CollaborationDetailState,
        reduce: (CollaborationDetailState.() -> CollaborationDetailState) -> Unit,
        postSideEffect: (CollaborationDetailEffect) -> Unit,
    ) {
        when (intent) {
            CollaborationDetailIntent.Load -> load(reduce)
            CollaborationDetailIntent.Back -> postSideEffect(CollaborationDetailEffect.NavigateBack)
            CollaborationDetailIntent.ToggleDescription -> reduce { copy(isExpanded = !isExpanded) }
            CollaborationDetailIntent.ClickSource -> state.detail?.sourceUrl?.let {
                postSideEffect(CollaborationDetailEffect.OpenSource(it))
            }
            CollaborationDetailIntent.FindBooth -> state.detail?.summary?.brand?.let {
                postSideEffect(CollaborationDetailEffect.OpenMap(it))
            }
            CollaborationDetailIntent.ClickNotification -> {
                if (state.detail?.summary?.status == CollaborationStatus.UPCOMING && !state.isNotificationEnabled) {
                    postSideEffect(CollaborationDetailEffect.RequestNotificationPermission)
                }
            }
            is CollaborationDetailIntent.NotificationPermissionResult -> if (intent.isGranted) {
                notificationSelections.enable(key.id)
                reduce { copy(isNotificationEnabled = true) }
            }
            is CollaborationDetailIntent.OpenRelated -> postSideEffect(CollaborationDetailEffect.OpenRelated(intent.id))
        }
    }

    private fun load(reduce: (CollaborationDetailState.() -> CollaborationDetailState) -> Unit) {
        if (loadJob?.isActive == true) return
        reduce { copy(isLoading = true, loadError = null) }
        loadJob = viewModelScope.launch {
            repository.detail(key.id)
                .onSuccess { detail -> reduce { copy(detail = detail, isLoading = false) } }
                .onFailure { error -> reduce { copy(isLoading = false, loadError = error) } }
        }
    }
}
