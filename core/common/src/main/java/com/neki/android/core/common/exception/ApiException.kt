package com.neki.android.core.common.exception

open class NekiApiException(
    open val code: Int,
    override val message: String,
    override val cause: Throwable?,
) : Exception(message, cause)

class NoMorePoseException(
    override val code: Int,
    override val message: String,
    override val cause: Throwable?,
) : NekiApiException(code, message, cause)

class SharedPhotoUnavailableException(code: Int) :
    NekiApiException(code, "Shared photo is unavailable", cause = null)

class CollaborationRequestException(message: String, cause: Throwable) :
    NekiApiException(ApiErrorCode.COLLABORATION_BAD_REQUEST, message, cause)
