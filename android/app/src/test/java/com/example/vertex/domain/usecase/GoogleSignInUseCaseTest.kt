package com.example.vertex.domain.usecase

import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.GoogleError
import com.example.vertex.domain.model.GoogleSignInResult
import com.example.vertex.testutil.FakeGoogleAuthRepository
import com.example.vertex.testutil.FakeSessionStorage
import com.example.vertex.testutil.TEST_SESSION
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleSignInUseCaseTest {
    private val repo = FakeGoogleAuthRepository()
    private val storage = FakeSessionStorage()
    private val useCase = GoogleSignInUseCase(repo, storage)

    @Test fun `success saves the session`() = runTest {
        useCase("token", null, Gender.MALE)
        assertEquals(TEST_SESSION, storage.state.value)
    }

    @Test fun `failure saves nothing`() = runTest {
        repo.result = GoogleSignInResult.Failure(GoogleError.InvalidToken)
        useCase("token", null, Gender.MALE)
        assertNull(storage.state.value)
    }

    @Test fun `username is normalized and blank becomes null`() = runTest {
        useCase("t1", "  Anna   Maria ", Gender.FEMALE)
        useCase("t2", "   ", Gender.FEMALE)
        useCase("t3", null, Gender.FEMALE)
        assertEquals("Anna Maria", repo.calls[0].username)
        assertNull(repo.calls[1].username)
        assertNull(repo.calls[2].username)
        assertEquals(Gender.FEMALE, repo.calls[0].gender)
    }

    @Test fun `onboarding is needed for new accounts and incomplete profiles only`() {
        fun r(created: Boolean, complete: Boolean) = GoogleSignInResult.Success(TEST_SESSION, created, complete)
        assertTrue(r(created = true, complete = true).needsOnboarding)
        assertTrue(r(created = false, complete = false).needsOnboarding)
        assertFalse(r(created = false, complete = true).needsOnboarding)
    }
}
