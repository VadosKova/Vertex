package com.example.vertex.data.passwordreset

import retrofit2.http.Body
import retrofit2.http.POST

interface PasswordResetApi {
    @POST("auth/password-reset/")
    suspend fun requestCode(@Body body: ResetRequestBody): ResetRequestResponse

    @POST("auth/password-reset/verify/")
    suspend fun verifyCode(@Body body: VerifyCodeBody): VerifyCodeResponse

    @POST("auth/password-reset/confirm/")
    suspend fun confirm(@Body body: ConfirmBody): DetailResponse
}
