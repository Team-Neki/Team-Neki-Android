package com.neki.android.feature.event.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

sealed interface EventNavKey : NavKey {

    @Serializable
    data object EventMain : EventNavKey
}
