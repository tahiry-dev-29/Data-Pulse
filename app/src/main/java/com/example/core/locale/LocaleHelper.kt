package com.example.core.locale

import java.util.Locale

object LocaleHelper {
    fun currentSystemLanguageLabel(): String {
        val locale = Locale.getDefault()
        return locale.getDisplayName(locale).replaceFirstChar { it.titlecase(locale) }
    }
}
