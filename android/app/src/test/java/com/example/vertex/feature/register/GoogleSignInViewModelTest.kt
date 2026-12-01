package com.example.vertex.feature.register

import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.GoogleError
import com.example.vertex.domain.model.GoogleSignInResult
import com.example.vertex.domain.model.GoogleTokenResult
import com.example.vertex.domain.repository.GoogleAuthRepository
import com.example.vertex.domain.usecase.GoogleSignInUseCase
import com.example.vertex.testutil.FakeGoogleAuthRepository
import com.example.vertex.testutil.FakeSessionStorage
import com.example.vertex.testutil.MainDispatcherRule
import com.example.vertex.testutil.TEST_SESSION
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GoogleSignInViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakeGoogleAuthRepository()
    private val storage = FakeSessionStorage()
    private fun vm() = GoogleSignInViewModel(GoogleSignInUseCase(repo, storage))

    private fun TestScope.collect(vm: GoogleSignInViewModel): List<GoogleSignInEvent> {
        val events = mutableListOf<GoogleSignInEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(events) }
        return events
    }

    @Test fun `cancelled picker is silent`() = runTest {
        val vm = vm(); val events = collect(vm)
        vm.onTokenResult(GoogleTokenResult.Cancelled, null, Gender.MALE)
        assertTrue(events.isEmpty())
        assertTrue(repo.calls.isEmpty())
    }

    @Test fun `no account and generic failure show their messages without calling the server`() = runTest {
        val vm = vm(); val events = collect(vm)
        vm.onTokenResult(GoogleTokenResult.NoAccount, null, Gender.MALE)
        vm.onTokenResult(GoogleTokenResult.Failed, null, Gender.MALE)
        assertEquals(
            listOf<GoogleSignInEvent>(
                GoogleSignInEvent.Failed(GoogleFormError.NO_ACCOUNT),
                GoogleSignInEvent.Failed(GoogleFormError.FAILED),
            ),
            events,
        )
        assertTrue(repo.calls.isEmpty())
    }

    @Test fun `existing user goes to home (not new)`() = runTest {
        val vm = vm(); val events = collect(vm)
        vm.onTokenResult(GoogleTokenResult.Token("tok"), null, Gender.MALE)
        assertEquals(listOf<GoogleSignInEvent>(GoogleSignInEvent.SignedIn(isNewUser = false)), events)
        assertEquals(TEST_SESSION, storage.state.value)
        assertFalse(vm.state.value.isLoading)
    }

    @Test fun `new account or incomplete profile goes to onboarding`() = runTest {
        val vm = vm(); val events = collect(vm)
        repo.result = GoogleSignInResult.Success(TEST_SESSION, created = true, profileComplete = true)
        vm.onTokenResult(GoogleTokenResult.Token("t1"), "Anna", Gender.FEMALE)
        repo.result = GoogleSignInResult.Success(TEST_SESSION, created = false, profileComplete = false)
        vm.onTokenResult(GoogleTokenResult.Token("t2"), null, Gender.MALE)
        assertEquals(
            listOf<GoogleSignInEvent>(GoogleSignInEvent.SignedIn(true), GoogleSignInEvent.SignedIn(true)),
            events,
        )
    }

    @Test fun `form data is forwarded to the server`() = runTest {
        val vm = vm()
        vm.onTokenResult(GoogleTokenResult.Token("tok"), "Anna", Gender.FEMALE)
        assertEquals(FakeGoogleAuthRepository.Call("tok", "Anna", Gender.FEMALE), repo.calls.single())
    }

    @Test fun `server errors are mapped to messages and nothing is saved`() = runTest {
        mapOf(
            GoogleError.NetworkUnavailable to GoogleFormError.NETWORK,
            GoogleError.InvalidToken to GoogleFormError.FAILED,
            GoogleError.NotConfigured to GoogleFormError.NOT_CONFIGURED,
            GoogleError.AccountDisabled to GoogleFormError.ACCOUNT_DISABLED,
            GoogleError.TooManyRequests(5) to GoogleFormError.TOO_MANY_REQUESTS,
            GoogleError.Server to GoogleFormError.SERVER,
            GoogleError.Unknown to GoogleFormError.UNKNOWN,
        ).forEach { (error, expected) ->
            repo.result = GoogleSignInResult.Failure(error)
            val vm = vm(); val events = collect(vm)
            vm.onTokenResult(GoogleTokenResult.Token("tok"), null, Gender.MALE)
            assertEquals(GoogleSignInEvent.Failed(expected), events.last())
            assertFalse(vm.state.value.isLoading)
        }
        assertNull(storage.state.value)
    }

    @Test fun `second token while the first is being processed is ignored`() = runTest {
        val gate = CompletableDeferred<GoogleSignInResult>()
        var count = 0
        val slow = object : GoogleAuthRepository {
            override suspend fun signIn(idToken: String, username: String?, gender: Gender): GoogleSignInResult {
                count++; return gate.await()
            }
        }
        val vm = GoogleSignInViewModel(GoogleSignInUseCase(slow, storage))
        vm.onTokenResult(GoogleTokenResult.Token("a"), null, Gender.MALE)
        assertTrue(vm.state.value.isLoading)
        vm.onTokenResult(GoogleTokenResult.Token("b"), null, Gender.MALE)
        assertEquals(1, count)
        gate.complete(GoogleSignInResult.Success(TEST_SESSION, false, true))
        assertFalse(vm.state.value.isLoading)
    }
}
