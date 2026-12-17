package com.reid.clash.platform

import android.content.Intent
import com.reid.clash.AndroidPlatformContext
import java.io.File

actual suspend fun pickYamlFileFromSystem(
    dialogTitle: String
): String? {

    return try {

        val uri = AndroidFilePickerBridge.pick(dialogTitle)
            ?: return null

        val context = AndroidPlatformContext.applicationContext
            ?: return null

        val fileName = context.contentResolver
            .query(uri, null, null, null, null)
            ?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(
                    android.provider.OpenableColumns.DISPLAY_NAME
                )

                if (nameIndex >= 0 && cursor.moveToFirst()) {
                    cursor.getString(nameIndex)
                } else {
                    null
                }
            } ?: "imported.yaml"

        if (
            !fileName.endsWith(".yaml", true) &&
            !fileName.endsWith(".yml", true)
        ) {
            throw IllegalArgumentException("请选择 YAML 配置文件")
        }

        val cacheDir = File(context.cacheDir, "yaml_imports")
        cacheDir.mkdirs()

        val safeName = fileName.replace(
            Regex("""[\\/:*?"<>|]"""),
            "_"
        )

        val target = File(
            cacheDir,
            "${System.currentTimeMillis()}_$safeName"
        )

        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return null

        target.absolutePath

    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}