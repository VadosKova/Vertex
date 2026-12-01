package com.example.vertex.testutil

import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.GoogleSignInResult
import com.example.vertex.domain.repository.GoogleAuthRepository

class FakeGoogleAuthRepository(
    var result: GoogleSignInResult =
        GoogleSignInResult.Success(TEST_SESSION, created = false, profileComplete = true),
) : GoogleAuthRepository {
    data class Call(val idToken: String, val username: String?, val gender: Gender)

    val calls = mutableListOf<Call>()

    override suspend fun signIn(idToken: String, username: String?, gender: Gender): GoogleSignInResult {
        calls += Call(idToken, username, gender)
        return result
    }
}
