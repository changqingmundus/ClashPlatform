package com.reid.clash.platform

import java.util.Locale

actual object PlatformLanguage {

    actual fun currentLanguage(): String {
        return getSystemLanguageTag()
    }

    actual fun getSystemLanguageTag(): String {
        val locale = Locale.getDefault()

        return when {
            locale.language == "zh" -> {
                when (locale.country.uppercase()) {
                    "TW", "HK", "MO" -> "zh-TW"
                    else -> "zh-CN"
                }
            }

            locale.language == "ja" -> "ja"
            locale.language == "ko" -> "ko"
            else -> "en"
        }
    }
}