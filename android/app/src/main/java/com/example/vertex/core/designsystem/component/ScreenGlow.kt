package com.example.vertex.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun Modifier.screenGlow(color: Color, fromEnd: Dp = 70.dp, radius: Dp = 190.dp): Modifier = drawBehind {
    val center = Offset(size.width - fromEnd.toPx(), 0f)
    drawCircle(
        brush = Brush.radialGradient(colors = listOf(color, Color.Transparent), center = center, radius = radius.toPx()),
        radius = radius.toPx(),
        center = center,
    )
}
