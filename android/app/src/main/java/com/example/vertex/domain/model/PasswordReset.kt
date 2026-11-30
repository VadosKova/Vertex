package com.example.vertex.domain.model

data class ResetCodeInfo(
    val emailMasked: String,
    val resendAfterSeconds: Int,
    val expiresInSeconds: Int,
)

sealed interface ResetError {
    data object NetworkUnavailable : ResetError
    data class TooManyRequests(val retryAfterSeconds: Int?) : ResetError

    data object InvalidCode : ResetError

    data object InvalidToken : ResetError

    data object WeakPassword : ResetError

    data object SamePassword : ResetError

    data object Server : ResetError
    data object Unknown : ResetError
}

sealed interface ResetResult<out T> {
    data class Success<T>(val value: T) : ResetResult<T>
    data class Failure(val error: ResetError) : ResetResult<Nothing>
}
