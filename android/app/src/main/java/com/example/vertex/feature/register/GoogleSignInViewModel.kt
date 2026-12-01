package com.example.vertex.feature.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.vertex.VertexApp
import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.GoogleError
import com.example.vertex.domain.model.GoogleSignInResult
import com.example.vertex.domain.model.GoogleTokenResult
import com.example.vertex.domain.usecase.GoogleSignInUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class GoogleFormError {
    NO_ACCOUNT, FAILED, NETWORK, TOO_MANY_REQUESTS, SERVER, NOT_CONFIGURED, ACCOUNT_DISABLED, UNKNOWN
}

data class GoogleSignInUiState(val isLoading: Boolean = false)

sealed interface GoogleSignInEvent {
    data class SignedIn(val isNewUser: Boolean) : GoogleSignInEvent
    data class Failed(val error: GoogleFormError) : GoogleSignInEvent
}

class GoogleSignInViewModel(
    private val signIn: GoogleSignInUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(GoogleSignInUiState())
    val state: StateFlow<GoogleSignInUiState> = _state.asStateFlow()

    private val _events = Channel<GoogleSignInEvent>(Channel.BUFFERED)
    val events: Flow<GoogleSignInEvent> = _events.receiveAsFlow()

    fun onTokenResult(result: GoogleTokenResult, username: String?, gender: Gender) {
        when (result) {
            GoogleTokenResult.Cancelled -> Unit
            GoogleTokenResult.NoAccount -> emit(GoogleSignInEvent.Failed(GoogleFormError.NO_ACCOUNT))
            GoogleTokenResult.Failed -> emit(GoogleSignInEvent.Failed(GoogleFormError.FAILED))
            is GoogleTokenResult.Token -> signInWithServer(result.idToken, username, gender)
        }
    }

    private fun signInWithServer(idToken: String, username: String?, gender: Gender) {
        if (_state.value.isLoading) return
        _state.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val event = when (val result = signIn(idToken, username, gender)) {
                is GoogleSignInResult.Success -> GoogleSignInEvent.SignedIn(result.needsOnboarding)
                is GoogleSignInResult.Failure -> GoogleSignInEvent.Failed(result.error.toForm())
            }
            _state.update { it.copy(isLoading = false) }
            _events.send(event)
        }
    }

    private fun emit(event: GoogleSignInEvent) {
        _events.trySend(event)
    }

    private fun GoogleError.toForm() = when (this) {
        GoogleError.NetworkUnavailable -> GoogleFormError.NETWORK
        GoogleError.InvalidToken -> GoogleFormError.FAILED
        GoogleError.NotConfigured -> GoogleFormError.NOT_CONFIGURED
        GoogleError.AccountDisabled -> GoogleFormError.ACCOUNT_DISABLED
        is GoogleError.TooManyRequests -> GoogleFormError.TOO_MANY_REQUESTS
        GoogleError.Server -> GoogleFormError.SERVER
        GoogleError.Unknown -> GoogleFormError.UNKNOWN
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as VertexApp
                GoogleSignInViewModel(app.container.googleSignInUseCase)
            }
        }
    }
}
