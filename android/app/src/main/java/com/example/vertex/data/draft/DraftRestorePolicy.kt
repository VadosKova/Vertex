package com.example.vertex.data.draft

import com.example.vertex.domain.model.AvatarDraft
import com.example.vertex.domain.repository.DraftSource
import com.example.vertex.domain.repository.RestorableDraft

object DraftRestorePolicy {
    fun pick(local: AvatarDraft?, remote: AvatarDraft?): RestorableDraft? {
        val l = local?.takeIf { it.isMeaningful }
        val r = remote?.takeIf { it.isMeaningful }
        return when {
            l == null && r == null -> null
            r == null -> RestorableDraft(l!!, DraftSource.LOCAL)
            l == null -> RestorableDraft(r, DraftSource.REMOTE)
            r.updatedAtMillis > l.updatedAtMillis -> RestorableDraft(
                r.copy(avatarId = l.avatarId, photoPaths = l.photoPaths),
                DraftSource.REMOTE,
            )
            else -> RestorableDraft(l, DraftSource.LOCAL)
        }
    }
}
