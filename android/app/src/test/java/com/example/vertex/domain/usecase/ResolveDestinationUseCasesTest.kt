package com.example.vertex.domain.usecase

import com.example.vertex.domain.model.ApiError
import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.AvatarStatus
import com.example.vertex.domain.model.AvatarSummary
import com.example.vertex.domain.model.PostAuthDestination
import com.example.vertex.domain.model.StartDestination
import com.example.vertex.domain.repository.AvatarRepository
import com.example.vertex.testutil.FakeSessionStorage
import com.example.vertex.testutil.TEST_SESSION
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResolveStartDestinationUseCaseTest {
    private val storage = FakeSessionStorage()
    private val useCase = ResolveStartDestinationUseCase(storage)

    @Test fun `no session - intro`() = runTest {
        assertEquals(StartDestination.INTRO, useCase())
    }

    @Test fun `remembered session survives the restart`() = runTest {
        storage.state.value = TEST_SESSION.copy(rememberMe = true)
        assertEquals(StartDestination.POST_AUTH, useCase())
        assertEquals(TEST_SESSION, storage.state.value)
    }

    @Test fun `session without remember me does not survive the restart and is wiped`() = runTest {
        storage.state.value = TEST_SESSION.copy(rememberMe = false)
        assertEquals(StartDestination.INTRO, useCase())
        assertNull(storage.state.value)
    }
}

class FakeAvatarRepository(var result: ApiResult<List<AvatarSummary>> = ApiResult.Success(emptyList())) : AvatarRepository {
    var calls = 0
    override suspend fun listAvatars(): ApiResult<List<AvatarSummary>> { calls++; return result }
}

class ResolvePostAuthDestinationUseCaseTest {
    private val repo = FakeAvatarRepository()
    private val useCase = ResolvePostAuthDestinationUseCase(repo)

    private fun avatars(vararg statuses: AvatarStatus) = ApiResult.Success(
        statuses.mapIndexed { i, s -> AvatarSummary("id$i", s, isDefault = i == 0) },
    )

    @Test fun `no avatars - create one`() = runTest {
        assertEquals(ApiResult.Success(PostAuthDestination.AVATAR_SETUP), useCase())
    }

    @Test fun `a ready avatar - home`() = runTest {
        repo.result = avatars(AvatarStatus.READY)
        assertEquals(ApiResult.Success(PostAuthDestination.HOME), useCase())
    }

    @Test fun `ready avatar among others - home`() = runTest {
        repo.result = avatars(AvatarStatus.FAILED, AvatarStatus.READY, AvatarStatus.DRAFT)
        assertEquals(ApiResult.Success(PostAuthDestination.HOME), useCase())
    }

    @Test fun `unfinished or failed avatars do not count as ready`() = runTest {
        repo.result = avatars(AvatarStatus.DRAFT, AvatarStatus.PROCESSING, AvatarStatus.FAILED, AvatarStatus.UNKNOWN)
        assertEquals(ApiResult.Success(PostAuthDestination.AVATAR_SETUP), useCase())
    }

    @Test fun `errors are passed through`() = runTest {
        repo.result = ApiResult.Failure(ApiError.NetworkUnavailable)
        val result = useCase()
        assertTrue(result is ApiResult.Failure)
        assertEquals(ApiError.NetworkUnavailable, (result as ApiResult.Failure).error)
    }
}
