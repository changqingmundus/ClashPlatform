package com.reid.clash.platform

import java.awt.FileDialog
import java.awt.Frame
import java.io.File

actual suspend fun pickYamlFileFromSystem(
    dialogTitle: String
): String? {

    val dialog = FileDialog(
        null as Frame?,
        dialogTitle,
        FileDialog.LOAD
    ).apply {

        filenameFilter = { _, name ->
            name.endsWith(".yaml", ignoreCase = true) ||
                name.endsWith(".yml", ignoreCase = true)
        }

        isVisible = true
    }

    val dir = dialog.directory ?: return null
    val file = dialog.file ?: return null

    return File(dir, file).absolutePath
}