package com.example.vertex.feature.avatar.wizard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vertex.R
import com.example.vertex.core.designsystem.component.VertexPrimaryButton
import com.example.vertex.domain.model.MeasurementField
import com.example.vertex.domain.model.MeasurementGroup
import com.example.vertex.domain.model.MeasurementSpec

fun helpCounter(spec: MeasurementSpec, field: MeasurementField): Pair<Int, Int>? {
    if (field.isAdvanced) return null
    val basic = (2..3).flatMap { spec.fieldsForStep(it, includeAdvanced = false) }
    val index = basic.indexOfFirst { it.key == field.key }
    return if (index < 0) null else (index + 1) to basic.size
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeasureHelpSheet(
    field: MeasurementField,
    spec: MeasurementSpec,
    language: String,
    currentValueText: String?,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val counter = helpCounter(spec, field)
    val steps = field.guide.forLanguage(language)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(width = 40.dp, height = 4.dp).background(colors.onSurfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(2.dp)))
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.help_title, measurementLabel(field.key)),
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 20.sp, lineHeight = 26.sp),
                    color = colors.onSurface,
                )
                Text(
                    if (counter != null) stringResource(R.string.help_subtitle_counter, field.wizardStep, counter.first, counter.second)
                    else stringResource(R.string.help_subtitle_simple, field.wizardStep),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }

            MeasureIllustration(field.group, currentValueText)

            Text(field.hint.forLanguage(language), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                steps.forEachIndexed { index, text ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        Box(Modifier.size(24.dp).background(colors.primary.copy(alpha = 0.15f), CircleShape), contentAlignment = Alignment.Center) {
                            Text("${index + 1}", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.primary)
                        }
                        Text(text, style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp), color = colors.onSurface, modifier = Modifier.weight(1f))
                    }
                }
            }

            VertexPrimaryButton(stringResource(R.string.help_got_it), onDismiss, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun MeasureIllustration(group: MeasurementGroup, valueText: String?) {
    val colors = MaterialTheme.colorScheme
    val bodyColor = colors.onSurfaceVariant.copy(alpha = 0.35f)
    val tapeColor = colors.primary
    val tapeY = when (group) {
        MeasurementGroup.HEAD_NECK -> 0.17f
        MeasurementGroup.TORSO -> 0.36f
        MeasurementGroup.ARMS -> 0.46f
        MeasurementGroup.LOWER -> 0.62f
        MeasurementGroup.FOOT -> 0.93f
        MeasurementGroup.OTHER -> 0.5f
    }
    Box(
        modifier = Modifier.fillMaxWidth().height(170.dp).background(colors.primary.copy(alpha = 0.08f), RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(width = 110.dp, height = 150.dp)) {
            val w = size.width
            val h = size.height
            drawCircle(bodyColor, radius = w * 0.14f, center = Offset(w / 2, h * 0.09f))
            drawRoundRect(bodyColor, Offset(w * 0.28f, h * 0.2f), Size(w * 0.44f, h * 0.38f), CornerRadius(w * 0.1f))
            drawRoundRect(bodyColor, Offset(w * 0.12f, h * 0.22f), Size(w * 0.11f, h * 0.34f), CornerRadius(w * 0.05f))
            drawRoundRect(bodyColor, Offset(w * 0.77f, h * 0.22f), Size(w * 0.11f, h * 0.34f), CornerRadius(w * 0.05f))
            drawRoundRect(bodyColor, Offset(w * 0.3f, h * 0.58f), Size(w * 0.17f, h * 0.4f), CornerRadius(w * 0.06f))
            drawRoundRect(bodyColor, Offset(w * 0.53f, h * 0.58f), Size(w * 0.17f, h * 0.4f), CornerRadius(w * 0.06f))
            val y = h * tapeY
            drawRoundRect(tapeColor, Offset(w * 0.05f, y - 2.dp.toPx()), Size(w * 0.9f, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
        }
        if (valueText != null) {
            Text(
                valueText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onPrimary,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).background(colors.primary, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}
