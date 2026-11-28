package com.example.vertex.feature.register

import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.RegisterError
import com.example.vertex.domain.model.RegisterResult
import com.example.vertex.domain.repository.AuthRepository
import com.example.vertex.domain.usecase.RegisterUseCase
import com.example.vertex.testutil.FakeAuthRepository
import com.example.vertex.testutil.FakeSessionStorage
import com.example.vertex.testutil.MainDispatcherRule
import com.example.vertex.testutil.TEST_SESSION
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RegisterViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakeAuthRepository()
    private val storage = FakeSessionStorage()
    private fun vm() = RegisterViewModel(RegisterUseCase(repo, storage) { "uk" })

    private fun RegisterViewModel.fill(
        username: String = "John", email: String = "john@example.com", password: String = "Secret123!",
    ) {
        onUsernameChange(username); onEmailChange(email); onPasswordChange(password)
    }

    @Test fun `initial state matches the design`() {
        val s = vm().state.value
        assertEquals(Gender.MALE, s.gender)
        assertFalse(s.isLoading); assertFalse(s.isPasswordVisible)
        assertNull(s.formError)
    }

    @Test fun `empty form shows three field errors and makes no request`() {
        val vm = vm()
        vm.onSubmit()
        val s = vm.state.value
        assertEquals(UsernameFieldError.EMPTY, s.usernameError)
        assertEquals(EmailFieldError.EMPTY, s.emailError)
        assertEquals(PasswordFieldError.EMPTY, s.passwordError)
        assertTrue(repo.registerCalls.isEmpty())
    }

    @Test fun `weak password is caught on the client`() {
        val vm = vm().apply { fill(password = "abcdefgh") }
        vm.onSubmit()
        assertEquals(PasswordFieldError.NO_DIGIT, vm.state.value.passwordError)
        assertNull(vm.state.value.usernameError)
        assertTrue(repo.registerCalls.isEmpty())
    }

    @Test fun `username input is capped at 30 characters`() {
        val vm = vm()
        vm.onUsernameChange("a".repeat(50))
        assertEquals(30, vm.state.value.username.length)
    }

    @Test fun `successful registration stores session and emits Registered`() = runTest {
        val vm = vm().apply { fill(); onGenderSelected(Gender.FEMALE) }
        val events = mutableListOf<RegisterEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(events) }

        vm.onSubmit()

        assertEquals(listOf<RegisterEvent>(RegisterEvent.Registered), events)
        assertEquals(TEST_SESSION, storage.state.value)
        assertFalse(vm.state.value.isLoading)
        assertEquals(Gender.FEMALE, repo.registerCalls.single().gender)
    }

    @Test fun `server says email is taken - error appears on the email field`() {
        repo.registerResult = RegisterResult.Failure(RegisterError.Validation(emailTaken = true))
        val vm = vm().apply { fill() }
        vm.onSubmit()
        assertEquals(EmailFieldError.TAKEN, vm.state.value.emailError)
        assertNull(vm.state.value.formError)
        assertEquals("Secret123!", vm.state.value.password)
        assertFalse(vm.state.value.isLoading)
    }

    @Test fun `server rejects password and username`() {
        repo.registerResult = RegisterResult.Failure(
            RegisterError.Validation(usernameInvalid = true, passwordRejected = true, emailInvalid = true),
        )
        val vm = vm().apply { fill() }
        vm.onSubmit()
        assertEquals(UsernameFieldError.INVALID, vm.state.value.usernameError)
        assertEquals(PasswordFieldError.REJECTED, vm.state.value.passwordError)
        assertEquals(EmailFieldError.INVALID, vm.state.value.emailError)
    }

    @Test fun `non-field errors go to the banner`() {
        mapOf(
            RegisterError.NetworkUnavailable to RegisterFormError.NETWORK,
            RegisterError.TooManyRequests(5) to RegisterFormError.TOO_MANY_REQUESTS,
            RegisterError.Server to RegisterFormError.SERVER,
            RegisterError.Unknown to RegisterFormError.UNKNOWN,
        ).forEach { (error, expected) ->
            repo.registerResult = RegisterResult.Failure(error)
            val vm = vm().apply { fill() }
            vm.onSubmit()
            assertEquals(expected, vm.state.value.formError)
            assertNull(vm.state.value.emailError)
        }
    }

    @Test fun `editing a field clears only its own error`() {
        val vm = vm()
        vm.onSubmit()
        vm.onEmailChange("a@b.co")
        assertNull(vm.state.value.emailError)
        assertEquals(UsernameFieldError.EMPTY, vm.state.value.usernameError)
    }

    @Test fun `double tap while loading sends one request`() = runTest {
        val gate = CompletableDeferred<RegisterResult>()
        var count = 0
        val slow = object : AuthRepository {
            override suspend fun login(email: String, password: String, rememberMe: Boolean) =
                error("unused")

            override suspend fun register(
                email: String, username: String, gender: Gender, password: String, language: String,
            ): RegisterResult { count++; return gate.await() }
        }
        val vm = RegisterViewModel(RegisterUseCase(slow, storage) { "uk" }).apply { fill() }

        vm.onSubmit(); assertTrue(vm.state.value.isLoading)
        vm.onSubmit()
        assertEquals(1, count)

        gate.complete(RegisterResult.Success(TEST_SESSION))
        assertFalse(vm.state.value.isLoading)
    }

    @Test fun `gender and password visibility toggles`() {
        val vm = vm()
        vm.onGenderSelected(Gender.FEMALE); assertEquals(Gender.FEMALE, vm.state.value.gender)
        vm.onTogglePasswordVisibility(); assertTrue(vm.state.value.isPasswordVisible)
    }
}
