package com.example.vertex.feature.passwordreset

import com.example.vertex.domain.model.ResetCodeInfo
import com.example.vertex.domain.model.ResetError
import com.example.vertex.domain.model.ResetResult
import com.example.vertex.domain.usecase.ConfirmPasswordResetUseCase
import com.example.vertex.domain.usecase.RequestPasswordResetUseCase
import com.example.vertex.domain.usecase.VerifyResetCodeUseCase
import com.example.vertex.domain.validation.FieldError
import com.example.vertex.testutil.FakePasswordResetRepository
import com.example.vertex.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PasswordResetViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakePasswordResetRepository()
    private fun vm() = PasswordResetViewModel(
        RequestPasswordResetUseCase(repo), VerifyResetCodeUseCase(repo), ConfirmPasswordResetUseCase(repo),
    )

    private fun kotlinx.coroutines.test.TestScope.collect(vm: PasswordResetViewModel): List<PasswordResetEvent> {
        val events = mutableListOf<PasswordResetEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(events) }
        return events
    }

    private fun PasswordResetViewModel.reachNewPasswordStep() {
        onEmailChange("john@example.com"); onSubmitEmail()
        onCodeChange("123456"); onVerify()
    }

    @Test fun `empty or malformed email is rejected without a request`() {
        val vm = vm()
        vm.onSubmitEmail()
        assertEquals(FieldError.EMPTY, vm.state.value.emailError)
        vm.onEmailChange("nope"); vm.onSubmitEmail()
        assertEquals(FieldError.INVALID_EMAIL, vm.state.value.emailError)
        assertTrue(repo.requested.isEmpty())
    }

    @Test fun `valid email requests a code, stores the mask and starts the timer`() = runTest {
        val vm = vm()
        val events = collect(vm)
        vm.onEmailChange("  John@Example.com "); vm.onSubmitEmail()

        assertEquals(listOf("john@example.com"), repo.requested)
        assertEquals("j***@example.com", vm.state.value.maskedEmail)
        assertEquals(45, vm.state.value.resendSecondsLeft)
        assertFalse(vm.state.value.isLoading)
        assertEquals(listOf<PasswordResetEvent>(PasswordResetEvent.CodeSent), events)
    }

    @Test fun `going back and resubmitting the same email does not request a second code`() = runTest {
        val vm = vm()
        val events = collect(vm)
        vm.onEmailChange("john@example.com"); vm.onSubmitEmail()
        vm.onSubmitEmail()
        assertEquals(1, repo.requested.size)
        assertEquals(2, events.size)
    }

    @Test fun `request failures show the right banner`() {
        mapOf(
            ResetError.NetworkUnavailable to ResetFormError.NETWORK,
            ResetError.TooManyRequests(10) to ResetFormError.TOO_MANY_REQUESTS,
            ResetError.Server to ResetFormError.SERVER,
            ResetError.Unknown to ResetFormError.UNKNOWN,
        ).forEach { (error, expected) ->
            repo.requestResult = ResetResult.Failure(error)
            val vm = vm()
            vm.onEmailChange("john@example.com"); vm.onSubmitEmail()
            assertEquals(expected, vm.state.value.formError)
            assertFalse(vm.state.value.isLoading)
        }
    }

    @Test fun `code input keeps only digits and at most six`() {
        val vm = vm()
        vm.onCodeChange("12a-34 56789")
        assertEquals("123456", vm.state.value.code)
    }

    @Test fun `incomplete code shows an error and makes no request`() {
        val vm = vm()
        vm.onEmailChange("john@example.com"); vm.onSubmitEmail()
        vm.onCodeChange("123"); vm.onVerify()
        assertEquals(CodeError.INCOMPLETE, vm.state.value.codeError)
        assertTrue(repo.verified.isEmpty())
    }

    @Test fun `correct code moves on to the new password step`() = runTest {
        val vm = vm()
        val events = collect(vm)
        vm.onEmailChange("john@example.com"); vm.onSubmitEmail()
        vm.onCodeChange("123456"); vm.onVerify()
        assertEquals(listOf("john@example.com" to "123456"), repo.verified)
        assertEquals(PasswordResetEvent.CodeVerified, events.last())
    }

    @Test fun `wrong code shows INVALID and keeps the user on the screen`() = runTest {
        repo.verifyResult = ResetResult.Failure(ResetError.InvalidCode)
        val vm = vm()
        val events = collect(vm)
        vm.onEmailChange("john@example.com"); vm.onSubmitEmail()
        vm.onCodeChange("000000"); vm.onVerify()
        assertEquals(CodeError.INVALID, vm.state.value.codeError)
        assertFalse(events.contains(PasswordResetEvent.CodeVerified))
        vm.onCodeChange("00000")
        assertNull(vm.state.value.codeError)
    }

    @Test fun `resend is blocked during the countdown, ticks down and unlocks`() = runTest {
        val vm = vm()
        vm.onEmailChange("john@example.com"); vm.onSubmitEmail()

        vm.onResend()
        assertEquals(1, repo.requested.size)

        advanceTimeBy(1_001); runCurrent()
        assertEquals(44, vm.state.value.resendSecondsLeft)
        advanceTimeBy(44_000); runCurrent()
        assertEquals(0, vm.state.value.resendSecondsLeft)

        vm.onCodeChange("123")
        vm.onResend()
        assertEquals(2, repo.requested.size)
        assertEquals("", vm.state.value.code)
        assertEquals(45, vm.state.value.resendSecondsLeft)
    }

    @Test fun `server cooldown on resend synchronizes the timer`() = runTest {
        val vm = vm()
        vm.onEmailChange("john@example.com"); vm.onSubmitEmail()
        advanceTimeBy(46_000); runCurrent()
        repo.requestResult = ResetResult.Failure(ResetError.TooManyRequests(30))
        vm.onResend()
        assertEquals(30, vm.state.value.resendSecondsLeft)
        assertEquals(ResetFormError.TOO_MANY_REQUESTS, vm.state.value.formError)
    }

    @Test fun `weak or mismatching passwords are caught on the client`() {
        val vm = vm().apply { reachNewPasswordStep() }
        vm.onNewPasswordChange("abcdefgh"); vm.onConfirmPasswordChange("abcdefgh"); vm.onSave()
        assertEquals(NewPasswordError.NO_DIGIT, vm.state.value.passwordError)

        vm.onNewPasswordChange("Secret123!"); vm.onConfirmPasswordChange("Secret123?"); vm.onSave()
        assertTrue(vm.state.value.confirmMismatch)
        assertTrue(repo.confirmed.isEmpty())
    }

    @Test fun `successful reset sends the token and passwords, then clears everything`() = runTest {
        val vm = vm()
        val events = collect(vm)
        vm.reachNewPasswordStep()
        vm.onNewPasswordChange("Secret123!"); vm.onConfirmPasswordChange("Secret123!"); vm.onSave()

        assertEquals(listOf(Triple("reset-token", "Secret123!", "Secret123!")), repo.confirmed)
        assertEquals(PasswordResetEvent.PasswordChanged, events.last())
        assertEquals("", vm.state.value.newPassword)
        assertEquals("", vm.state.value.email)
    }

    @Test fun `server rejections map to field errors`() {
        val vm = vm().apply { reachNewPasswordStep() }
        vm.onNewPasswordChange("Secret123!"); vm.onConfirmPasswordChange("Secret123!")

        repo.confirmResult = ResetResult.Failure(ResetError.WeakPassword); vm.onSave()
        assertEquals(NewPasswordError.REJECTED, vm.state.value.passwordError)

        repo.confirmResult = ResetResult.Failure(ResetError.SamePassword); vm.onSave()
        assertEquals(NewPasswordError.SAME, vm.state.value.passwordError)
    }

    @Test fun `expired token restarts the flow`() = runTest {
        repo.confirmResult = ResetResult.Failure(ResetError.InvalidToken)
        val vm = vm()
        val events = collect(vm)
        vm.reachNewPasswordStep()
        vm.onNewPasswordChange("Secret123!"); vm.onConfirmPasswordChange("Secret123!"); vm.onSave()

        assertEquals(PasswordResetEvent.SessionExpired, events.last())
        assertEquals("", vm.state.value.newPassword)
        assertEquals("john@example.com", vm.state.value.email)
    }

    @Test fun `saving without a verified token is treated as expired session`() = runTest {
        val vm = vm()
        val events = collect(vm)
        vm.onNewPasswordChange("Secret123!"); vm.onConfirmPasswordChange("Secret123!"); vm.onSave()
        assertEquals(listOf<PasswordResetEvent>(PasswordResetEvent.SessionExpired), events)
        assertTrue(repo.confirmed.isEmpty())
    }

    @Test fun `network failure on save shows banner and keeps the passwords`() {
        repo.confirmResult = ResetResult.Failure(ResetError.NetworkUnavailable)
        val vm = vm().apply { reachNewPasswordStep() }
        vm.onNewPasswordChange("Secret123!"); vm.onConfirmPasswordChange("Secret123!"); vm.onSave()
        assertEquals(ResetFormError.NETWORK, vm.state.value.formError)
        assertEquals("Secret123!", vm.state.value.newPassword)
    }

    @Test fun `visibility toggles are independent`() {
        val vm = vm()
        vm.onToggleNewPasswordVisibility()
        assertTrue(vm.state.value.isNewPasswordVisible); assertFalse(vm.state.value.isConfirmVisible)
        vm.onToggleConfirmVisibility()
        assertTrue(vm.state.value.isConfirmVisible)
    }
}
