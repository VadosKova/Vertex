package com.example.vertex.domain.repository

import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.GoogleSignInResult

interface GoogleAuthRepository {
    suspend fun signIn(idToken: String, username: String?, gender: Gender): GoogleSignInResult
}
