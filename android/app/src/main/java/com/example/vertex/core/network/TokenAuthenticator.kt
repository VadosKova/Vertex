package com.example.vertex.core.network

import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route


class TokenAuthenticator(
    private val tokens: TokenStore,
    private val refresher: TokenRefresher,
) : Authenticator {
    private val lock = Any()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (responseCount(response) >= 2) return null
        val sentToken = response.request.header("Authorization")?.removePrefix("Bearer ")?.trim()
            ?: return null

        synchronized(lock) {
            val current = tokens.accessToken()
            if (current != null && current != sentToken) return response.request.withToken(current)

            val refresh = tokens.refreshToken() ?: return null
            return when (val result = refresher.refresh(refresh)) {
                is RefreshResult.Success -> {
                    tokens.updateAccessToken(result.accessToken)
                    response.request.withToken(result.accessToken)
                }
                RefreshResult.Rejected -> {
                    tokens.clear()
                    null
                }
                RefreshResult.Unavailable -> null
            }
        }
    }

    private fun Request.withToken(token: String): Request =
        newBuilder().header("Authorization", "Bearer $token").build()

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) { count++; prior = prior.priorResponse }
        return count
    }
}
