package com.example.vertex.testutil

import com.example.vertex.domain.model.PhotoKind
import com.example.vertex.domain.model.PhotoPrepareResult
import com.example.vertex.domain.repository.PhotoProcessor

class FakePhotoProcessor : PhotoProcessor {
    var next: suspend (String, PhotoKind) -> PhotoPrepareResult = { uri, _ -> PhotoPrepareResult.Accepted("/photos/${uri.substringAfterLast('/')}.jpg", 1200, 900) }
    val prepared = mutableListOf<Pair<String, PhotoKind>>()
    val existing = mutableSetOf<String>()
    val deleted = mutableListOf<String>()

    override suspend fun prepare(source: String, kind: PhotoKind): PhotoPrepareResult {
        prepared += source to kind
        return next(source, kind)
    }

    override fun exists(path: String) = path in existing
    override fun delete(path: String) { deleted += path }
}
