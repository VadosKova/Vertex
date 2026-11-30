package com.example.vertex.domain.repository

import com.example.vertex.domain.model.ResetCodeInfo
import com.example.vertex.domain.model.ResetResult

interface PasswordResetRepository {
    suspend fun requestCode(email: String): ResetResult<ResetCodeInfo>

    suspend fun verifyCode(email: String, code: String): ResetResult<String>

    suspend fun confirm(resetToken: String, newPassword: String, confirmPassword: String): ResetResult<Unit>
}
