package com.example.vertex.domain.validation

enum class UsernameError { EMPTY, TOO_SHORT, TOO_LONG, INVALID }
enum class PasswordError { EMPTY, TOO_SHORT, TOO_LONG, NO_DIGIT, NO_SPECIAL }


object RegistrationValidator {
    const val USERNAME_MIN = 2
    const val USERNAME_MAX = 30
    const val PASSWORD_MIN = 8
    const val PASSWORD_MAX = 128

    fun normalizeUsername(raw: String): String =
        raw.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")

    fun validateUsername(raw: String): UsernameError? {
        val value = normalizeUsername(raw)
        return when {
            value.isEmpty() -> UsernameError.EMPTY
            value.length < USERNAME_MIN -> UsernameError.TOO_SHORT
            value.length > USERNAME_MAX -> UsernameError.TOO_LONG
            value.any { it.code < 32 } -> UsernameError.INVALID
            else -> null
        }
    }

    fun validatePassword(password: String): PasswordError? = when {
        password.isEmpty() -> PasswordError.EMPTY
        password.length < PASSWORD_MIN -> PasswordError.TOO_SHORT
        password.length > PASSWORD_MAX -> PasswordError.TOO_LONG
        password.none { it.isDigit() } -> PasswordError.NO_DIGIT
        password.none { !it.isLetterOrDigit() && !it.isWhitespace() } -> PasswordError.NO_SPECIAL
        else -> null
    }
}
