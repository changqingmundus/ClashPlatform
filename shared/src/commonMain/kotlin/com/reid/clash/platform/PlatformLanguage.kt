package com.reid.clash.platform

expect object PlatformLanguage {
    fun currentLanguage(): String

    fun getSystemLanguageTag(): String
}