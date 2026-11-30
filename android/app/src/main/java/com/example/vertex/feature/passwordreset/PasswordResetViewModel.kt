package com.example.vertex.feature.passwordreset

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.vertex.VertexApp
import com.example.vertex.domain.model.ResetCodeInfo
import com.example.vertex.domain.model.ResetError
import com.example.vertex.domain.model.ResetResult
import com.example.vertex.domain.usecase.ConfirmPasswordResetUseCase
import com.example.vertex.domain.usecase.RequestPasswordResetUseCase
import com.example.vertex.domain.usecase.VerifyResetCodeUseCase
import com.example.vertex.domain.validation.CredentialsValidator
import com.example.vertex.domain.validation.PasswordError
import com.example.vertex.domain.validation.RegistrationValidator
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch


class PasswordResetViewModel(
    private val requestCode: RequestPasswordResetUseCase,
    private val verifyCode: VerifyResetCodeUseCase,
    private val confirmReset: ConfirmPasswordResetUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(PasswordResetUiState())
    val state: StateFlow<PasswordResetUiState> = _state.asStateFlow()

    private val _events = Channel<PasswordResetEvent>(Channel.BUFFERED)
    val events: Flow<PasswordResetEvent> = _events.receiveAsFlow()

    private var resetToken: String? = null
    private var requestedEmail: String? = null
    private var timerJob: Job? = null

    fun onEmailChange(value: String) =
        _state.update { it.copy(email = value, emailError = null, formError = null) }

    fun onSubmitEmail() {
        val current = _state.value
        if (current.isLoading) return

        val error = CredentialsValidator.validateEmail(current.email)
        if (error != null) {
            _state.update { it.copy(emailError = error, formError = null) }
            return
        }

        val email = current.email.trim().lowercase()
        if (email == requestedEmail && current.resendSecondsLeft > 0) {
            _events.trySend(PasswordResetEvent.CodeSent)
            return
        }

        _state.update { it.copy(isLoading = true, formError = null) }
        viewModelScope.launch {
            when (val result = requestCode(email)) {
                is ResetResult.Success -> {
                    requestedEmail = email
                    applyCodeSent(result.value)
                    _events.send(PasswordResetEvent.CodeSent)
                }
                is ResetResult.Failure -> _state.update { it.withFailure(result.error) }
            }
        }
    }

    fun onCodeChange(value: String) = _state.update {
        it.copy(code = value.filter(Char::isDigit).take(OTP_LENGTH), codeError = null, formError = null)
    }

    fun onVerify() {
        val current = _state.value
        if (current.isLoading) return
        if (current.code.length != OTP_LENGTH) {
            _state.update { it.copy(codeError = CodeError.INCOMPLETE) }
            return
        }
        val email = requestedEmail ?: return

        _state.update { it.copy(isLoading = true, formError = null) }
        viewModelScope.launch {
            when (val result = verifyCode(email, current.code)) {
                is ResetResult.Success -> {
                    resetToken = result.value
                    _state.update { it.copy(isLoading = false) }
                    _events.send(PasswordResetEvent.CodeVerified)
                }
                is ResetResult.Failure -> _state.update {
                    if (result.error == ResetError.InvalidCode) {
                        it.copy(isLoading = false, codeError = CodeError.INVALID)
                    } else {
                        it.withFailure(result.error)
                    }
                }
            }
        }
    }

    fun onResend() {
        val current = _state.value
        if (current.isLoading || current.resendSecondsLeft > 0) return
        val email = requestedEmail ?: return

        _state.update { it.copy(isLoading = true, formError = null) }
        viewModelScope.launch {
            when (val result = requestCode(email)) {
                is ResetResult.Success -> applyCodeSent(result.value)
                is ResetResult.Failure -> {
                    val error = result.error
                    if (error is ResetError.TooManyRequests) {
                        startTimer((error.retryAfterSeconds ?: DEFAULT_COOLDOWN).coerceIn(1, MAX_COOLDOWN))
                    }
                    _state.update { it.withFailure(error) }
                }
            }
        }
    }

    fun onNewPasswordChange(value: String) = _state.update {
        it.copy(newPassword = value, passwordError = null, confirmMismatch = false, formError = null)
    }

    fun onConfirmPasswordChange(value: String) =
        _state.update { it.copy(confirmPassword = value, confirmMismatch = false, formError = null) }

    fun onToggleNewPasswordVisibility() =
        _state.update { it.copy(isNewPasswordVisible = !it.isNewPasswordVisible) }

    fun onToggleConfirmVisibility() =
        _state.update { it.copy(isConfirmVisible = !it.isConfirmVisible) }

    fun onSave() {
        val current = _state.value
        if (current.isLoading) return

        val passwordError = RegistrationValidator.validatePassword(current.newPassword)?.toField()
        val mismatch = current.confirmPassword != current.newPassword
        if (passwordError != null || mismatch) {
            _state.update { it.copy(passwordError = passwordError, confirmMismatch = mismatch, formError = null) }
            return
        }
        val token = resetToken
        if (token == null) {
            restart()
            _events.trySend(PasswordResetEvent.SessionExpired)
            return
        }

        _state.update { it.copy(isLoading = true, formError = null) }
        viewModelScope.launch {
            when (val result = confirmReset(token, current.newPassword, current.confirmPassword)) {
                is ResetResult.Success -> {
                    restart(keepEmail = false)
                    _events.send(PasswordResetEvent.PasswordChanged)
                }
                is ResetResult.Failure -> when (result.error) {
                    ResetError.InvalidToken -> {
                        restart()
                        _events.send(PasswordResetEvent.SessionExpired)
                    }
                    ResetError.WeakPassword ->
                        _state.update { it.copy(isLoading = false, passwordError = NewPasswordError.REJECTED) }
                    ResetError.SamePassword ->
                        _state.update { it.copy(isLoading = false, passwordError = NewPasswordError.SAME) }
                    else -> _state.update { it.withFailure(result.error) }
                }
            }
        }
    }

    fun restart(keepEmail: Boolean = true) {
        resetToken = null
        _state.update {
            PasswordResetUiState(
                email = if (keepEmail) it.email else "",
                maskedEmail = if (keepEmail) it.maskedEmail else "",
                resendSecondsLeft = if (keepEmail) it.resendSecondsLeft else 0,
            )
        }
        if (!keepEmail) {
            timerJob?.cancel()
            requestedEmail = null
        }
    }

    fun onLeaveCodeScreen() = _state.update { it.copy(code = "", codeError = null, formError = null) }

    private fun applyCodeSent(info: ResetCodeInfo) {
        resetToken = null
        _state.update {
            it.copy(isLoading = false, maskedEmail = info.emailMasked, code = "", codeError = null)
        }
        startTimer(info.resendAfterSeconds.coerceIn(1, MAX_COOLDOWN))
    }

    private fun startTimer(seconds: Int) {
        timerJob?.cancel()
        _state.update { it.copy(resendSecondsLeft = seconds) }
        timerJob = viewModelScope.launch {
            var left = seconds
            while (left > 0) {
                delay(1_000)
                left--
                _state.update { it.copy(resendSecondsLeft = left) }
            }
        }
    }

    private fun PasswordResetUiState.withFailure(error: ResetError): PasswordResetUiState = copy(
        isLoading = false,
        formError = when (error) {
            ResetError.NetworkUnavailable -> ResetFormError.NETWORK
            is ResetError.TooManyRequests -> ResetFormError.TOO_MANY_REQUESTS
            ResetError.Server -> ResetFormError.SERVER
            else -> ResetFormError.UNKNOWN
        },
    )

    private fun PasswordError.toField() = when (this) {
        PasswordError.EMPTY -> NewPasswordError.EMPTY
        PasswordError.TOO_SHORT -> NewPasswordError.TOO_SHORT
        PasswordError.TOO_LONG -> NewPasswordError.TOO_LONG
        PasswordError.NO_DIGIT -> NewPasswordError.NO_DIGIT
        PasswordError.NO_SPECIAL -> NewPasswordError.NO_SPECIAL
    }

    companion object {
        private const val DEFAULT_COOLDOWN = 45
        private const val MAX_COOLDOWN = 3_600

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as VertexApp
                PasswordResetViewModel(
                    app.container.requestPasswordResetUseCase,
                    app.container.verifyResetCodeUseCase,
                    app.container.confirmPasswordResetUseCase,
                )
            }
        }
    }
}
