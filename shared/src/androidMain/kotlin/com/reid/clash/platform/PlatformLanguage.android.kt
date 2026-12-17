package com.reid.clash.platform

import java.util.Locale

actual object PlatformLanguage {

    actual fun currentLanguage(): String {
        return getSystemLanguageTag()
    }

    actual fun getSystemLanguageTag(): String {
        val locale = Locale.getDefault()

        val language = locale.language.lowercase()
        val country = locale.country.uppercase()

        return when {
            language == "zh" && country in listOf("TW", "HK", "MO") -> {
                "zh-TW"
            }

            language == "zh" -> {
                "zh-CN"
            }

            language == "ja" -> {
                "ja"
            }

            language == "ko" -> {
                "ko"
            }

            else -> {
                "en"
            }
        }
    }
}