package com.example.vertex.domain.usecase

import com.example.vertex.testutil.FakeAuthRepository
import com.example.vertex.testutil.FakeSessionStorage
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginRememberMeTest {
    private val repo = FakeAuthRepository()
    private val storage = FakeSessionStorage()
    private val useCase = LoginUseCase(repo, storage)

    @Test fun `checked - the saved session is remembered`() = runTest {
        useCase("a@b.co", "x", rememberMe = true)
        assertTrue(storage.state.value!!.rememberMe)
    }

    @Test fun `unchecked - the saved session is session-only`() = runTest {
        useCase("a@b.co", "x", rememberMe = false)
        assertFalse(storage.state.value!!.rememberMe)
    }
}
