package com.example.vertex.data.google

import com.example.vertex.data.auth.UserDto
import com.example.vertex.domain.model.Session
import com.example.vertex.domain.model.User
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.POST

@Serializable
data class GoogleLoginRequest(
    @SerialName("id_token") val idToken: String,
    val username: String? = null,
    val gender: String? = null,
)

@Serializable
data class GoogleLoginResponse(
    val access: String,
    val refresh: String,
    val user: UserDto,
    val created: Boolean = false,
    @SerialName("profile_complete") val profileComplete: Boolean = true,
)

fun GoogleLoginResponse.toSession() = Session(
    accessToken = access,
    refreshToken = refresh,
    user = User(user.id, user.email, user.username, user.gender, user.language),
)

interface GoogleAuthApi {
    @POST("auth/google/")
    suspend fun signIn(@Body body: GoogleLoginRequest): GoogleLoginResponse
}
