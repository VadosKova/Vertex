package com.example.vertex

import com.example.vertex.domain.model.StartDestination
import com.example.vertex.domain.model.ThemeMode
import com.example.vertex.domain.usecase.ObserveThemeModeUseCase
import com.example.vertex.domain.usecase.ResolveStartDestinationUseCase
import com.example.vertex.testutil.FakeSessionStorage
import com.example.vertex.testutil.FakeSettingsRepository
import com.example.vertex.testutil.MainDispatcherRule
import com.example.vertex.testutil.TEST_SESSION
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MainViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val storage = FakeSessionStorage()
    private fun vm() = MainViewModel(
        ObserveThemeModeUseCase(FakeSettingsRepository(ThemeMode.DARK)),
        ResolveStartDestinationUseCase(storage),
    )

    @Test fun `theme and start destination are resolved on launch`() {
        storage.state.value = TEST_SESSION
        val vm = vm()
        assertEquals(ThemeMode.DARK, vm.themeMode.value)
        assertEquals(StartDestination.POST_AUTH, vm.startDestination.value)
    }

    @Test fun `no session starts at intro`() {
        assertEquals(StartDestination.INTRO, vm().startDestination.value)
    }
}
