package com.example.vertex.domain.model

sealed interface GoogleTokenResult {
    data class Token(val idToken: String) : GoogleTokenResult
    data object Cancelled : GoogleTokenResult
    data object NoAccount : GoogleTokenResult
    data object Failed : GoogleTokenResult
}

sealed interface GoogleError {
    data object NetworkUnavailable : GoogleError
    data object InvalidToken : GoogleError
    data object NotConfigured : GoogleError
    data object AccountDisabled : GoogleError
    data class TooManyRequests(val retryAfterSeconds: Int?) : GoogleError
    data object Server : GoogleError
    data object Unknown : GoogleError
}

sealed interface GoogleSignInResult {
    data class Success(
        val session: Session,
        val created: Boolean,
        val profileComplete: Boolean,
    ) : GoogleSignInResult {
        val needsOnboarding: Boolean get() = created || !profileComplete
    }

    data class Failure(val error: GoogleError) : GoogleSignInResult
}
