package com.example.vertex.feature.register

import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.RegisterError

enum class UsernameFieldError { EMPTY, TOO_SHORT, TOO_LONG, INVALID }
enum class EmailFieldError { EMPTY, INVALID, TAKEN }
enum class PasswordFieldError { EMPTY, TOO_SHORT, TOO_LONG, NO_DIGIT, NO_SPECIAL, REJECTED }
enum class RegisterFormError { NETWORK, TOO_MANY_REQUESTS, SERVER, UNKNOWN }

data class RegisterUiState(
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val gender: Gender = Gender.MALE,
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val usernameError: UsernameFieldError? = null,
    val emailError: EmailFieldError? = null,
    val passwordError: PasswordFieldError? = null,
    val formError: RegisterFormError? = null,
)

sealed interface RegisterEvent {
    data object Registered : RegisterEvent
}

internal fun RegisterError.toFormError(): RegisterFormError? = when (this) {
    is RegisterError.Validation -> null
    RegisterError.NetworkUnavailable -> RegisterFormError.NETWORK
    is RegisterError.TooManyRequests -> RegisterFormError.TOO_MANY_REQUESTS
    RegisterError.Server -> RegisterFormError.SERVER
    RegisterError.Unknown -> RegisterFormError.UNKNOWN
}
