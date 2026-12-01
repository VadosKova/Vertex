package com.example.vertex.data.google

import com.example.vertex.core.network.ApiClient
import com.example.vertex.data.auth.UserDto
import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.GoogleError
import com.example.vertex.domain.model.GoogleSignInResult
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class GoogleAuthRepositoryTest {

    private fun repoThatThrows(t: Throwable) = RemoteGoogleAuthRepository(object : GoogleAuthApi {
        override suspend fun signIn(body: GoogleLoginRequest): GoogleLoginResponse = throw t
    })

    private fun httpError(code: Int, retryAfter: String? = null): HttpException {
        val raw = okhttp3.Response.Builder()
            .code(code).message("error").protocol(Protocol.HTTP_1_1)
            .request(Request.Builder().url("http://localhost/").build())
            .apply { if (retryAfter != null) header("Retry-After", retryAfter) }
            .build()
        return HttpException(Response.error<Any>("{}".toResponseBody("application/json".toMediaType()), raw))
    }

    private suspend fun failureOf(t: Throwable): GoogleError =
        (repoThatThrows(t).signIn("tok", null, Gender.MALE) as GoogleSignInResult.Failure).error

    @Test fun `server codes map to errors (see GoogleLoginView)`() = runTest {
        assertEquals(GoogleError.InvalidToken, failureOf(httpError(401)))
        assertEquals(GoogleError.AccountDisabled, failureOf(httpError(403)))
        assertEquals(GoogleError.NotConfigured, failureOf(httpError(503)))
        assertEquals(GoogleError.TooManyRequests(20), failureOf(httpError(429, "20")))
        assertEquals(GoogleError.Server, failureOf(httpError(500)))
        assertEquals(GoogleError.Unknown, failureOf(httpError(400)))
    }

    @Test fun `network and parse failures`() = runTest {
        assertEquals(GoogleError.NetworkUnavailable, failureOf(IOException("offline")))
        assertEquals(GoogleError.Server, failureOf(SerializationException("bad")))
    }

    @Test(expected = CancellationException::class)
    fun `cancellation is propagated`() = runTest { failureOf(CancellationException("x")) }

    @Test fun `success maps session, created and profile_complete`() = runTest {
        var sent: GoogleLoginRequest? = null
        val repo = RemoteGoogleAuthRepository(object : GoogleAuthApi {
            override suspend fun signIn(body: GoogleLoginRequest): GoogleLoginResponse {
                sent = body
                return GoogleLoginResponse("acc", "ref", UserDto(4, "a@b.co", "Anna", "", "uk"), created = true, profileComplete = false)
            }
        })
        val result = repo.signIn("id-token", "Anna", Gender.FEMALE) as GoogleSignInResult.Success
        assertEquals(GoogleLoginRequest("id-token", "Anna", "female"), sent)
        assertEquals("acc", result.session.accessToken)
        assertTrue(result.created); assertFalse(result.profileComplete)
        assertTrue(result.needsOnboarding)
    }

    @Test fun `request omits null fields so DRF does not reject them`() {
        val body = ApiClient.json.encodeToString(GoogleLoginRequest.serializer(), GoogleLoginRequest("tok", null, "male"))
        assertTrue(body, body.contains("\"id_token\":\"tok\""))
        assertTrue(body, body.contains("\"gender\":\"male\""))
        assertFalse(body, body.contains("username"))
    }

    @Test fun `server answer parses (created 201 and existing 200 share the format)`() {
        val payload = """{"user":{"id":1,"email":"a@b.co","username":"A","gender":"male","language":"uk","theme":"system"},
            "access":"a","refresh":"r","created":false,"profile_complete":true}"""
        val r = ApiClient.json.decodeFromString<GoogleLoginResponse>(payload)
        assertFalse(r.created); assertTrue(r.profileComplete)
        assertEquals("a", r.toSession().accessToken)
    }
}
