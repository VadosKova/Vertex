package com.example.vertex.feature.postauth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.vertex.VertexApp
import com.example.vertex.domain.model.ApiError
import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.PostAuthDestination
import com.example.vertex.domain.usecase.ResolvePostAuthDestinationUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PostAuthUiState(val isLoading: Boolean = true, val error: ApiError? = null)

sealed interface PostAuthEvent {
    data class Go(val destination: PostAuthDestination) : PostAuthEvent
    data object SessionExpired : PostAuthEvent
}

class PostAuthViewModel(private val resolve: ResolvePostAuthDestinationUseCase) : ViewModel() {
    private val _state = MutableStateFlow(PostAuthUiState())
    val state: StateFlow<PostAuthUiState> = _state.asStateFlow()

    private val _events = Channel<PostAuthEvent>(Channel.BUFFERED)
    val events: Flow<PostAuthEvent> = _events.receiveAsFlow()

    init { load() }

    fun onRetry() = load()

    private fun load() {
        _state.update { PostAuthUiState(isLoading = true) }
        viewModelScope.launch {
            when (val result = resolve()) {
                is ApiResult.Success -> _events.send(PostAuthEvent.Go(result.value))
                is ApiResult.Failure ->
                    if (result.error == ApiError.Unauthorized) _events.send(PostAuthEvent.SessionExpired)
                    else _state.update { PostAuthUiState(isLoading = false, error = result.error) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as VertexApp
                PostAuthViewModel(app.container.resolvePostAuthDestination)
            }
        }
    }
}
