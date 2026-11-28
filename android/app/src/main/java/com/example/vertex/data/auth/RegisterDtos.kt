package com.example.vertex.data.auth

import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequest(
    val email: String,
    val username: String,
    val gender: String,
    val password: String,
    val language: String,
)
// Відповідь POST auth/register/ має той самий формат, що й логін: {user, access, refresh} → LoginResponse.
