package com.example.vertex.data.google

import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.GoogleError
import com.example.vertex.domain.model.GoogleSignInResult
import com.example.vertex.domain.repository.GoogleAuthRepository
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

class RemoteGoogleAuthRepository(private val api: GoogleAuthApi) : GoogleAuthRepository {

    override suspend fun signIn(idToken: String, username: String?, gender: Gender): GoogleSignInResult =
        try {
            val response = api.signIn(GoogleLoginRequest(idToken, username, gender.apiValue))
            GoogleSignInResult.Success(response.toSession(), response.created, response.profileComplete)
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            GoogleSignInResult.Failure(e.toGoogleError())
        } catch (e: IOException) {
            GoogleSignInResult.Failure(GoogleError.NetworkUnavailable)
        } catch (e: SerializationException) {
            GoogleSignInResult.Failure(GoogleError.Server)
        }
}

internal fun HttpException.toGoogleError(): GoogleError = when (code()) {
    401 -> GoogleError.InvalidToken
    403 -> GoogleError.AccountDisabled
    503 -> GoogleError.NotConfigured
    429 -> GoogleError.TooManyRequests(response()?.headers()?.get("Retry-After")?.toIntOrNull())
    in 500..599 -> GoogleError.Server
    else -> GoogleError.Unknown
}
