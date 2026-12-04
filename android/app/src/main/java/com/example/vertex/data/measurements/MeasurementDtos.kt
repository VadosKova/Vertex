package com.example.vertex.data.measurements

import com.example.vertex.domain.model.LocalizedList
import com.example.vertex.domain.model.LocalizedText
import com.example.vertex.domain.model.MeasurementField
import com.example.vertex.domain.model.MeasurementGroup
import com.example.vertex.domain.model.MeasurementSpec
import com.example.vertex.domain.model.MeasurementUnit
import kotlinx.serialization.Serializable

@Serializable
data class LocalizedTextDto(val uk: String = "", val en: String = "")

@Serializable
data class LocalizedListDto(val uk: List<String> = emptyList(), val en: List<String> = emptyList())

@Serializable
data class MeasurementFieldDto(
    val key: String,
    val group: String = "",
    val min: Double,
    val max: Double,
    val unit: String = "cm",
    val step: Int,
    val advanced: Boolean = false,
    val order: Int = 0,
    val hint: LocalizedTextDto = LocalizedTextDto(),
    val steps: LocalizedListDto = LocalizedListDto(),
)

fun List<MeasurementFieldDto>.toDomain() = MeasurementSpec(
    map {
        MeasurementField(
            key = it.key,
            group = MeasurementGroup.fromApi(it.group),
            min = it.min,
            max = it.max,
            unit = if (it.unit.equals("EU", ignoreCase = true)) MeasurementUnit.EU else MeasurementUnit.CM,
            wizardStep = it.step,
            isAdvanced = it.advanced,
            order = it.order,
            hint = LocalizedText(it.hint.uk, it.hint.en),
            guide = LocalizedList(it.steps.uk, it.steps.en),
        )
    }.sortedBy { f -> f.order },
)
