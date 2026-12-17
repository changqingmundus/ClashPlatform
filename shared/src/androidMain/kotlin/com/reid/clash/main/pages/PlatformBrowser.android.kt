package com.reid.clash.main.pages

import android.content.Intent
import android.net.Uri
import android.util.Log
import com.reid.clash.AndroidPlatformContext

internal actual fun openExternalWebUi(url: String) {
    try {
        val context = AndroidPlatformContext.requireContext()

        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(url)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        context.startActivity(intent)

    } catch (e: Exception) {
        Log.e(
            "MyProxyClient",
            "Failed to open external Web UI: $url",
            e
        )
    }
}