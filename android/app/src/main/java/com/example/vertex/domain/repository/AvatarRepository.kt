package com.example.vertex.domain.repository

import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.AvatarSummary

interface AvatarRepository {
    suspend fun listAvatars(): ApiResult<List<AvatarSummary>>
}
