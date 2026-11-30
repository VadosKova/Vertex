package com.example.vertex.data.passwordreset

import com.example.vertex.domain.model.ResetCodeInfo
import com.example.vertex.domain.model.ResetError
import com.example.vertex.domain.model.ResetResult
import com.example.vertex.domain.repository.PasswordResetRepository
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import retrofit2.HttpException

class RemotePasswordResetRepository(private val api: PasswordResetApi) : PasswordResetRepository {

    override suspend fun requestCode(email: String): ResetResult<ResetCodeInfo> =
        safe(mapHttp = { it.commonError() }) {
            val r = api.requestCode(ResetRequestBody(email))
            ResetCodeInfo(r.emailMasked, r.resendAfter, r.expiresIn)
        }

    override suspend fun verifyCode(email: String, code: String): ResetResult<String> =
        safe(mapHttp = { e -> if (e.code() == 400) ResetError.InvalidCode else e.commonError() }) {
            api.verifyCode(VerifyCodeBody(email, code)).resetToken
        }

    override suspend fun confirm(
        resetToken: String,
        newPassword: String,
        confirmPassword: String,
    ): ResetResult<Unit> =
        safe(mapHttp = { e -> if (e.code() == 400) e.confirmError() else e.commonError() }) {
            api.confirm(ConfirmBody(resetToken, newPassword, confirmPassword))
            Unit
        }

    private suspend fun <T> safe(mapHttp: (HttpException) -> ResetError, block: suspend () -> T): ResetResult<T> =
        try {
            ResetResult.Success(block())
        } catch (e: CancellationException) {
            throw e // не ковтаємо скасування корутини
        } catch (e: HttpException) {
            ResetResult.Failure(mapHttp(e))
        } catch (e: IOException) {
            ResetResult.Failure(ResetError.NetworkUnavailable)
        } catch (e: SerializationException) {
            ResetResult.Failure(ResetError.Server)
        }
}

/** 429 / 5xx / решта: однакова логіка для всіх трьох кроків. */
internal fun HttpException.commonError(): ResetError = when (code()) {
    429 -> ResetError.TooManyRequests(retryAfterSeconds())
    in 500..599 -> ResetError.Server
    else -> ResetError.Unknown
}

/**
 * 400 на кроці підтвердження: {"code":"invalid_token"} або {"new_password":[...]}.
 * Серверні коди (code) стабільні, а тексти залежать від мови, тому порівнюємо коди;
 * єдине виключення — «must differ from the current one» (фіксований англійський текст).
 */
internal fun HttpException.confirmError(): ResetError {
    val root = errorJson() ?: return ResetError.Unknown
    if ((root["code"] as? JsonPrimitive)?.content == "invalid_token") return ResetError.InvalidToken
    val passwordMessages = (root["new_password"] as? JsonArray)?.map { (it as? JsonPrimitive)?.content.orEmpty() }
    return when {
        passwordMessages == null -> ResetError.Unknown
        passwordMessages.any { it.contains("must differ", ignoreCase = true) } -> ResetError.SamePassword
        else -> ResetError.WeakPassword
    }
}

internal fun HttpException.retryAfterSeconds(): Int? =
    response()?.headers()?.get("Retry-After")?.toIntOrNull()
        ?: (errorJson()?.get("retry_after") as? JsonPrimitive)?.intOrNull

private fun HttpException.errorJson(): JsonObject? = try {
    response()?.errorBody()?.string()?.let { Json.parseToJsonElement(it).jsonObject }
} catch (e: Exception) {
    null
}
