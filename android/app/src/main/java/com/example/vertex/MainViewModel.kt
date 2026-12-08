package com.example.vertex

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.vertex.domain.model.StartDestination
import com.example.vertex.domain.model.ThemeMode
import com.example.vertex.domain.usecase.ObserveThemeModeUseCase
import com.example.vertex.domain.usecase.ResolveStartDestinationUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn


class MainViewModel(
    observeThemeMode: ObserveThemeModeUseCase,
    resolveStartDestination: ResolveStartDestinationUseCase,
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode?> = observeThemeMode()
        .stateIn(scope = viewModelScope, started = SharingStarted.Eagerly, initialValue = null)

    val startDestination: StateFlow<StartDestination?> = flow { emit(resolveStartDestination()) }
        .stateIn(scope = viewModelScope, started = SharingStarted.Eagerly, initialValue = null)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as VertexApp
                MainViewModel(app.container.observeThemeMode, app.container.resolveStartDestination)
            }
        }
    }
}
