package com.example.vertex.domain.usecase

import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.GoogleSignInResult
import com.example.vertex.domain.repository.GoogleAuthRepository
import com.example.vertex.domain.repository.SessionStorage
import com.example.vertex.domain.validation.RegistrationValidator

class GoogleSignInUseCase(
    private val repository: GoogleAuthRepository,
    private val sessionStorage: SessionStorage,
) {
    suspend operator fun invoke(idToken: String, username: String?, gender: Gender): GoogleSignInResult {
        val cleanName = username?.let(RegistrationValidator::normalizeUsername)?.takeIf { it.isNotEmpty() }
        val result = repository.signIn(idToken, cleanName, gender)
        if (result is GoogleSignInResult.Success) sessionStorage.save(result.session)
        return result
    }
}
