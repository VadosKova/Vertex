package com.example.vertex.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun Modifier.centerGlow(color: Color, centerY: Dp = 330.dp, radius: Dp = 170.dp): Modifier = drawBehind {
    val center = Offset(size.width / 2f, centerY.toPx())
    drawCircle(
        brush = Brush.radialGradient(colors = listOf(color, Color.Transparent), center = center, radius = radius.toPx()),
        radius = radius.toPx(),
        center = center,
    )
}
