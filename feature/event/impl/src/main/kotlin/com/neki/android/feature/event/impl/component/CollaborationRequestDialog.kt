package com.neki.android.feature.event.impl.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import com.neki.android.core.common.exception.CollaborationRequestException
import com.neki.android.core.designsystem.dialog.SingleButtonDialog

internal fun CombinedLoadStates.requestError(): CollaborationRequestException? =
    sequenceOf(refresh, append, prepend)
        .filterIsInstance<LoadState.Error>()
        .mapNotNull { it.error as? CollaborationRequestException }
        .firstOrNull()

@Composable
internal fun CollaborationRequestDialog(vararg errors: Throwable?) {
    val requestErrors = errors.filterIsInstance<CollaborationRequestException>()
    var dismissed by remember(requestErrors) { mutableStateOf(emptySet<CollaborationRequestException>()) }
    val error = requestErrors.firstOrNull { it !in dismissed } ?: return
    val dismiss = { dismissed = dismissed + error }
    SingleButtonDialog(
        title = "콜라보 소식을 불러올 수 없어요",
        content = error.message,
        buttonText = "확인",
        onDismissRequest = dismiss,
        onClick = dismiss,
    )
}
