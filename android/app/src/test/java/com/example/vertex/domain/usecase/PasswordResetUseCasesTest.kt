package com.example.vertex.domain.usecase

import com.example.vertex.testutil.FakePasswordResetRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PasswordResetUseCasesTest {
    private val repo = FakePasswordResetRepository()

    @Test fun `email is trimmed and lowercased for the request`() = runTest {
        RequestPasswordResetUseCase(repo)("  John.Doe@Example.COM ")
        assertEquals(listOf("john.doe@example.com"), repo.requested)
    }

    @Test fun `verify normalizes the email and trims the code`() = runTest {
        VerifyResetCodeUseCase(repo)(" John@Example.com ", " 123456 ")
        assertEquals(listOf("john@example.com" to "123456"), repo.verified)
    }

    @Test fun `confirm passes passwords through untouched`() = runTest {
        ConfirmPasswordResetUseCase(repo)("tok", " Pa ss1! ", " Pa ss1! ")
        assertEquals(listOf(Triple("tok", " Pa ss1! ", " Pa ss1! ")), repo.confirmed)
    }
}
