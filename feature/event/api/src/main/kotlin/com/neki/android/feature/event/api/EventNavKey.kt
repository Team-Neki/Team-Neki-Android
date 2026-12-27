package com.neki.android.feature.event.api

import androidx.navigation3.runtime.NavKey
import com.neki.android.core.navigation.main.MainNavigator
import kotlinx.serialization.Serializable

sealed interface EventNavKey : NavKey {

    @Serializable
    data object EventMain : EventNavKey

    @Serializable
    data class EventList(val brandIds: List<Long>) : EventNavKey

    @Serializable
    data class EventDetail(val id: Long) : EventNavKey
}

fun MainNavigator.navigateToEventMain() {
    navigate(EventNavKey.EventMain)
}

fun MainNavigator.navigateToEventList(brandIds: List<Long>) {
    navigate(EventNavKey.EventList(brandIds))
}

fun MainNavigator.navigateToEventDetail(id: Long) {
    navigate(EventNavKey.EventDetail(id))
}
