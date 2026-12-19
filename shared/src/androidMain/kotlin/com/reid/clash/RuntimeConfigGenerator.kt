package com.reid.clash

import java.io.File

class RuntimeConfigGenerator(
    private val coreDir: File
) {
    val runtimeFile: File
        get() = File(coreDir, "runtime.generated.yaml")

    fun generate(
        sourceConfig: File,
        externalController: String = "127.0.0.1:9090",
        mixedPort: Int = 7890,
        mode: String = "rule"
    ): File {
        require(sourceConfig.exists() && sourceConfig.isFile) {
            "源配置文件不存在：${sourceConfig.absolutePath}"
        }

        if (!coreDir.exists()) {
            coreDir.mkdirs()
        }

        sourceConfig.copyTo(
            target = runtimeFile,
            overwrite = true
        )

        var content = runtimeFile.readText(Charsets.UTF_8)

        content = replaceTopLevelValue(
            content,
            "external-controller",
            externalController
        )

        content = replaceTopLevelValue(
            content,
            "mixed-port",
            mixedPort.toString()
        )

        content = replaceTopLevelValue(
            content,
            "mode",
            mode
        )

        runtimeFile.writeText(
            content,
            Charsets.UTF_8
        )

        return runtimeFile
    }

    private fun replaceTopLevelValue(
        yaml: String,
        key: String,
        value: String
    ): String {
        val pattern = Regex(
            "^$key\\s*:.*$",
            setOf(
                RegexOption.MULTILINE,
                RegexOption.IGNORE_CASE
            )
        )

        val replacement = "$key: $value"

        return if (pattern.containsMatchIn(yaml)) {
            pattern.replace(yaml, replacement)
        } else {
            "$replacement\n$yaml"
        }
    }
}