package com.example.vertex.domain.repository

import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.AvatarDraft

enum class DraftSource { LOCAL, REMOTE }

data class RestorableDraft(val draft: AvatarDraft, val source: DraftSource)

interface AvatarDraftStore {
    suspend fun load(userId: Int): AvatarDraft?
    suspend fun save(userId: Int, draft: AvatarDraft)
    suspend fun clear(userId: Int)
}

interface AvatarDraftRepository {
    suspend fun restore(userId: Int): RestorableDraft?

    suspend fun saveLocal(userId: Int, draft: AvatarDraft): AvatarDraft

    suspend fun syncRemote(draft: AvatarDraft): ApiResult<Unit>

    suspend fun discard(userId: Int)
}
