package com.example.vertex.domain.repository

import com.example.vertex.domain.model.PhotoKind
import com.example.vertex.domain.model.PhotoPrepareResult
import com.example.vertex.domain.model.PhotoIssue


interface PhotoProcessor {
    suspend fun prepare(source: String, kind: PhotoKind): PhotoPrepareResult
    fun exists(path: String): Boolean
    fun delete(path: String)

    object Unavailable : PhotoProcessor {
        override suspend fun prepare(source: String, kind: PhotoKind): PhotoPrepareResult =
            PhotoPrepareResult.Rejected(setOf(PhotoIssue.UNSUPPORTED), previewPath = null)
        override fun exists(path: String) = false
        override fun delete(path: String) = Unit
    }
}
