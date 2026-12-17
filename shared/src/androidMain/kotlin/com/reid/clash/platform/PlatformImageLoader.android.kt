package com.reid.clash.platform

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.reid.clash.AndroidPlatformContext
import java.io.File

actual fun loadPreferredPngOrIco(
    baseNames: List<String>,
    targetPx: Int
): ImageBitmap? {

    val context = AndroidPlatformContext.requireContext()

    fun scaleBitmap(source: Bitmap): Bitmap {
        if (targetPx <= 0) return source

        val maxSide = maxOf(source.width, source.height)

        if (maxSide <= targetPx) {
            return source
        }

        val scale = targetPx.toFloat() / maxSide.toFloat()

        val width = (source.width * scale)
            .toInt()
            .coerceAtLeast(1)

        val height = (source.height * scale)
            .toInt()
            .coerceAtLeast(1)

        return Bitmap.createScaledBitmap(
            source,
            width,
            height,
            true
        )
    }

    for (baseName in baseNames) {
        val fileName = "$baseName.png"

        // 1. 尝试读取应用 assets。
        val assetPaths = listOf(
            fileName,
            "icons/$fileName",
            "images/$fileName",
            "resources/$fileName"
        )

        for (assetPath in assetPaths) {
            try {
                val bitmap = context.assets
                    .open(assetPath)
                    .use { input ->
                        BitmapFactory.decodeStream(input)
                    }

                if (bitmap != null) {
                    return scaleBitmap(bitmap).asImageBitmap()
                }
            } catch (_: Exception) {
                // 尝试下一个位置。
            }
        }

        // 2. 尝试应用内部文件目录。
        val fileCandidates = listOf(
            File(context.filesDir, fileName),
            File(context.filesDir, "icons/$fileName"),
            File(context.filesDir, "images/$fileName")
        )

        for (file in fileCandidates) {
            if (!file.isFile) continue

            try {
                val bitmap = BitmapFactory.decodeFile(file.absolutePath)

                if (bitmap != null) {
                    return scaleBitmap(bitmap).asImageBitmap()
                }
            } catch (_: Exception) {
                // 尝试下一个位置。
            }
        }
    }

    return null
}