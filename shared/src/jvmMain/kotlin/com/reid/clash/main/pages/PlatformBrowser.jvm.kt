package com.reid.clash.main.pages

import java.awt.Desktop
import java.net.URI

internal actual fun openPlatformBrowser(url: String) {
    try {
        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().browse(URI(url))
        } else {
            println("[Browser] Desktop browsing is not supported.")
        }
    } catch (e: Exception) {
        println("[Browser] Failed to open browser: ${e.message}")
        e.printStackTrace()
    }
}