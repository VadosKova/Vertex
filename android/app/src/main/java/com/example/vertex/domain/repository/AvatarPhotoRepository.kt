package com.example.vertex.domain.repository

import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.PhotoKind
import com.example.vertex.domain.model.PhotoUploadOutcome

interface AvatarPhotoRepository {
    suspend fun upload(avatarId: String, kind: PhotoKind, filePath: String): ApiResult<PhotoUploadOutcome>
}
