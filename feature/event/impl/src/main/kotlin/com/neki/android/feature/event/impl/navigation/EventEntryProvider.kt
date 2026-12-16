package com.neki.android.feature.event.impl.navigation

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.neki.android.core.model.SearchCompletionType
import com.neki.android.core.model.SearchFilterGroup
import com.neki.android.core.navigation.main.EntryProviderInstaller
import com.neki.android.core.navigation.main.MainNavigator
import com.neki.android.core.navigation.result.LocalResultEventBus
import com.neki.android.feature.event.api.EventNavKey
import com.neki.android.feature.event.api.navigateToEventDetail
import com.neki.android.feature.event.api.navigateToEventList
import com.neki.android.feature.event.impl.detail.CollaborationDetailRoute
import com.neki.android.feature.event.impl.detail.CollaborationDetailViewModel
import com.neki.android.feature.event.impl.home.CollaborationHomeRoute
import com.neki.android.feature.event.impl.list.CollaborationListRoute
import com.neki.android.feature.event.impl.list.CollaborationListViewModel
import com.neki.android.feature.map.api.MapNavKey
import com.neki.android.feature.map.api.MapResult
import com.neki.android.feature.map.api.navigateToMap
import com.neki.android.feature.notification.api.navigateToNotification
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityRetainedComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(ActivityRetainedComponent::class)
object EventEntryProviderModule {

    @IntoSet
    @Provides
    fun provideEventEntryBuilder(navigator: MainNavigator): EntryProviderInstaller = {
        entry<EventNavKey.EventMain> {
            CollaborationHomeRoute(
                navigateToList = navigator::navigateToEventList,
                navigateToDetail = navigator::navigateToEventDetail,
                navigateToNotifications = navigator::navigateToNotification,
            )
        }
        entry<EventNavKey.EventList> { key ->
            val viewModel = hiltViewModel<CollaborationListViewModel, CollaborationListViewModel.Factory>(
                creationCallback = { factory -> factory.create(key) },
            )
            CollaborationListRoute(viewModel, navigator::goBack, navigator::navigateToEventDetail)
        }
        entry<EventNavKey.EventDetail> { key ->
            val bus = LocalResultEventBus.current
            val viewModel = hiltViewModel<CollaborationDetailViewModel, CollaborationDetailViewModel.Factory>(
                creationCallback = { factory -> factory.create(key) },
            )
            CollaborationDetailRoute(
                viewModel = viewModel,
                navigateBack = navigator::goBack,
                navigateToDetail = navigator::navigateToEventDetail,
                navigateToMap = { brand ->
                    navigator.navigateToMap()
                    if (navigator.state.currentKey != MapNavKey.Map) navigator.navigateToMap()
                    bus.sendResult<MapResult>(
                        result = MapResult.SearchSelected(
                            keyword = brand.name,
                            type = SearchCompletionType.PHOTO_BOOTH,
                            filterGroup = SearchFilterGroup(brandIds = listOf(brand.id)),
                        ),
                        allowDuplicate = false,
                    )
                },
            )
        }
    }
}
