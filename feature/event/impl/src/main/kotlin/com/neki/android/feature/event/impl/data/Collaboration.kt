package com.neki.android.feature.event.impl.data

import com.neki.android.core.model.CollaborationStatus

internal fun CollaborationStatus.relatedStatus(): CollaborationStatus =
    if (this == CollaborationStatus.ENDED) CollaborationStatus.ONGOING else this

internal fun <T> Set<T>.toggleSelection(value: T): Set<T> =
    if (value in this) this - value else this + value
