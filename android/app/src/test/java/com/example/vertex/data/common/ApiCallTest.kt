package com.example.vertex.data.common

import com.example.vertex.domain.model.ApiError
import com.example.vertex.domain.model.ApiResult
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class ApiCallTest {
    private fun http(code: Int, retryAfter: String? = null): HttpException {
        val raw = okhttp3.Response.Builder()
            .code(code).message("x").protocol(Protocol.HTTP_1_1)
            .request(Request.Builder().url("http://localhost/").build())
            .apply { if (retryAfter != null) header("Retry-After", retryAfter) }
            .build()
        return HttpException(Response.error<Any>("{}".toResponseBody("application/json".toMediaType()), raw))
    }

    private suspend fun errorOf(t: Throwable) = (apiCall<Unit> { throw t } as ApiResult.Failure).error

    @Test fun `success is wrapped`() = runTest {
        assertEquals(ApiResult.Success(7), apiCall { 7 })
    }

    @Test fun `http codes map to typed errors`() = runTest {
        assertEquals(ApiError.BadRequest, errorOf(http(400)))
        assertEquals(ApiError.Unauthorized, errorOf(http(401)))
        assertEquals(ApiError.Forbidden, errorOf(http(403)))
        assertEquals(ApiError.NotFound, errorOf(http(404)))
        assertEquals(ApiError.Conflict, errorOf(http(409)))
        assertEquals(ApiError.PayloadTooLarge, errorOf(http(413)))
        assertEquals(ApiError.Unprocessable, errorOf(http(422)))
        assertEquals(ApiError.TooManyRequests(12), errorOf(http(429, "12")))
        assertEquals(ApiError.TooManyRequests(null), errorOf(http(429)))
        assertEquals(ApiError.Server, errorOf(http(503)))
        assertEquals(ApiError.Unknown, errorOf(http(418)))
    }

    @Test fun `io and parse errors`() = runTest {
        assertEquals(ApiError.NetworkUnavailable, errorOf(IOException("x")))
        assertEquals(ApiError.Server, errorOf(SerializationException("x")))
    }

    @Test(expected = CancellationException::class)
    fun `cancellation is rethrown`() = runTest { errorOf(CancellationException("x")) }
}
