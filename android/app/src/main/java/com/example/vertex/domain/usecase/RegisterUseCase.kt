package com.example.vertex.domain.usecase

import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.RegisterResult
import com.example.vertex.domain.repository.AuthRepository
import com.example.vertex.domain.repository.SessionStorage
import com.example.vertex.domain.validation.RegistrationValidator

class RegisterUseCase(
    private val authRepository: AuthRepository,
    private val sessionStorage: SessionStorage,
    private val languageProvider: () -> String,
) {
    suspend operator fun invoke(
        email: String,
        username: String,
        gender: Gender,
        password: String,
    ): RegisterResult {
        val result = authRepository.register(
            email = email.trim().lowercase(),
            username = RegistrationValidator.normalizeUsername(username),
            gender = gender,
            password = password,
            language = languageProvider(),
        )
        if (result is RegisterResult.Success) sessionStorage.save(result.session)
        return result
    }
}
