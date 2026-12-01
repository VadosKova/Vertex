package com.example.vertex.core.network

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.vertex.VertexApp
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

sealed interface ConnectivityEvent {
    data object StillOffline : ConnectivityEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class ConnectivityViewModel(
    private val observer: ConnectivityObserver,
    debounceMs: Long = DEFAULT_DEBOUNCE_MS,
) : ViewModel() {

    private val suppressed = MutableStateFlow(false)

    private val stableOnline: Flow<Boolean> = observer.isOnline.transformLatest { online ->
        if (online) {
            emit(true)
        } else {
            delay(debounceMs)
            emit(false)
        }
    }

    val showNoNetwork: StateFlow<Boolean> = combine(stableOnline, suppressed) { online, hidden ->
        !online && !hidden
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _events = Channel<ConnectivityEvent>(Channel.BUFFERED)
    val events: Flow<ConnectivityEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch { observer.isOnline.collect { if (it) suppressed.value = false } }
    }

    fun onRetry() {
        if (observer.isOnlineNow()) suppressed.value = true
        else _events.trySend(ConnectivityEvent.StillOffline)
    }

    fun onContinueOffline() {
        suppressed.value = true
    }

    companion object {
        const val DEFAULT_DEBOUNCE_MS = 1_500L

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as VertexApp
                ConnectivityViewModel(app.container.connectivityObserver)
            }
        }
    }
}
