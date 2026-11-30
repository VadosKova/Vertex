package com.example.vertex.data.passwordreset

import com.example.vertex.domain.model.ResetCodeInfo
import com.example.vertex.domain.model.ResetError
import com.example.vertex.domain.model.ResetResult
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class PasswordResetRepositoryTest {

    private class ThrowingApi(val t: Throwable) : PasswordResetApi {
        override suspend fun requestCode(body: ResetRequestBody): ResetRequestResponse = throw t
        override suspend fun verifyCode(body: VerifyCodeBody): VerifyCodeResponse = throw t
        override suspend fun confirm(body: ConfirmBody): DetailResponse = throw t
    }

    private fun repo(t: Throwable) = RemotePasswordResetRepository(ThrowingApi(t))

    private fun httpError(code: Int, body: String = "", retryAfter: String? = null): HttpException {
        val raw = okhttp3.Response.Builder()
            .code(code).message("error").protocol(Protocol.HTTP_1_1)
            .request(Request.Builder().url("http://localhost/").build())
            .apply { if (retryAfter != null) header("Retry-After", retryAfter) }
            .build()
        return HttpException(Response.error<Any>(body.toResponseBody("application/json".toMediaType()), raw))
    }

    private fun <T> ResetResult<T>.error() = (this as ResetResult.Failure).error

    @Test fun `request success maps the server answer`() = runTest {
        val api = object : PasswordResetApi {
            override suspend fun requestCode(body: ResetRequestBody) = ResetRequestResponse("j***@example.com", 45, 600)
            override suspend fun verifyCode(body: VerifyCodeBody) = error("unused")
            override suspend fun confirm(body: ConfirmBody) = error("unused")
        }
        val result = RemotePasswordResetRepository(api).requestCode("john@example.com")
        assertEquals(ResetResult.Success(ResetCodeInfo("j***@example.com", 45, 600)), result)
    }

    @Test fun `request 429 uses the Retry-After header, then falls back to the body`() = runTest {
        assertEquals(
            ResetError.TooManyRequests(30),
            repo(httpError(429, retryAfter = "30")).requestCode("a@b.co").error(),
        )
        assertEquals(
            ResetError.TooManyRequests(12),
            repo(httpError(429, """{"code":"too_many_requests","retry_after":12}""")).requestCode("a@b.co").error(),
        )
        assertEquals(ResetError.TooManyRequests(null), repo(httpError(429)).requestCode("a@b.co").error())
    }

    @Test fun `request maps 5xx, network, parse and unknown failures`() = runTest {
        assertEquals(ResetError.Server, repo(httpError(503)).requestCode("a@b.co").error())
        assertEquals(ResetError.NetworkUnavailable, repo(IOException("x")).requestCode("a@b.co").error())
        assertEquals(ResetError.Server, repo(SerializationException("x")).requestCode("a@b.co").error())
        assertEquals(ResetError.Unknown, repo(httpError(400)).requestCode("a@b.co").error())
    }

    @Test fun `verify returns the reset token`() = runTest {
        val api = object : PasswordResetApi {
            override suspend fun requestCode(body: ResetRequestBody) = error("unused")
            override suspend fun verifyCode(body: VerifyCodeBody): VerifyCodeResponse {
                assertEquals(VerifyCodeBody("a@b.co", "123456"), body)
                return VerifyCodeResponse("tok-1")
            }
            override suspend fun confirm(body: ConfirmBody) = error("unused")
        }
        assertEquals(ResetResult.Success("tok-1"), RemotePasswordResetRepository(api).verifyCode("a@b.co", "123456"))
    }

    @Test fun `verify 400 means InvalidCode, others use the common mapping`() = runTest {
        val body = """{"code":"invalid_code","detail":"Invalid or expired code."}"""
        assertEquals(ResetError.InvalidCode, repo(httpError(400, body)).verifyCode("a@b.co", "1").error())
        assertEquals(ResetError.TooManyRequests(5), repo(httpError(429, retryAfter = "5")).verifyCode("a@b.co", "1").error())
        assertEquals(ResetError.Server, repo(httpError(500)).verifyCode("a@b.co", "1").error())
    }

    @Test fun `confirm sends both passwords and succeeds`() = runTest {
        var sent: ConfirmBody? = null
        val api = object : PasswordResetApi {
            override suspend fun requestCode(body: ResetRequestBody) = error("unused")
            override suspend fun verifyCode(body: VerifyCodeBody) = error("unused")
            override suspend fun confirm(body: ConfirmBody): DetailResponse { sent = body; return DetailResponse("Password updated.") }
        }
        val result = RemotePasswordResetRepository(api).confirm("tok", "Secret123!", "Secret123!")
        assertEquals(ResetResult.Success(Unit), result)
        assertEquals(ConfirmBody("tok", "Secret123!", "Secret123!"), sent)
    }

    @Test fun `confirm distinguishes expired token, weak and identical password`() = runTest {
        val expired = """{"code":"invalid_token","detail":"The reset session is invalid or has expired."}"""
        val weak = """{"new_password":["Password must contain at least one digit.","Цей пароль надто поширений."]}"""
        val same = """{"new_password":["The new password must differ from the current one."]}"""
        assertEquals(ResetError.InvalidToken, repo(httpError(400, expired)).confirm("t", "p", "p").error())
        assertEquals(ResetError.WeakPassword, repo(httpError(400, weak)).confirm("t", "p", "p").error())
        assertEquals(ResetError.SamePassword, repo(httpError(400, same)).confirm("t", "p", "p").error())
        assertEquals(ResetError.Unknown, repo(httpError(400, "<html/>")).confirm("t", "p", "p").error())
        assertEquals(ResetError.Server, repo(httpError(500)).confirm("t", "p", "p").error())
    }

    @Test(expected = CancellationException::class)
    fun `cancellation is propagated`() = runTest {
        repo(CancellationException("cancelled")).requestCode("a@b.co")
    }

    @Test fun `server answers parse and request bodies use snake_case`() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val response = json.decodeFromString<ResetRequestResponse>(
            """{"detail":"If the account exists, a code has been sent.","email_masked":"j***@example.com","resend_after":45,"expires_in":600}""",
        )
        assertEquals(ResetRequestResponse("j***@example.com", 45, 600), response)
        assertEquals("tok", json.decodeFromString<VerifyCodeResponse>("""{"reset_token":"tok","expires_in":600}""").resetToken)
        val body = json.encodeToString(ConfirmBody.serializer(), ConfirmBody("t", "p1", "p2"))
        listOf("\"reset_token\":\"t\"", "\"new_password\":\"p1\"", "\"new_password_confirm\":\"p2\"")
            .forEach { assertTrue(body, body.contains(it)) }
    }
}
