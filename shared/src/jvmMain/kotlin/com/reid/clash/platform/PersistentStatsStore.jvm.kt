package com.reid.clash.platform

import com.reid.clash.main.pages.PersistentTrafficStats
import java.io.File
import java.util.Properties

/**
 * Windows / macOS 持久化流量统计。
 *
 * Windows:
 * %LOCALAPPDATA%/ClashPlatform/
 *
 * macOS:
 * ~/.clash-platform/
 */
actual object PersistentStatsStore {

    private val statsFile: File by lazy {
        val localAppData = System.getenv("LOCALAPPDATA")

        val baseDir = if (!localAppData.isNullOrBlank()) {
            File(localAppData, "ClashPlatform")
        } else {
            File(
                System.getProperty("user.home"),
                ".clash-platform"
            )
        }

        if (!baseDir.exists()) {
            baseDir.mkdirs()
        }

        File(baseDir, "persistent_traffic_stats.properties")
    }

    actual fun load(): PersistentTrafficStats {
        if (!statsFile.exists() || !statsFile.isFile) {
            return PersistentTrafficStats()
        }

        return try {
            val props = Properties()

            statsFile.inputStream().use {
                props.load(it)
            }

            PersistentTrafficStats(
                connectedCount = 0L,
                forwardedCount = props.getProperty(
                    "forwardedCount", "0"
                ).toLongOrNull() ?: 0L,
                directUploadBytes = props.getProperty(
                    "directUploadBytes", "0"
                ).toLongOrNull() ?: 0L,
                directDownloadBytes = props.getProperty(
                    "directDownloadBytes", "0"
                ).toLongOrNull() ?: 0L,
                proxyUploadBytes = props.getProperty(
                    "proxyUploadBytes", "0"
                ).toLongOrNull() ?: 0L,
                proxyDownloadBytes = props.getProperty(
                    "proxyDownloadBytes", "0"
                ).toLongOrNull() ?: 0L
            )
        } catch (_: Exception) {
            PersistentTrafficStats()
        }
    }

    actual fun save(stats: PersistentTrafficStats) {
        try {
            val props = Properties().apply {
                setProperty(
                    "forwardedCount",
                    stats.forwardedCount.toString()
                )
                setProperty(
                    "directUploadBytes",
                    stats.directUploadBytes.toString()
                )
                setProperty(
                    "directDownloadBytes",
                    stats.directDownloadBytes.toString()
                )
                setProperty(
                    "proxyUploadBytes",
                    stats.proxyUploadBytes.toString()
                )
                setProperty(
                    "proxyDownloadBytes",
                    stats.proxyDownloadBytes.toString()
                )
            }

            statsFile.outputStream().use {
                props.store(it, "Persistent ClashPlatform Traffic Stats")
            }
        } catch (_: Exception) {
        }
    }

    actual fun clear(): PersistentTrafficStats {
        val empty = PersistentTrafficStats()
        save(empty)
        return empty
    }
}