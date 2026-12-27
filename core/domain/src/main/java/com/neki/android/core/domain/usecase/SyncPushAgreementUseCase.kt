package com.neki.android.core.domain.usecase

import com.neki.android.core.dataapi.repository.NotificationRepository
import javax.inject.Inject

class SyncPushAgreementUseCase @Inject constructor(
    private val notificationRepository: NotificationRepository,
) {
    suspend operator fun invoke(isGranted: Boolean): Result<Unit> {
        val token = notificationRepository.getPushToken() ?: return Result.success(Unit)
        return notificationRepository.updateNotification(token, isGranted)
    }
}
