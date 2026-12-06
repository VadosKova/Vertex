package com.example.vertex.core.util

import kotlin.math.roundToInt

object NumberText {
    fun parse(text: String): Double? {
        val cleaned = text.trim().replace(',', '.')
        if (cleaned.isEmpty() || cleaned == ".") return null
        return cleaned.toDoubleOrNull()
    }

    fun sanitize(input: String, maxIntDigits: Int = 3, allowDecimal: Boolean = true): String {
        val out = StringBuilder()
        var sepSeen = false
        var intDigits = 0
        var fracDigits = 0
        for (ch in input) {
            when {
                ch.isDigit() -> {
                    if (!sepSeen) { if (intDigits < maxIntDigits) { out.append(ch); intDigits++ } }
                    else if (fracDigits < 1) { out.append(ch); fracDigits++ }
                }
                (ch == '.' || ch == ',') && allowDecimal && !sepSeen && intDigits > 0 -> { out.append('.'); sepSeen = true }
            }
        }
        return out.toString()
    }

    fun format(value: Double?): String = when {
        value == null -> ""
        value == value.roundToInt().toDouble() -> value.roundToInt().toString()
        else -> "%.1f".format(java.util.Locale.US, value)
    }
}
