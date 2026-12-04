package com.example.vertex.data.common

import com.example.vertex.domain.model.ApiError
import com.example.vertex.domain.model.ApiResult
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

internal suspend fun <T> apiCall(block: suspend () -> T): ApiResult<T> =
    try {
        ApiResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        ApiResult.Failure(e.toApiError())
    } catch (e: IOException) {
        ApiResult.Failure(ApiError.NetworkUnavailable)
    } catch (e: SerializationException) {
        ApiResult.Failure(ApiError.Server)
    }

internal fun HttpException.toApiError(): ApiError = when (code()) {
    400 -> ApiError.BadRequest
    401 -> ApiError.Unauthorized
    403 -> ApiError.Forbidden
    404 -> ApiError.NotFound
    409 -> ApiError.Conflict
    413 -> ApiError.PayloadTooLarge
    422 -> ApiError.Unprocessable
    429 -> ApiError.TooManyRequests(response()?.headers()?.get("Retry-After")?.toIntOrNull())
    in 500..599 -> ApiError.Server
    else -> ApiError.Unknown
}
