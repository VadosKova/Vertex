package com.example.vertex.domain.usecase

import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.RegisterError
import com.example.vertex.domain.model.RegisterResult
import com.example.vertex.testutil.FakeAuthRepository
import com.example.vertex.testutil.FakeSessionStorage
import com.example.vertex.testutil.TEST_SESSION
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RegisterUseCaseTest {
    private val repo = FakeAuthRepository()
    private val storage = FakeSessionStorage()
    private val useCase = RegisterUseCase(repo, storage) { "uk" }

    @Test fun `success logs the user in by saving the returned session`() = runTest {
        val result = useCase("john@example.com", "John", Gender.MALE, "Secret123!")
        assertEquals(RegisterResult.Success(TEST_SESSION), result)
        assertEquals(TEST_SESSION, storage.state.value)
    }

    @Test fun `failure saves nothing`() = runTest {
        repo.registerResult = RegisterResult.Failure(RegisterError.Server)
        useCase("john@example.com", "John", Gender.MALE, "Secret123!")
        assertNull(storage.state.value)
    }

    @Test fun `input is normalized, password untouched, language from provider`() = runTest {
        useCase("  John.Doe@Example.COM ", "  Anna   Maria ", Gender.FEMALE, " Pa ss1! ")
        assertEquals(
            FakeAuthRepository.RegisterCall("john.doe@example.com", "Anna Maria", Gender.FEMALE, " Pa ss1! ", "uk"),
            repo.registerCalls.single(),
        )
    }
}
