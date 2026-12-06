package com.example.vertex.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.example.vertex.core.designsystem.theme.VertexTheme


@Composable
fun VertexSlider(
    value: Float?,
    onValueChange: (Float) -> Unit,
    min: Float,
    max: Float,
    modifier: Modifier = Modifier,
    step: Float = 1f,
    isError: Boolean = false,
    description: String = "",
) {
    val colors = MaterialTheme.colorScheme
    val accent = if (isError) colors.error else colors.primary
    val inactive = VertexTheme.extraColors.inputBorder
    val currentOnChange by rememberUpdatedState(onValueChange)
    val fraction = if (value == null) 0.5f else SliderMath.fraction(value, min, max)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(20.dp)
            .pointerInput(min, max, step) {
                detectTapGestures { pos ->
                    currentOnChange(SliderMath.valueAt(pos.x / size.width, min, max, step))
                }
            }
            .pointerInput(min, max, step) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    currentOnChange(SliderMath.valueAt(change.position.x / size.width, min, max, step))
                }
            }
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(value ?: min, min..max)
                setProgress { target -> currentOnChange(SliderMath.valueAt(
                    SliderMath.fraction(target, min, max), min, max, step)); true }
            },
    ) {
        val trackH = 4.dp.toPx()
        val cy = size.height / 2
        val r = trackH / 2
        drawRoundRect(inactive, Offset(0f, cy - r), Size(size.width, trackH), CornerRadius(r))
        val thumbR = 7.dp.toPx()
        val x = (thumbR + fraction * (size.width - 2 * thumbR))
        if (value != null) {
            drawRoundRect(accent, Offset(0f, cy - r), Size(x, trackH), CornerRadius(r))
        }
        val thumbColor = if (value == null) colors.onSurfaceVariant.copy(alpha = 0.55f) else accent
        drawCircle(colors.surface, radius = thumbR + 1.5.dp.toPx(), center = Offset(x, cy))
        drawCircle(thumbColor, radius = thumbR, center = Offset(x, cy))
    }
}
