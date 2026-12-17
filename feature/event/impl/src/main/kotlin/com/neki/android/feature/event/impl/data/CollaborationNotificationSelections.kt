package com.neki.android.feature.event.impl.data

import javax.inject.Inject
import javax.inject.Singleton

// The mock has no endpoint for starting or querying a collaboration notification.
@Singleton
internal class CollaborationNotificationSelections @Inject constructor() {
    private val enabledIds = mutableSetOf<Long>()

    fun isEnabled(id: Long): Boolean = id in enabledIds

    fun enable(id: Long) {
        enabledIds.add(id)
    }
}
