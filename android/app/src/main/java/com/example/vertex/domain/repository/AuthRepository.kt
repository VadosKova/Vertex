package com.example.vertex.domain.repository

import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.LoginResult
import com.example.vertex.domain.model.RegisterResult

interface AuthRepository {
    suspend fun login(email: String, password: String, rememberMe: Boolean): LoginResult

    suspend fun register(
        email: String,
        username: String,
        gender: Gender,
        password: String,
        language: String,
    ): RegisterResult
}
