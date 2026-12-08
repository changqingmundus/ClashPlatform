package com.reid.clash.main.overview

sealed class AppStatus {
    object Unknown : AppStatus()
    object Idle : AppStatus()
    object NoProfile : AppStatus()
    object Running : AppStatus()

    data class Error(
        val reason: String
    ) : AppStatus()
}