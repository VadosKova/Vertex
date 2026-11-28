package com.example.vertex.domain.model

sealed interface RegisterError {
    /** 400 від сервера: які саме поля він відхилив. */
    data class Validation(
        val emailTaken: Boolean = false,
        val emailInvalid: Boolean = false,
        val usernameInvalid: Boolean = false,
        val passwordRejected: Boolean = false,
    ) : RegisterError

    data object NetworkUnavailable : RegisterError
    data class TooManyRequests(val retryAfterSeconds: Int?) : RegisterError
    data object Server : RegisterError
    data object Unknown : RegisterError
}

sealed interface RegisterResult {
    data class Success(val session: Session) : RegisterResult
    data class Failure(val error: RegisterError) : RegisterResult
}
