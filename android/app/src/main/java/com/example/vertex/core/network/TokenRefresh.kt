package com.example.vertex.core.network

import java.io.IOException
import kotlinx.serialization.Serializable
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.POST

@Serializable
data class RefreshBody(val refresh: String)

@Serializable
data class RefreshResponse(val access: String)

interface TokenRefreshApi {
    @POST("auth/token/refresh/")
    fun refresh(@Body body: RefreshBody): Call<RefreshResponse>
}

sealed interface RefreshResult {
    data class Success(val accessToken: String) : RefreshResult
    data object Rejected : RefreshResult
    data object Unavailable : RefreshResult
}

fun interface TokenRefresher {
    fun refresh(refreshToken: String): RefreshResult
}

class RetrofitTokenRefresher(private val api: TokenRefreshApi) : TokenRefresher {
    override fun refresh(refreshToken: String): RefreshResult = try {
        val response = api.refresh(RefreshBody(refreshToken)).execute()
        val access = response.body()?.access
        when {
            response.isSuccessful && access != null -> RefreshResult.Success(access)
            response.code() == 400 || response.code() == 401 -> RefreshResult.Rejected
            else -> RefreshResult.Unavailable
        }
    } catch (e: IOException) {
        RefreshResult.Unavailable
    }
}
