package com.reid.clash.platform

import com.reid.clash.AndroidPlatformContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

actual object ProfileFileManager {

    private fun coreDir(): File {
        return File(
            AndroidPlatformContext.requireContext().filesDir,
            "corecfg"
        ).apply {
            if (!exists()) mkdirs()
        }
    }

    private fun profilesDir(): File {
        return File(coreDir(), "profiles").apply {
            if (!exists()) mkdirs()
        }
    }

    private fun configFile(): File {
        return File(coreDir(), "config.yaml")
    }

    private fun proxySelectionsFile(): File {
        return File(coreDir(), "proxy-selection.json")
    }

    private fun validateYaml(file: File) {
        require(
            file.extension.equals("yaml", true) ||
                    file.extension.equals("yml", true)
        ) {
            "Only YAML configuration files are supported."
        }
    }

    private fun safeName(name: String): String {
        var cleaned = name
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim()

        if (cleaned.isBlank()) {
            cleaned = "profile.yaml"
        }

        if (
            !cleaned.endsWith(".yaml", ignoreCase = true) &&
            !cleaned.endsWith(".yml", ignoreCase = true)
        ) {
            cleaned += ".yaml"
        }

        return cleaned
    }

    private fun uniqueFile(directory: File, name: String): File {
        val safe = safeName(name)
        val extension = safe.substringAfterLast('.', "")
        val baseName = if (extension.isNotEmpty()) {
            safe.removeSuffix(".$extension")
        } else {
            safe
        }

        var candidate = File(directory, safe)
        var index = 1

        while (candidate.exists()) {
            val nextName = if (extension.isNotEmpty()) {
                "${baseName}_$index.$extension"
            } else {
                "${baseName}_$index"
            }

            candidate = File(directory, nextName)
            index++
        }

        return candidate
    }

    private fun profileInfo(file: File): ProfileFileInfo {
        return ProfileFileInfo(
            name = file.name,
            filePath = file.absolutePath,
            lastModified = file.lastModified()
        )
    }

    actual fun listProfiles(): List<ProfileFileInfo> {
        return profilesDir()
            .listFiles()
            ?.filter {
                it.isFile &&
                        (
                                it.extension.equals("yaml", true) ||
                                        it.extension.equals("yml", true)
                                )
            }
            ?.sortedByDescending { it.lastModified() }
            ?.map { profileInfo(it) }
            ?: emptyList()
    }

    actual fun importLocal(sourcePath: String): ProfileFileInfo {
        val source = File(sourcePath)

        require(source.exists() && source.isFile) {
            "Source file does not exist."
        }

        validateYaml(source)

        val destination = uniqueFile(
            profilesDir(),
            source.name
        )

        source.copyTo(
            target = destination,
            overwrite = false
        )

        return profileInfo(destination)
    }

    actual suspend fun downloadRemote(
        name: String,
        url: String
    ): ProfileFileInfo = withContext(Dispatchers.IO) {
        require(
            url.startsWith("http://", ignoreCase = true) ||
                    url.startsWith("https://", ignoreCase = true)
        ) {
            "Only HTTP and HTTPS URLs are supported."
        }

        val destination = uniqueFile(
            profilesDir(),
            safeName(name)
        )

        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            requestMethod = "GET"
            instanceFollowRedirects = true
            useCaches = false
            setRequestProperty(
                "User-Agent",
                "ClashPlatform/1.0"
            )
            setRequestProperty(
                "Accept",
                "application/yaml,text/yaml,text/plain,*/*"
            )
        }

        try {
            connection.connect()

            val status = connection.responseCode

            if (status !in 200..299) {
                val errorText = connection.errorStream
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    .orEmpty()

                throw IllegalStateException(
                    "Download failed: HTTP $status $errorText"
                )
            }

            connection.inputStream.use { input ->
                destination.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            validateYaml(destination)
            profileInfo(destination)
        } catch (error: Throwable) {
            destination.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    actual fun activateProfile(filePath: String) {
        val source = File(filePath)

        require(source.exists() && source.isFile) {
            "Profile file does not exist."
        }

        validateYaml(source)

        source.copyTo(
            target = configFile(),
            overwrite = true
        )
    }

    actual fun deleteProfile(filePath: String) {
        val file = File(filePath)

        if (file.exists() && file.isFile) {
            file.delete()
        }
    }

    actual fun deleteActiveConfig() {
        configFile().let { file ->
            if (file.exists()) {
                file.delete()
            }
        }
    }

    actual fun readText(filePath: String): String {
        val file = File(filePath)

        require(file.exists() && file.isFile) {
            "File does not exist: $filePath"
        }

        return file.readText(Charsets.UTF_8)
    }

    actual fun readActiveConfig(): String {
        val file = configFile()

        return if (file.exists()) {
            file.readText(Charsets.UTF_8)
        } else {
            ""
        }
    }

    actual fun readProxySelections(): String {
        val file = proxySelectionsFile()

        return if (file.exists()) {
            file.readText(Charsets.UTF_8)
        } else {
            ""
        }
    }

    actual fun writeProxySelections(content: String) {
        proxySelectionsFile().writeText(
            content,
            Charsets.UTF_8
        )
    }

    actual fun writeText(
        filePath: String,
        content: String
    ) {
        val file = File(filePath)

        file.parentFile?.let {
            if (!it.exists()) {
                it.mkdirs()
            }
        }

        file.writeText(
            content,
            Charsets.UTF_8
        )
    }

    actual fun updateProfile(
        oldPath: String,
        newName: String,
        replacementPath: String?
    ): ProfileFileInfo {

        val oldFile = File(oldPath)

        require(oldFile.exists() && oldFile.isFile) {
            "Original profile does not exist."
        }

        val destination = File(
            profilesDir(),
            safeName(newName)
        )

        require(
            !destination.exists() ||
                    destination.absolutePath == oldFile.absolutePath
        ) {
            "A profile with this name already exists."
        }

        if (replacementPath != null) {
            val replacement = File(replacementPath)

            require(replacement.exists() && replacement.isFile) {
                "Replacement file does not exist."
            }

            validateYaml(replacement)

            replacement.copyTo(
                target = destination,
                overwrite = true
            )

            if (oldFile.absolutePath != destination.absolutePath) {
                oldFile.delete()
            }
        } else {
            if (oldFile.absolutePath != destination.absolutePath) {
                require(oldFile.renameTo(destination)) {
                    "Failed to rename profile."
                }
            }
        }

        validateYaml(destination)

        return profileInfo(destination)
    }
}