package com.example.vertex.data.passwordreset

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ResetRequestBody(val email: String)

@Serializable
data class ResetRequestResponse(
    @SerialName("email_masked") val emailMasked: String = "",
    @SerialName("resend_after") val resendAfter: Int = 45,
    @SerialName("expires_in") val expiresIn: Int = 600,
)

@Serializable
data class VerifyCodeBody(val email: String, val code: String)

@Serializable
data class VerifyCodeResponse(@SerialName("reset_token") val resetToken: String)

@Serializable
data class ConfirmBody(
    @SerialName("reset_token") val resetToken: String,
    @SerialName("new_password") val newPassword: String,
    @SerialName("new_password_confirm") val newPasswordConfirm: String,
)

@Serializable
data class DetailResponse(val detail: String = "")
