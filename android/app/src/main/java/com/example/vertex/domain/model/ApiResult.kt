package com.example.vertex.domain.model

sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>
    data class Failure(val error: ApiError) : ApiResult<Nothing>
}

sealed interface ApiError {
    data object NetworkUnavailable : ApiError
    data object Unauthorized : ApiError
    data object Forbidden : ApiError
    data object NotFound : ApiError
    data object Conflict : ApiError
    data object PayloadTooLarge : ApiError
    data object BadRequest : ApiError
    data object Unprocessable : ApiError
    data class TooManyRequests(val retryAfterSeconds: Int?) : ApiError
    data object Server : ApiError
    data object Unknown : ApiError
}

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(value))
    is ApiResult.Failure -> this
}
