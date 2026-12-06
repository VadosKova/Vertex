package com.example.vertex.testutil

import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.AvatarDraft
import com.example.vertex.domain.model.MeasurementSpec
import com.example.vertex.domain.repository.AvatarDraftRepository
import com.example.vertex.domain.repository.MeasurementSpecRepository
import com.example.vertex.domain.repository.RestorableDraft

class FakeSpecRepository(var result: ApiResult<MeasurementSpec> = ApiResult.Success(loadSpec())) : MeasurementSpecRepository {
    var calls = 0
    override suspend fun getSpec(): ApiResult<MeasurementSpec> { calls++; return result }
}

class FakeDraftRepository : AvatarDraftRepository {
    var restorable: RestorableDraft? = null
    val savedLocal = mutableListOf<AvatarDraft>()
    val syncedRemote = mutableListOf<AvatarDraft>()
    val discarded = mutableListOf<Int>()
    var restoreCalls = 0

    override suspend fun restore(userId: Int): RestorableDraft? { restoreCalls++; return restorable }

    override suspend fun saveLocal(userId: Int, draft: AvatarDraft): AvatarDraft {
        val stamped = draft.copy(updatedAtMillis = 1L)
        savedLocal += stamped
        return stamped
    }

    override suspend fun syncRemote(draft: AvatarDraft): ApiResult<Unit> {
        syncedRemote += draft
        return ApiResult.Success(Unit)
    }

    override suspend fun discard(userId: Int) { discarded += userId }
}
