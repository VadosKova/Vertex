package com.example.vertex.core.network

import com.example.vertex.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConnectivityViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private class FakeObserver(initial: Boolean = true) : ConnectivityObserver {
        val online = MutableStateFlow(initial)
        override val isOnline: Flow<Boolean> = online
        override fun isOnlineNow(): Boolean = online.value
    }

    private val observer = FakeObserver()
    private fun vm() = ConnectivityViewModel(observer, debounceMs = 1_500)

    private fun TestScope.passTime(ms: Long) { advanceTimeBy(ms); runCurrent() }

    @Test fun `online at start - no screen`() = runTest {
        assertFalse(vm().showNoNetwork.value)
    }

    @Test fun `screen appears only after the debounce`() = runTest {
        val vm = vm()
        observer.online.value = false
        passTime(1_000)
        assertFalse(vm.showNoNetwork.value)
        passTime(600)
        assertTrue(vm.showNoNetwork.value)
    }

    @Test fun `a short blip does not flash the screen`() = runTest {
        val vm = vm()
        observer.online.value = false
        passTime(500)
        observer.online.value = true
        passTime(5_000)
        assertFalse(vm.showNoNetwork.value)
    }

    @Test fun `screen disappears as soon as the network is back`() = runTest {
        val vm = vm()
        observer.online.value = false
        passTime(2_000)
        assertTrue(vm.showNoNetwork.value)
        observer.online.value = true
        passTime(1)
        assertFalse(vm.showNoNetwork.value)
    }

    @Test fun `continue offline hides the screen until the next outage`() = runTest {
        val vm = vm()
        observer.online.value = false
        passTime(2_000)
        vm.onContinueOffline()
        assertFalse(vm.showNoNetwork.value)
        passTime(10_000)
        assertFalse(vm.showNoNetwork.value)

        observer.online.value = true; passTime(1)
        observer.online.value = false; passTime(2_000)
        assertTrue(vm.showNoNetwork.value)
    }

    @Test fun `retry while still offline tells the user and keeps the screen`() = runTest {
        val vm = vm()
        val events = mutableListOf<ConnectivityEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(events) }
        observer.online.value = false
        passTime(2_000)

        vm.onRetry()

        assertEquals(listOf<ConnectivityEvent>(ConnectivityEvent.StillOffline), events)
        assertTrue(vm.showNoNetwork.value)
    }

    @Test fun `retry when the network is actually back hides the screen`() = runTest {
        val vm = vm()
        observer.online.value = false
        passTime(2_000)
        assertTrue(vm.showNoNetwork.value)
        val lagging = object : ConnectivityObserver {
            override val isOnline: Flow<Boolean> = MutableStateFlow(false)
            override fun isOnlineNow() = true
        }
        val vm2 = ConnectivityViewModel(lagging, debounceMs = 1_500)
        passTime(2_000)
        assertTrue(vm2.showNoNetwork.value)
        vm2.onRetry()
        assertFalse(vm2.showNoNetwork.value)
    }
}
