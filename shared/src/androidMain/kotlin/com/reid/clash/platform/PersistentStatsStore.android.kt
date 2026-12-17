package com.reid.clash.platform

import com.reid.clash.AndroidPlatformContext
import com.reid.clash.main.pages.PersistentTrafficStats

actual object PersistentStatsStore {

    private const val PREFS_NAME = "persistent_traffic_stats"

    private const val KEY_FORWARDED_COUNT = "forwardedCount"
    private const val KEY_DIRECT_UPLOAD = "directUploadBytes"
    private const val KEY_DIRECT_DOWNLOAD = "directDownloadBytes"
    private const val KEY_PROXY_UPLOAD = "proxyUploadBytes"
    private const val KEY_PROXY_DOWNLOAD = "proxyDownloadBytes"

    private fun preferences() =
        AndroidPlatformContext.requireContext()
            .getSharedPreferences(
                PREFS_NAME,
                android.content.Context.MODE_PRIVATE
            )

    actual fun load(): PersistentTrafficStats {
        val prefs = preferences()

        return PersistentTrafficStats(
            connectedCount = 0L,
            forwardedCount = prefs.getLong(KEY_FORWARDED_COUNT, 0L),
            directUploadBytes = prefs.getLong(KEY_DIRECT_UPLOAD, 0L),
            directDownloadBytes = prefs.getLong(KEY_DIRECT_DOWNLOAD, 0L),
            proxyUploadBytes = prefs.getLong(KEY_PROXY_UPLOAD, 0L),
            proxyDownloadBytes = prefs.getLong(KEY_PROXY_DOWNLOAD, 0L)
        )
    }

    actual fun save(stats: PersistentTrafficStats) {
        preferences()
            .edit()
            .putLong(KEY_FORWARDED_COUNT, stats.forwardedCount)
            .putLong(KEY_DIRECT_UPLOAD, stats.directUploadBytes)
            .putLong(KEY_DIRECT_DOWNLOAD, stats.directDownloadBytes)
            .putLong(KEY_PROXY_UPLOAD, stats.proxyUploadBytes)
            .putLong(KEY_PROXY_DOWNLOAD, stats.proxyDownloadBytes)
            .apply()
    }

    actual fun clear(): PersistentTrafficStats {
        preferences()
            .edit()
            .clear()
            .apply()

        return PersistentTrafficStats(
            connectedCount = 0L,
            forwardedCount = 0L,
            directUploadBytes = 0L,
            directDownloadBytes = 0L,
            proxyUploadBytes = 0L,
            proxyDownloadBytes = 0L
        )
    }
}