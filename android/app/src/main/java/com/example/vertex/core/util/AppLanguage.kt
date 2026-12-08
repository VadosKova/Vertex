package com.example.vertex.core.util

import java.util.Locale


object AppLanguage {
    const val UK = "uk"
    const val EN = "en"

    fun fromSystem(locale: Locale = Locale.getDefault()): String =
        if (locale.language == "en") EN else UK

    fun locale(language: String = fromSystem()): Locale = Locale.forLanguageTag(language)
}
