package com.example.vertex.data.draft

import com.example.vertex.domain.model.AvatarDraft
import com.example.vertex.domain.model.BodyType
import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.PhotoKind
import java.time.OffsetDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val DRAFT_SCHEMA_VERSION = 1

@Serializable
data class RemoteDraftPayload(
    val version: Int = DRAFT_SCHEMA_VERSION,
    val name: String = "",
    val gender: String? = null,
    val age: Int? = null,
    @SerialName("height_cm") val heightCm: Double? = null,
    @SerialName("weight_kg") val weightKg: Double? = null,
    @SerialName("body_type") val bodyType: String? = null,
    val measurements: Map<String, Double> = emptyMap(),
    val step: Int = 1,
)

@Serializable
data class DraftPutBody(val payload: RemoteDraftPayload)

@Serializable
data class DraftResponse(
    val payload: RemoteDraftPayload? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class LocalDraftDto(
    val version: Int = DRAFT_SCHEMA_VERSION,
    val name: String = "",
    val gender: String? = null,
    val age: Int? = null,
    val heightCm: Double? = null,
    val weightKg: Double? = null,
    val bodyType: String? = null,
    val measurements: Map<String, Double> = emptyMap(),
    val step: Int = 1,
    val avatarId: String? = null,
    val photoPaths: Map<String, String> = emptyMap(),
    val updatedAtMillis: Long = 0L,
)

fun AvatarDraft.toLocalDto() = LocalDraftDto(
    name = name, gender = gender?.apiValue, age = age, heightCm = heightCm, weightKg = weightKg,
    bodyType = bodyType.apiValue, measurements = measurements, step = currentStep, avatarId = avatarId,
    photoPaths = photoPaths.mapKeys { it.key.apiValue }, updatedAtMillis = updatedAtMillis,
)

fun LocalDraftDto.toDomain() = AvatarDraft(
    name = name,
    gender = Gender.entries.firstOrNull { it.apiValue == gender },
    age = age, heightCm = heightCm, weightKg = weightKg,
    bodyType = BodyType.fromApi(bodyType),
    measurements = measurements,
    currentStep = step.coerceIn(1, 4),
    avatarId = avatarId,
    photoPaths = photoPaths.mapNotNull { (k, v) -> PhotoKind.fromApi(k)?.let { it to v } }.toMap(),
    updatedAtMillis = updatedAtMillis,
)

fun AvatarDraft.toRemotePayload() = RemoteDraftPayload(
    name = name, gender = gender?.apiValue, age = age, heightCm = heightCm, weightKg = weightKg,
    bodyType = bodyType.apiValue, measurements = measurements, step = currentStep,
)

fun DraftResponse.toDomainOrNull(): AvatarDraft? {
    val p = payload ?: return null
    if (p.version > DRAFT_SCHEMA_VERSION) return null
    return AvatarDraft(
        name = p.name,
        gender = Gender.entries.firstOrNull { it.apiValue == p.gender },
        age = p.age, heightCm = p.heightCm, weightKg = p.weightKg,
        bodyType = BodyType.fromApi(p.bodyType),
        measurements = p.measurements,
        currentStep = p.step.coerceIn(1, 4),
        updatedAtMillis = parseServerTime(updatedAt),
    )
}

internal fun parseServerTime(value: String?): Long = try {
    if (value == null) 0L else OffsetDateTime.parse(value).toInstant().toEpochMilli()
} catch (e: Exception) {
    0L
}
