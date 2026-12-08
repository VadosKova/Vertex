package com.example.vertex.domain.model

enum class AvatarStatus {
    DRAFT, PROCESSING, READY, FAILED,
    UNKNOWN;

    companion object {
        fun fromApi(value: String?): AvatarStatus = when (value) {
            "draft" -> DRAFT
            "processing" -> PROCESSING
            "ready" -> READY
            "failed" -> FAILED
            else -> UNKNOWN
        }
    }
}

data class AvatarSummary(val id: String, val status: AvatarStatus, val isDefault: Boolean)

enum class PostAuthDestination { HOME, AVATAR_SETUP }

enum class StartDestination { INTRO, POST_AUTH }
