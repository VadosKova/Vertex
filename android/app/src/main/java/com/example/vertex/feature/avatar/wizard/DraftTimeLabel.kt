package com.example.vertex.feature.avatar.wizard

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface DraftTimeLabel {
    data object Unknown : DraftTimeLabel
    data class Today(val time: String) : DraftTimeLabel
    data class Yesterday(val time: String) : DraftTimeLabel
    data class OnDate(val date: String, val time: String) : DraftTimeLabel

    companion object {
        fun of(
            savedAtMillis: Long,
            nowMillis: Long,
            zone: ZoneId = ZoneId.systemDefault(),
            locale: Locale = Locale.getDefault(),
        ): DraftTimeLabel {
            if (savedAtMillis <= 0L) return Unknown
            val saved = Instant.ofEpochMilli(savedAtMillis).atZone(zone)
            val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
            val time = saved.format(DateTimeFormatter.ofPattern("HH:mm", locale))
            val days = now.toLocalDate().toEpochDay() - saved.toLocalDate().toEpochDay()
            return when (days) {
                0L -> Today(time)
                1L -> Yesterday(time)
                else -> OnDate(saved.format(DateTimeFormatter.ofPattern("d MMM", locale)), time)
            }
        }
    }
}
