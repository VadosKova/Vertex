package com.example.vertex.domain.model

enum class PhotoIssue(val apiValue: String) {
    TOO_SMALL("too_small"),
    BLURRY("blurry"),
    TOO_DARK("too_dark"),
    TOO_BRIGHT("too_bright"),
    UNSUPPORTED("unsupported");

    companion object {
        fun fromApi(value: String): PhotoIssue? = entries.firstOrNull { it.apiValue == value }
    }
}

sealed interface PhotoPrepareResult {
    data class Accepted(val path: String, val width: Int, val height: Int) : PhotoPrepareResult

    data class Rejected(val issues: Set<PhotoIssue>, val previewPath: String?) : PhotoPrepareResult
}

sealed interface PhotoSlot {
    data object Processing : PhotoSlot
    data class Accepted(val path: String) : PhotoSlot
    data class Rejected(val issues: Set<PhotoIssue>, val previewPath: String?) : PhotoSlot
}

sealed interface PhotoUploadOutcome {
    data object Accepted : PhotoUploadOutcome
    data class Rejected(val issues: Set<PhotoIssue>) : PhotoUploadOutcome
}
