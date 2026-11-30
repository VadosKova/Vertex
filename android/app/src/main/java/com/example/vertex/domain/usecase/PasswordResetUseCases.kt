package com.example.vertex.domain.usecase

import com.example.vertex.domain.model.ResetCodeInfo
import com.example.vertex.domain.model.ResetResult
import com.example.vertex.domain.repository.PasswordResetRepository

private fun normalizeEmail(email: String) = email.trim().lowercase()

class RequestPasswordResetUseCase(private val repository: PasswordResetRepository) {
    suspend operator fun invoke(email: String): ResetResult<ResetCodeInfo> =
        repository.requestCode(normalizeEmail(email))
}

class VerifyResetCodeUseCase(private val repository: PasswordResetRepository) {
    suspend operator fun invoke(email: String, code: String): ResetResult<String> =
        repository.verifyCode(normalizeEmail(email), code.trim())
}

class ConfirmPasswordResetUseCase(private val repository: PasswordResetRepository) {
    suspend operator fun invoke(resetToken: String, newPassword: String, confirmPassword: String): ResetResult<Unit> =
        repository.confirm(resetToken, newPassword, confirmPassword)
}
