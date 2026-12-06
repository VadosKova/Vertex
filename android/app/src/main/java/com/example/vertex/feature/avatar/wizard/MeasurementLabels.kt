package com.example.vertex.feature.avatar.wizard

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.vertex.R
import com.example.vertex.domain.model.MeasurementUnit
import com.example.vertex.domain.validation.GeneralField
import com.example.vertex.domain.validation.Issue
import com.example.vertex.domain.validation.RelationKind

object MeasurementLabels {
    @StringRes
    fun labelRes(key: String): Int? = when (key) {
        "shoulder_width" -> R.string.measure_shoulder_width
        "chest_circumference" -> R.string.measure_chest
        "underbust_circumference" -> R.string.measure_underbust
        "waist_circumference" -> R.string.measure_waist
        "abdomen_circumference" -> R.string.measure_abdomen
        "neck_circumference" -> R.string.measure_neck
        "arm_length" -> R.string.measure_arm_length
        "bicep_relaxed" -> R.string.measure_bicep_relaxed
        "hip_circumference" -> R.string.measure_hip
        "inseam" -> R.string.measure_inseam
        "thigh_circumference" -> R.string.measure_thigh
        "knee_circumference" -> R.string.measure_knee
        "calf_circumference" -> R.string.measure_calf
        "foot_size_eu" -> R.string.measure_foot_size
        "bicep_flexed" -> R.string.measure_bicep_flexed
        "forearm_circumference" -> R.string.measure_forearm
        "wrist_circumference" -> R.string.measure_wrist
        "torso_length" -> R.string.measure_torso_length
        "head_circumference" -> R.string.measure_head
        "face_length" -> R.string.measure_face_length
        "face_width" -> R.string.measure_face_width
        "outseam" -> R.string.measure_outseam
        "ankle_circumference" -> R.string.measure_ankle
        "foot_length" -> R.string.measure_foot_length
        "foot_width" -> R.string.measure_foot_width
        else -> null
    }

    fun prettify(key: String): String =
        key.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

@Composable
fun measurementLabel(key: String): String =
    MeasurementLabels.labelRes(key)?.let { stringResource(it) } ?: MeasurementLabels.prettify(key)

@Composable
fun unitLabel(unit: MeasurementUnit): String = when (unit) {
    MeasurementUnit.CM -> stringResource(R.string.unit_cm)
    MeasurementUnit.EU -> stringResource(R.string.unit_eu)
}

@Composable
fun issueMessage(field: String, issue: Issue, unit: String): String = when (issue) {
    Issue.Required -> stringResource(R.string.issue_required)
    is Issue.OutOfRange -> stringResource(
        R.string.issue_range,
        com.example.vertex.core.util.NumberText.format(issue.min),
        com.example.vertex.core.util.NumberText.format(issue.max),
        unit,
    )
    Issue.ImplausibleBmi -> stringResource(R.string.issue_bmi)
    is Issue.Relation -> stringResource(
        if (issue.kind == RelationKind.NOT_GREATER_THAN) R.string.issue_relation_not_greater else R.string.issue_relation_shorter,
        measurementLabel(field),
        measurementLabel(issue.other),
    )
}

@Composable
fun generalUnit(field: String): String = when (field) {
    GeneralField.HEIGHT -> stringResource(R.string.unit_cm)
    GeneralField.WEIGHT -> stringResource(R.string.unit_kg)
    GeneralField.AGE -> stringResource(R.string.unit_years)
    else -> ""
}
