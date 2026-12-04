package com.example.vertex.data.draft

import com.example.vertex.data.common.apiCall
import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.AvatarDraft
import com.example.vertex.domain.model.map
import com.example.vertex.domain.repository.AvatarDraftRepository
import com.example.vertex.domain.repository.AvatarDraftStore
import com.example.vertex.domain.repository.RestorableDraft

class AvatarDraftRepositoryImpl(
    private val store: AvatarDraftStore,
    private val api: AvatarDraftApi,
    private val clock: () -> Long = System::currentTimeMillis,
) : AvatarDraftRepository {

    override suspend fun restore(userId: Int): RestorableDraft? {
        val local = store.load(userId)
        val remote = (apiCall { api.get() } as? ApiResult.Success)?.value?.toDomainOrNull()
        return DraftRestorePolicy.pick(local, remote)
    }

    override suspend fun saveLocal(userId: Int, draft: AvatarDraft): AvatarDraft {
        val stamped = draft.copy(updatedAtMillis = clock())
        store.save(userId, stamped)
        return stamped
    }

    override suspend fun syncRemote(draft: AvatarDraft): ApiResult<Unit> =
        apiCall { api.put(DraftPutBody(draft.toRemotePayload())) }.map { }

    override suspend fun discard(userId: Int) {
        store.clear(userId)
        apiCall { api.delete() }
    }
}
