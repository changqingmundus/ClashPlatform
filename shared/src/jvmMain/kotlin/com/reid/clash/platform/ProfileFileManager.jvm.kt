package com.reid.clash.platform

import java.io.File
import java.net.HttpURLConnection
import java.net.URL

actual object ProfileFileManager {

    private fun resolveCoreCfgDir(): File {
        val candidates = listOf(
            File("corecfg"),
            File("../corecfg"),
            File("../../corecfg")
        )

        val dir = candidates.firstOrNull {
            it.exists() && it.isDirectory
        } ?: File("corecfg")

        if (!dir.exists()) {
            dir.mkdirs()
        }

        return dir
    }

    private fun resolveProfilesDir(): File {
        return File(resolveCoreCfgDir(), "profiles").apply {
            if (!exists()) mkdirs()
        }
    }

    private fun isYamlFile(file: File): Boolean {
        return file.isFile &&
                (
                        file.extension.equals("yaml", ignoreCase = true) ||
                                file.extension.equals("yml", ignoreCase = true)
                        )
    }

    private fun safeFileName(name: String): String {
        return name.trim()
            .removeSuffix(".yaml")
            .removeSuffix(".yml")
            .ifBlank { "profile" }
            .replace(Regex("""[\\/:*?"<>|]"""), "_")
    }

    private fun toProfileInfo(file: File): ProfileFileInfo {
        return ProfileFileInfo(
            name = file.nameWithoutExtension,
            filePath = file.absolutePath,
            lastModified = file.lastModified()
        )
    }

    actual fun listProfiles(): List<ProfileFileInfo> {
        return resolveProfilesDir()
            .listFiles()
            .orEmpty()
            .filter(::isYamlFile)
            .sortedBy { it.lastModified() }
            .map(::toProfileInfo)
    }

    actual fun importLocal(sourcePath: String): ProfileFileInfo {
        val source = File(sourcePath)

        require(source.exists() && source.isFile) {
            "所选文件不存在"
        }

        require(isYamlFile(source)) {
            "请选择 YAML 配置文件"
        }

        val target = File(resolveProfilesDir(), source.name)

        source.copyTo(target, overwrite = true)

        return toProfileInfo(target)
    }

    actual suspend fun downloadRemote(
        name: String,
        url: String
    ): ProfileFileInfo {
        val connection = URL(url.trim())
            .openConnection() as HttpURLConnection

        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.requestMethod = "GET"
            connection.setRequestProperty(
                "User-Agent",
                "ClashPlatform/1.0"
            )

            val responseCode = connection.responseCode

            if (responseCode !in 200..299) {
                throw IllegalStateException(
                    "下载失败 (HTTP $responseCode)"
                )
            }

            val content = connection.inputStream
                .bufferedReader()
                .use { it.readText() }

            if (content.isBlank()) {
                throw IllegalStateException("下载的配置内容为空")
            }

            val safeName = safeFileName(name)
                .ifBlank { "remote_${System.currentTimeMillis()}" }

            val target = File(
                resolveProfilesDir(),
                "$safeName.yaml"
            )

            target.writeText(content)

            return toProfileInfo(target)
        } finally {
            connection.disconnect()
        }
    }

    actual fun activateProfile(filePath: String) {
        val source = File(filePath)
        val target = File(resolveCoreCfgDir(), "config.yaml")

        if (!source.exists() || !source.isFile) {
            return
        }

        if (source.canonicalPath != target.canonicalPath) {
            source.copyTo(target, overwrite = true)
        }
    }

    actual fun deleteProfile(filePath: String) {
        File(filePath).delete()
    }

    actual fun deleteActiveConfig() {
        File(resolveCoreCfgDir(), "config.yaml").delete()
    }

    actual fun readText(filePath: String): String {
        val file = File(filePath)

        return if (file.exists() && file.isFile) {
            file.readText()
        } else {
            ""
        }
    }

    /**
     * 读取当前生效的 corecfg/config.yaml。
     */
    actual fun readActiveConfig(): String {
        val activeConfig = File(resolveCoreCfgDir(), "config.yaml")

        return if (activeConfig.exists() && activeConfig.isFile) {
            activeConfig.readText()
        } else {
            ""
        }
    }

    actual fun readProxySelections(): String {
        val file = File(resolveCoreCfgDir(), "proxy-selection.json")

        return if (file.exists() && file.isFile) {
            file.readText()
        } else {
            ""
        }
    }

    actual fun writeProxySelections(content: String) {
        val file = File(resolveCoreCfgDir(), "proxy-selection.json")

        file.parentFile?.mkdirs()
        file.writeText(content)
    }

    actual fun writeText(
        filePath: String,
        content: String
    ) {
        val file = File(filePath)

        file.parentFile?.mkdirs()
        file.writeText(content)
    }

    actual fun updateProfile(
        oldPath: String,
        newName: String,
        replacementPath: String?
    ): ProfileFileInfo {
        val oldFile = File(oldPath)

        val cleanName = safeFileName(newName)
        val targetFile = File(
            resolveProfilesDir(),
            "$cleanName.yaml"
        )

        val replacement = replacementPath
            ?.takeIf { it.isNotBlank() }
            ?.let(::File)

        if (replacement != null && replacement.exists()) {
            replacement.copyTo(
                targetFile,
                overwrite = true
            )
        } else if (oldFile.exists()) {
            if (oldFile.canonicalPath != targetFile.canonicalPath) {
                oldFile.copyTo(
                    targetFile,
                    overwrite = true
                )
            }
        } else {
            throw IllegalStateException("原配置文件不存在")
        }

        if (
            oldFile.exists() &&
            oldFile.canonicalPath != targetFile.canonicalPath
        ) {
            oldFile.delete()
        }

        return toProfileInfo(targetFile)
    }
}