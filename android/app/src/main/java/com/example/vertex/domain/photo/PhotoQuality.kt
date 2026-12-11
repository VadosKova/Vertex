package com.example.vertex.domain.photo

import com.example.vertex.domain.model.PhotoIssue
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt


object PhotoQuality {
    const val MIN_SIDE = 480
    const val BLUR_THRESHOLD = 60.0
    const val DARK_THRESHOLD = 55.0
    const val BRIGHT_THRESHOLD = 210.0
    const val PROBE_SIDE = 640
    const val MAX_SIDE = 1600

    data class Metrics(val blur: Double, val brightness: Double)

    fun probeSize(width: Int, height: Int): Pair<Int, Int> {
        val scale = min(1.0, min(PROBE_SIDE.toDouble() / width, PROBE_SIDE.toDouble() / height))
        return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
    }

    fun storedSize(width: Int, height: Int): Pair<Int, Int> {
        val scale = min(1.0, min(MAX_SIDE.toDouble() / width, MAX_SIDE.toDouble() / height))
        return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
    }

    fun luma(r: Int, g: Int, b: Int): Int = (r * 19595 + g * 38470 + b * 7471 + 0x8000) shr 16

    fun metrics(gray: IntArray, width: Int, height: Int): Metrics {
        require(gray.size == width * height) { "gray size does not match ${width}x$height" }
        var sum = 0.0
        for (v in gray) sum += v
        val brightness = if (gray.isEmpty()) 0.0 else sum / gray.size

        if (width < 3 || height < 3) return Metrics(blur = 0.0, brightness = brightness)

        var lapSum = 0.0
        var lapSumSq = 0.0
        var n = 0
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val lap = 4 * gray[row + x] - gray[row - width + x] - gray[row + width + x] - gray[row + x - 1] - gray[row + x + 1]
                lapSum += lap
                lapSumSq += lap.toDouble() * lap
                n++
            }
        }
        val mean = lapSum / n
        return Metrics(blur = lapSumSq / n - mean * mean, brightness = brightness)
    }

    fun assess(width: Int, height: Int, gray: IntArray, probeWidth: Int, probeHeight: Int): Set<PhotoIssue> {
        val issues = linkedSetOf<PhotoIssue>()
        if (min(width, height) < MIN_SIDE) issues += PhotoIssue.TOO_SMALL
        val m = metrics(gray, probeWidth, probeHeight)
        if (m.blur < BLUR_THRESHOLD) issues += PhotoIssue.BLURRY
        if (m.brightness < DARK_THRESHOLD) issues += PhotoIssue.TOO_DARK
        else if (m.brightness > BRIGHT_THRESHOLD) issues += PhotoIssue.TOO_BRIGHT
        return issues
    }
}
