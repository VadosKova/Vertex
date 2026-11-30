package com.example.vertex.testutil

import com.example.vertex.domain.model.ResetCodeInfo
import com.example.vertex.domain.model.ResetResult
import com.example.vertex.domain.repository.PasswordResetRepository

class FakePasswordResetRepository : PasswordResetRepository {
    var requestResult: ResetResult<ResetCodeInfo> =
        ResetResult.Success(ResetCodeInfo("j***@example.com", resendAfterSeconds = 45, expiresInSeconds = 600))
    var verifyResult: ResetResult<String> = ResetResult.Success("reset-token")
    var confirmResult: ResetResult<Unit> = ResetResult.Success(Unit)

    val requested = mutableListOf<String>()
    val verified = mutableListOf<Pair<String, String>>()
    val confirmed = mutableListOf<Triple<String, String, String>>()

    override suspend fun requestCode(email: String): ResetResult<ResetCodeInfo> {
        requested += email; return requestResult
    }

    override suspend fun verifyCode(email: String, code: String): ResetResult<String> {
        verified += email to code; return verifyResult
    }

    override suspend fun confirm(resetToken: String, newPassword: String, confirmPassword: String): ResetResult<Unit> {
        confirmed += Triple(resetToken, newPassword, confirmPassword); return confirmResult
    }
}
