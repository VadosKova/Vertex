package com.example.vertex.domain.validation

import com.example.vertex.domain.model.AvatarDraft
import com.example.vertex.domain.model.MeasurementSpec
import com.example.vertex.domain.model.PhotoKind

sealed interface Issue {
    data object Required : Issue
    data class OutOfRange(val min: Double, val max: Double) : Issue
    data object ImplausibleBmi : Issue
    data class Relation(val other: String, val kind: RelationKind) : Issue
}

enum class RelationKind { NOT_GREATER_THAN, SHORTER_THAN }

object GeneralField {
    const val GENDER = "gender"
    const val AGE = "age"
    const val HEIGHT = "height_cm"
    const val WEIGHT = "weight_kg"
    const val FRONT_PHOTO = "front_photo"
}

data class StepValidation(val issues: Map<String, Issue>) {
    val isValid: Boolean get() = issues.isEmpty()
}

object AvatarValidator {
    val AGE_RANGE = 12..100
    val HEIGHT_RANGE = 100.0..250.0
    val WEIGHT_RANGE = 30.0..250.0
    val BMI_RANGE = 12.0..60.0

    val REQUIRED_MEASUREMENTS = listOf("chest_circumference", "waist_circumference", "hip_circumference")

    private data class Pair(val smaller: String, val larger: String, val strict: Boolean)

    private val PAIRS = listOf(
        Pair("underbust_circumference", "chest_circumference", strict = false),
        Pair("bicep_relaxed", "bicep_flexed", strict = false),
        Pair("inseam", "outseam", strict = true),
        Pair("foot_width", "foot_length", strict = true),
        Pair("wrist_circumference", "forearm_circumference", strict = false),
    )

    fun validateGeneral(draft: AvatarDraft): Map<String, Issue> {
        val issues = linkedMapOf<String, Issue>()
        if (draft.gender == null) issues[GeneralField.GENDER] = Issue.Required

        val age = draft.age
        if (age == null) issues[GeneralField.AGE] = Issue.Required
        else if (age !in AGE_RANGE) issues[GeneralField.AGE] = Issue.OutOfRange(AGE_RANGE.first.toDouble(), AGE_RANGE.last.toDouble())

        val height = draft.heightCm
        if (height == null) issues[GeneralField.HEIGHT] = Issue.Required
        else if (height !in HEIGHT_RANGE) issues[GeneralField.HEIGHT] = Issue.OutOfRange(HEIGHT_RANGE.start, HEIGHT_RANGE.endInclusive)

        val weight = draft.weightKg
        if (weight == null) issues[GeneralField.WEIGHT] = Issue.Required
        else if (weight !in WEIGHT_RANGE) issues[GeneralField.WEIGHT] = Issue.OutOfRange(WEIGHT_RANGE.start, WEIGHT_RANGE.endInclusive)

        if (height != null && weight != null && GeneralField.HEIGHT !in issues && GeneralField.WEIGHT !in issues) {
            val bmi = weight / ((height / 100) * (height / 100))
            if (bmi !in BMI_RANGE) issues[GeneralField.WEIGHT] = Issue.ImplausibleBmi
        }
        return issues
    }

    fun validateMeasurement(spec: MeasurementSpec, key: String, value: Double?): Issue? {
        if (value == null) return null
        val field = spec.field(key) ?: return null
        return if (value < field.min || value > field.max) Issue.OutOfRange(field.min, field.max) else null
    }

    fun validateMeasurements(spec: MeasurementSpec, measurements: Map<String, Double>): Map<String, Issue> {
        val issues = linkedMapOf<String, Issue>()
        for ((key, value) in measurements) {
            validateMeasurement(spec, key, value)?.let { issues[key] = it }
        }
        if (issues.isNotEmpty()) return issues

        for (pair in PAIRS) {
            val small = measurements[pair.smaller] ?: continue
            val large = measurements[pair.larger] ?: continue
            val ok = if (pair.strict) small < large else small <= large
            if (!ok) {
                issues[pair.smaller] = Issue.Relation(
                    other = pair.larger,
                    kind = if (pair.strict) RelationKind.SHORTER_THAN else RelationKind.NOT_GREATER_THAN,
                )
            }
        }
        return issues
    }

    fun missingRequired(measurements: Map<String, Double>): List<String> =
        REQUIRED_MEASUREMENTS.filter { it !in measurements }

    fun validateStep(spec: MeasurementSpec, draft: AvatarDraft, step: Int): StepValidation {
        val issues = linkedMapOf<String, Issue>()
        when (step) {
            1 -> issues.putAll(validateGeneral(draft))
            2, 3 -> {
                issues.putAll(validateMeasurements(spec, draft.measurements))
                for (key in REQUIRED_MEASUREMENTS) {
                    val belongsHere = spec.field(key)?.wizardStep == step
                    if (belongsHere && key !in draft.measurements) issues[key] = Issue.Required
                }
            }
            4 -> if (PhotoKind.FRONT !in draft.photoPaths) issues[GeneralField.FRONT_PHOTO] = Issue.Required
        }
        return StepValidation(issues)
    }

    fun validateAll(spec: MeasurementSpec, draft: AvatarDraft): StepValidation {
        val all = linkedMapOf<String, Issue>()
        (1..4).forEach { all.putAll(validateStep(spec, draft, it).issues) }
        return StepValidation(all)
    }
}
