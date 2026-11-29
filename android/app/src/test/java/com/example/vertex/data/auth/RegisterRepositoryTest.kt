package com.example.vertex.data.auth

import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.RegisterError
import com.example.vertex.domain.model.RegisterResult
import java.io.IOException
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

class RegisterRepositoryTest {

    private fun repoThatThrows(t: Throwable) = RemoteAuthRepository(object : AuthApi {
        override suspend fun login(body: LoginRequest): LoginResponse = throw t
        override suspend fun register(body: RegisterRequest): LoginResponse = throw t
    })

    private fun httpError(code: Int, body: String = "", retryAfter: String? = null): HttpException {
        val raw = okhttp3.Response.Builder()
            .code(code).message("error").protocol(Protocol.HTTP_1_1)
            .request(Request.Builder().url("http://localhost/").build())
            .apply { if (retryAfter != null) header("Retry-After", retryAfter) }
            .build()
        return HttpException(Response.error<Any>(body.toResponseBody("application/json".toMediaType()), raw))
    }

    private suspend fun failureOf(t: Throwable): RegisterError =
        (repoThatThrows(t).register("a@b.co", "Anna", Gender.FEMALE, "Secret123!", "uk")
            as RegisterResult.Failure).error

    @Test fun `email already exists is detected from the server message`() = runTest {
        val body = """{"email":["A user with this email already exists."]}"""
        assertEquals(RegisterError.Validation(emailTaken = true), failureOf(httpError(400, body)))
    }

    @Test fun `email taken is detected in the Ukrainian server message too`() = runTest {
        val body = """{"email":["Користувач з таким Email вже існує."]}"""
        assertEquals(RegisterError.Validation(emailTaken = true), failureOf(httpError(400, body)))
    }

    @Test fun `other email problems map to emailInvalid`() = runTest {
        val body = """{"email":["Enter a valid email address."]}"""
        assertEquals(RegisterError.Validation(emailInvalid = true), failureOf(httpError(400, body)))
    }

    @Test fun `username and password rejections are reported per field`() = runTest {
        val body = """{"username":["Username must be at least 2 characters."],
            "password":["Password must contain at least one digit.","This password is too common."]}"""
        assertEquals(
            RegisterError.Validation(usernameInvalid = true, passwordRejected = true),
            failureOf(httpError(400, body)),
        )
    }

    @Test fun `400 with unparsable or unknown body is Unknown`() = runTest {
        assertEquals(RegisterError.Unknown, failureOf(httpError(400, "<html>oops</html>")))
        assertEquals(RegisterError.Unknown, failureOf(httpError(400, """{"gender":["bad"]}""")))
        assertEquals(RegisterError.Unknown, failureOf(httpError(400, "")))
    }

    @Test fun `429 keeps Retry-After, 5xx is Server, network is NetworkUnavailable`() = runTest {
        assertEquals(RegisterError.TooManyRequests(30), failureOf(httpError(429, retryAfter = "30")))
        assertEquals(RegisterError.Server, failureOf(httpError(502)))
        assertEquals(RegisterError.NetworkUnavailable, failureOf(IOException("offline")))
        assertEquals(RegisterError.Server, failureOf(SerializationException("bad")))
    }

    @Test fun `success sends api values and returns the mapped session`() = runTest {
        var sent: RegisterRequest? = null
        val repo = RemoteAuthRepository(object : AuthApi {
            override suspend fun login(body: LoginRequest): LoginResponse = error("unused")
            override suspend fun register(body: RegisterRequest): LoginResponse {
                sent = body
                return LoginResponse("acc", "ref", UserDto(9, "a@b.co", "Anna", "female", "uk"))
            }
        })
        val result = repo.register("a@b.co", "Anna", Gender.FEMALE, "Secret123!", "uk")
        assertEquals(RegisterRequest("a@b.co", "Anna", "female", "Secret123!", "uk"), sent)
        assertTrue(result is RegisterResult.Success)
        assertEquals("Anna", (result as RegisterResult.Success).session.user.username)
    }

    @Test fun `request json has the fields the Django serializer expects`() {
        val json = Json { encodeDefaults = true }.encodeToString(
            RegisterRequest.serializer(), RegisterRequest("a@b.co", "Anna", "male", "pw", "en"),
        )
        listOf(
            "\"email\":\"a@b.co\"", "\"username\":\"Anna\"", "\"gender\":\"male\"",
            "\"password\":\"pw\"", "\"language\":\"en\"",
        ).forEach { assertTrue(json, json.contains(it)) }
    }
}
