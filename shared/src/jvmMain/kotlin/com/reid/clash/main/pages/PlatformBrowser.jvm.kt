package com.reid.clash.main.pages

import java.awt.Desktop
import java.net.URI

actual fun openExternalWebUi(url: String) {
    try {
        val uri = URI(url)

        if (
            Desktop.isDesktopSupported() &&
            Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)
        ) {
            Desktop.getDesktop().browse(uri)
            return
        }

        val os = System.getProperty("os.name").lowercase()

        val command = when {
            os.contains("windows") ->
                listOf("rundll32", "url.dll,FileProtocolHandler", url)
            os.contains("mac") ->
                listOf("open", url)
            else ->
                listOf("xdg-open", url)
        }

        ProcessBuilder(command).start()
    } catch (e: Exception) {
        e.printStackTrace()
    }
}