package com.example.vertex.domain.usecase

import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.AvatarStatus
import com.example.vertex.domain.model.PostAuthDestination
import com.example.vertex.domain.model.StartDestination
import com.example.vertex.domain.model.map
import com.example.vertex.domain.repository.AvatarRepository
import com.example.vertex.domain.repository.SessionStorage
import kotlinx.coroutines.flow.first

class ResolveStartDestinationUseCase(private val sessionStorage: SessionStorage) {
    suspend operator fun invoke(): StartDestination {
        val session = sessionStorage.session.first() ?: return StartDestination.INTRO
        if (!session.rememberMe) {
            sessionStorage.clear()
            return StartDestination.INTRO
        }
        return StartDestination.POST_AUTH
    }
}

class ResolvePostAuthDestinationUseCase(private val avatars: AvatarRepository) {
    suspend operator fun invoke(): ApiResult<PostAuthDestination> =
        avatars.listAvatars().map { list ->
            if (list.any { it.status == AvatarStatus.READY }) PostAuthDestination.HOME
            else PostAuthDestination.AVATAR_SETUP
        }
}
