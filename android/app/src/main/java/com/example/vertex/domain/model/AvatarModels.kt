package com.example.vertex.domain.model

enum class BodyType(val apiValue: String) {
    ECTOMORPH("ectomorph"), MESOMORPH("mesomorph"), ENDOMORPH("endomorph");

    companion object {
        fun fromApi(value: String?): BodyType = entries.firstOrNull { it.apiValue == value } ?: MESOMORPH
    }
}

enum class PhotoKind(val apiValue: String) {
    FRONT("front"), PROFILE_LEFT("profile_left"), PROFILE_RIGHT("profile_right");

    companion object {
        fun fromApi(value: String?): PhotoKind? = entries.firstOrNull { it.apiValue == value }
    }
}

data class AvatarDraft(
    val name: String = "",
    val gender: Gender? = null,
    val age: Int? = null,
    val heightCm: Double? = null,
    val weightKg: Double? = null,
    val bodyType: BodyType = BodyType.MESOMORPH,
    val measurements: Map<String, Double> = emptyMap(),
    val currentStep: Int = 1,
    val avatarId: String? = null,
    val photoPaths: Map<PhotoKind, String> = emptyMap(),
    val updatedAtMillis: Long = 0L,
) {
    val isMeaningful: Boolean
        get() = name.isNotBlank() || age != null || heightCm != null || weightKg != null ||
            measurements.isNotEmpty() || photoPaths.isNotEmpty() || avatarId != null
}
