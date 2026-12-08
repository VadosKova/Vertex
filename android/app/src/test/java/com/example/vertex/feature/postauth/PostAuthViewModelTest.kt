package com.example.vertex.feature.postauth

import com.example.vertex.domain.model.ApiError
import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.AvatarStatus
import com.example.vertex.domain.model.AvatarSummary
import com.example.vertex.domain.model.PostAuthDestination
import com.example.vertex.domain.usecase.FakeAvatarRepository
import com.example.vertex.domain.usecase.ResolvePostAuthDestinationUseCase
import com.example.vertex.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PostAuthViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakeAvatarRepository()

    private fun TestScope.eventsOf(vm: PostAuthViewModel): List<PostAuthEvent> {
        val events = mutableListOf<PostAuthEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(events) }
        return events
    }

    private fun vm() = PostAuthViewModel(ResolvePostAuthDestinationUseCase(repo))

    @Test fun `no avatar - goes to avatar setup`() = runTest {
        val vm = vm(); val events = eventsOf(vm)
        vm.onRetry()
        assertEquals(PostAuthEvent.Go(PostAuthDestination.AVATAR_SETUP), events.last())
    }

    @Test fun `ready avatar - goes home`() = runTest {
        repo.result = ApiResult.Success(listOf(AvatarSummary("a", AvatarStatus.READY, true)))
        val vm = vm(); val events = eventsOf(vm)
        vm.onRetry()
        assertEquals(PostAuthEvent.Go(PostAuthDestination.HOME), events.last())
    }

    @Test fun `network failure shows an error and retry recovers`() = runTest {
        repo.result = ApiResult.Failure(ApiError.NetworkUnavailable)
        val vm = vm(); val events = eventsOf(vm)
        assertEquals(ApiError.NetworkUnavailable, vm.state.value.error)
        assertFalse(vm.state.value.isLoading)

        repo.result = ApiResult.Success(emptyList())
        vm.onRetry()
        assertNull(vm.state.value.error)
        assertEquals(PostAuthEvent.Go(PostAuthDestination.AVATAR_SETUP), events.last())
    }

    @Test fun `server error is shown too`() = runTest {
        repo.result = ApiResult.Failure(ApiError.Server)
        assertEquals(ApiError.Server, vm().state.value.error)
    }

    @Test fun `expired session is sent back to intro instead of an error screen`() = runTest {
        repo.result = ApiResult.Failure(ApiError.Unauthorized)
        val vm = vm(); val events = eventsOf(vm)
        vm.onRetry()
        assertEquals(PostAuthEvent.SessionExpired, events.last())
        assertNull(vm.state.value.error)
    }
}
