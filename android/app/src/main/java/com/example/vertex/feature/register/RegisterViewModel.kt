package com.example.vertex.feature.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.vertex.VertexApp
import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.RegisterError
import com.example.vertex.domain.model.RegisterResult
import com.example.vertex.domain.usecase.RegisterUseCase
import com.example.vertex.domain.validation.CredentialsValidator
import com.example.vertex.domain.validation.FieldError
import com.example.vertex.domain.validation.PasswordError
import com.example.vertex.domain.validation.RegistrationValidator
import com.example.vertex.domain.validation.UsernameError
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RegisterViewModel(
    private val register: RegisterUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(RegisterUiState())
    val state: StateFlow<RegisterUiState> = _state.asStateFlow()

    private val _events = Channel<RegisterEvent>(Channel.BUFFERED)
    val events: Flow<RegisterEvent> = _events.receiveAsFlow()

    fun onUsernameChange(value: String) = _state.update {
        it.copy(username = value.take(RegistrationValidator.USERNAME_MAX), usernameError = null, formError = null)
    }

    fun onEmailChange(value: String) =
        _state.update { it.copy(email = value, emailError = null, formError = null) }

    fun onPasswordChange(value: String) =
        _state.update { it.copy(password = value, passwordError = null, formError = null) }

    fun onGenderSelected(gender: Gender) = _state.update { it.copy(gender = gender) }

    fun onTogglePasswordVisibility() =
        _state.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }

    fun onSubmit() {
        val current = _state.value
        if (current.isLoading) return

        val usernameError = RegistrationValidator.validateUsername(current.username)?.toField()
        val emailError = CredentialsValidator.validateEmail(current.email)?.toField()
        val passwordError = RegistrationValidator.validatePassword(current.password)?.toField()
        if (usernameError != null || emailError != null || passwordError != null) {
            _state.update {
                it.copy(
                    usernameError = usernameError, emailError = emailError,
                    passwordError = passwordError, formError = null,
                )
            }
            return
        }

        _state.update { it.copy(isLoading = true, formError = null) }
        viewModelScope.launch {
            when (val result = register(current.email, current.username, current.gender, current.password)) {
                is RegisterResult.Success -> {
                    _state.update { it.copy(isLoading = false) }
                    _events.send(RegisterEvent.Registered)
                }
                is RegisterResult.Failure -> _state.update { it.applyFailure(result.error) }
            }
        }
    }

    private fun RegisterUiState.applyFailure(error: RegisterError): RegisterUiState = when (error) {
        is RegisterError.Validation -> copy(
            isLoading = false,
            emailError = when {
                error.emailTaken -> EmailFieldError.TAKEN
                error.emailInvalid -> EmailFieldError.INVALID
                else -> null
            },
            usernameError = if (error.usernameInvalid) UsernameFieldError.INVALID else null,
            passwordError = if (error.passwordRejected) PasswordFieldError.REJECTED else null,
        )
        else -> copy(isLoading = false, formError = error.toFormError())
    }

    private fun UsernameError.toField() = when (this) {
        UsernameError.EMPTY -> UsernameFieldError.EMPTY
        UsernameError.TOO_SHORT -> UsernameFieldError.TOO_SHORT
        UsernameError.TOO_LONG -> UsernameFieldError.TOO_LONG
        UsernameError.INVALID -> UsernameFieldError.INVALID
    }

    private fun FieldError.toField() = when (this) {
        FieldError.EMPTY -> EmailFieldError.EMPTY
        FieldError.INVALID_EMAIL -> EmailFieldError.INVALID
    }

    private fun PasswordError.toField() = when (this) {
        PasswordError.EMPTY -> PasswordFieldError.EMPTY
        PasswordError.TOO_SHORT -> PasswordFieldError.TOO_SHORT
        PasswordError.TOO_LONG -> PasswordFieldError.TOO_LONG
        PasswordError.NO_DIGIT -> PasswordFieldError.NO_DIGIT
        PasswordError.NO_SPECIAL -> PasswordFieldError.NO_SPECIAL
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as VertexApp
                RegisterViewModel(app.container.registerUseCase)
            }
        }
    }
}
