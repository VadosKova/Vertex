package com.example.vertex.core.designsystem.component

import kotlin.math.roundToInt

object SliderMath {
    fun fraction(value: Float, min: Float, max: Float): Float {
        if (max <= min) return 0f
        return ((value - min) / (max - min)).coerceIn(0f, 1f)
    }

    fun valueAt(fraction: Float, min: Float, max: Float, step: Float): Float {
        val raw = min + fraction.coerceIn(0f, 1f) * (max - min)
        if (step <= 0f) return raw
        val steps = ((raw - min) / step).roundToInt()
        return (min + steps * step).coerceIn(min, max)
    }
}
