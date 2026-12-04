package com.example.vertex.domain.model

data class LocalizedText(val uk: String, val en: String) {
    fun forLanguage(language: String): String = if (language == "uk") uk else en
}

data class LocalizedList(val uk: List<String>, val en: List<String>) {
    fun forLanguage(language: String): List<String> = if (language == "uk") uk else en
}

enum class MeasurementGroup {
    HEAD_NECK, TORSO, ARMS, LOWER, FOOT,
    OTHER;

    companion object {
        fun fromApi(value: String): MeasurementGroup = when (value) {
            "head_neck" -> HEAD_NECK
            "torso" -> TORSO
            "arms" -> ARMS
            "lower" -> LOWER
            "foot" -> FOOT
            else -> OTHER
        }
    }
}

enum class MeasurementUnit { CM, EU }

data class MeasurementField(
    val key: String,
    val group: MeasurementGroup,
    val min: Double,
    val max: Double,
    val unit: MeasurementUnit,
    val wizardStep: Int,
    val isAdvanced: Boolean,
    val order: Int,
    val hint: LocalizedText,
    val guide: LocalizedList,
)

data class MeasurementSpec(val fields: List<MeasurementField>) {
    private val byKey = fields.associateBy { it.key }

    fun field(key: String): MeasurementField? = byKey[key]

    fun fieldsForStep(step: Int, includeAdvanced: Boolean): List<MeasurementField> =
        fields.filter { it.wizardStep == step && (includeAdvanced || !it.isAdvanced) }.sortedBy { it.order }
}
