package com.reid.clash

import java.io.File

class RuntimeConfigGenerator(
    private val coreDir: File
) {
    companion object {
        private const val MIHOMO_TUN_FD = 126

        private const val HTTP_PORT = 7890
        private const val SOCKS_PORT = 7891
        private const val REDIR_PORT = 7892
        private const val MIXED_PORT = 7893
        private const val TPROXY_PORT = 7895
    }

    val runtimeFile: File
        get() = File(
            coreDir,
            "runtime.generated.yaml"
        )

    fun generate(
        sourceConfig: File,
        externalController: String =
            "127.0.0.1:9090",
        mixedPort: Int = MIXED_PORT,
        mode: String = "rule"
    ): File {
        require(
            sourceConfig.exists() &&
                    sourceConfig.isFile
        ) {
            "源配置文件不存在：" +
                    sourceConfig.absolutePath
        }

        if (!coreDir.exists() &&
            !coreDir.mkdirs()
        ) {
            throw IllegalStateException(
                "无法创建核心目录：" +
                        coreDir.absolutePath
            )
        }

        sourceConfig.copyTo(
            target = runtimeFile,
            overwrite = true
        )

        var content =
            runtimeFile.readText(
                Charsets.UTF_8
            )

        content = replaceTopLevelValue(
            yaml = content,
            key = "external-controller",
            value = externalController
        )

        content = replaceTopLevelValue(
            yaml = content,
            key = "port",
            value = HTTP_PORT.toString()
        )

        content = replaceTopLevelValue(
            yaml = content,
            key = "socks-port",
            value = SOCKS_PORT.toString()
        )

        content = replaceTopLevelValue(
            yaml = content,
            key = "redir-port",
            value = "0"
        )

        content = replaceTopLevelValue(
            yaml = content,
            key = "mixed-port",
            value = mixedPort.toString()
        )

        content = replaceTopLevelValue(
            yaml = content,
            key = "tproxy-port",
            value = "0"
        )

        content = replaceTopLevelValue(
            yaml = content,
            key = "mode",
            value = mode
        )

        content = replaceTopLevelValue(
            yaml = content,
            key = "find-process-mode",
            value = "off"
        )

        content = ensureTunConfig(content)

        runtimeFile.writeText(
            content,
            Charsets.UTF_8
        )

        return runtimeFile
    }

    private fun ensureTunConfig(
        yaml: String
    ): String {
        val tunBlock =
            """
            tun:
              enable: true
              stack: gvisor
              file-descriptor: $MIHOMO_TUN_FD
              auto-route: false
              auto-detect-interface: false
              strict-route: false
            """.trimIndent()

        val tunPattern =
            Regex(
                pattern =
                    "(?ms)^tun:\\s*\\n" +
                            "(?:^[ \\t].*\\n?)*"
            )

        return if (
            tunPattern.containsMatchIn(yaml)
        ) {
            tunPattern.replace(
                yaml,
                "$tunBlock\n"
            )
        } else {
            "$tunBlock\n$yaml"
        }
    }

    private fun replaceTopLevelValue(
        yaml: String,
        key: String,
        value: String
    ): String {
        val pattern =
            Regex(
                pattern = "^$key\\s*:.*$",
                options = setOf(
                    RegexOption.MULTILINE,
                    RegexOption.IGNORE_CASE
                )
            )

        val replacement =
            "$key: $value"

        return if (
            pattern.containsMatchIn(yaml)
        ) {
            pattern.replace(
                yaml,
                replacement
            )
        } else {
            "$replacement\n$yaml"
        }
    }
}