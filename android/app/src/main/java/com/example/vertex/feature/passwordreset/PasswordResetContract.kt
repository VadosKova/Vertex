package com.example.vertex.feature.passwordreset

import com.example.vertex.domain.validation.FieldError

const val OTP_LENGTH = 6

enum class CodeError { INCOMPLETE, INVALID }
enum class NewPasswordError { EMPTY, TOO_SHORT, TOO_LONG, NO_DIGIT, NO_SPECIAL, REJECTED, SAME }

enum class ResetFormError { NETWORK, TOO_MANY_REQUESTS, SERVER, UNKNOWN }

data class PasswordResetUiState(
    val email: String = "",
    val emailError: FieldError? = null,
    val maskedEmail: String = "",
    val code: String = "",
    val codeError: CodeError? = null,
    val resendSecondsLeft: Int = 0,
    val newPassword: String = "",
    val confirmPassword: String = "",
    val isNewPasswordVisible: Boolean = false,
    val isConfirmVisible: Boolean = false,
    val passwordError: NewPasswordError? = null,
    val confirmMismatch: Boolean = false,
    val isLoading: Boolean = false,
    val formError: ResetFormError? = null,
)

sealed interface PasswordResetEvent {
    data object CodeSent : PasswordResetEvent
    data object CodeVerified : PasswordResetEvent
    data object PasswordChanged : PasswordResetEvent
    data object SessionExpired : PasswordResetEvent
}
