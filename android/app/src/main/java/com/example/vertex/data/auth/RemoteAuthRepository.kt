package com.example.vertex.data.auth

import com.example.vertex.domain.model.AuthError
import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.LoginResult
import com.example.vertex.domain.model.RegisterError
import com.example.vertex.domain.model.RegisterResult
import com.example.vertex.domain.repository.AuthRepository
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import retrofit2.HttpException

class RemoteAuthRepository(private val api: AuthApi) : AuthRepository {

    override suspend fun login(email: String, password: String, rememberMe: Boolean): LoginResult =
        try {
            LoginResult.Success(api.login(LoginRequest(email, password, rememberMe)).toSession())
        } catch (e: CancellationException) {
            throw e // не ковтаємо скасування корутини
        } catch (e: HttpException) {
            LoginResult.Failure(e.toAuthError())
        } catch (e: IOException) {
            LoginResult.Failure(AuthError.NetworkUnavailable)
        } catch (e: SerializationException) {
            LoginResult.Failure(AuthError.Server)
        }

    override suspend fun register(
        email: String,
        username: String,
        gender: Gender,
        password: String,
        language: String,
    ): RegisterResult =
        try {
            val request = RegisterRequest(email, username, gender.apiValue, password, language)
            RegisterResult.Success(api.register(request).toSession())
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            RegisterResult.Failure(e.toRegisterError())
        } catch (e: IOException) {
            RegisterResult.Failure(RegisterError.NetworkUnavailable)
        } catch (e: SerializationException) {
            RegisterResult.Failure(RegisterError.Server)
        }
}

internal fun HttpException.toAuthError(): AuthError = when (code()) {
    400, 401 -> AuthError.InvalidCredentials
    429 -> AuthError.TooManyRequests(retryAfter())
    in 500..599 -> AuthError.Server
    else -> AuthError.Unknown
}

internal fun HttpException.toRegisterError(): RegisterError = when (code()) {
    400 -> parseValidationErrors() ?: RegisterError.Unknown
    429 -> RegisterError.TooManyRequests(retryAfter())
    in 500..599 -> RegisterError.Server
    else -> RegisterError.Unknown
}

private fun HttpException.retryAfter(): Int? = response()?.headers()?.get("Retry-After")?.toIntOrNull()

/**
 * DRF повертає помилки у вигляді {"email": ["..."], "username": ["..."], "password": ["..."]}.
 * Тексти сервера англійською, тому користувачу показуємо власні локалізовані повідомлення,
 * а з відповіді беремо лише ЯКІ поля відхилено. Єдиний виняток — "already exists" для e-mail.
 */
private fun HttpException.parseValidationErrors(): RegisterError.Validation? = try {
    val body = response()?.errorBody()?.string() ?: return null
    val root = Json.parseToJsonElement(body).jsonObject
    fun messages(key: String): List<String> =
        (root[key] as? JsonArray)?.map { (it as? JsonPrimitive)?.content.orEmpty() }.orEmpty()

    val email = messages("email")
    val taken = email.any { it.contains("already exists", ignoreCase = true) }
    val result = RegisterError.Validation(
        emailTaken = taken,
        emailInvalid = email.isNotEmpty() && !taken,
        usernameInvalid = messages("username").isNotEmpty(),
        passwordRejected = messages("password").isNotEmpty(),
    )
    if (result == RegisterError.Validation()) null else result
} catch (e: Exception) {
    null
}
