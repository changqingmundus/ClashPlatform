package com.reid.clash

import java.io.File

class RuntimeConfigGenerator(
    private val coreDir: File
) {
    companion object {
        private const val HTTP_PORT = 7890
        private const val SOCKS_PORT = 7891
        private const val REDIR_PORT = 7892
        private const val MIXED_PORT = 7893
        private const val TPROXY_PORT = 7895
    }

    val runtimeFile: File
        get() = File(coreDir, "runtime.generated.yaml")

    fun generate(
        sourceConfig: File,
        tunFd: Int = -1,
        externalController: String = "127.0.0.1:9090",
        mixedPort: Int = MIXED_PORT,
        mode: String = "rule"
    ): File {
        require(tunFd >= -1) { "无效的 TUN fd：$tunFd" }
        require(sourceConfig.exists() && sourceConfig.isFile) {
            "源配置文件不存在：${sourceConfig.absolutePath}"
        }

        if (!coreDir.exists() && !coreDir.mkdirs()) {
            throw IllegalStateException("无法创建核心目录：${coreDir.absolutePath}")
        }

        sourceConfig.copyTo(target = runtimeFile, overwrite = true)

        var content = runtimeFile.readText(Charsets.UTF_8)

        content = replaceTopLevelValue(content, "external-controller", externalController)
        content = replaceTopLevelValue(content, "port", HTTP_PORT.toString())
        content = replaceTopLevelValue(content, "socks-port", SOCKS_PORT.toString())
        content = replaceTopLevelValue(content, "redir-port", "0")
        content = replaceTopLevelValue(content, "mixed-port", mixedPort.toString())
        content = replaceTopLevelValue(content, "tproxy-port", "0")
        content = replaceTopLevelValue(content, "mode", mode)
        content = replaceTopLevelValue(content, "find-process-mode", "off")

        // 关键：确保 dns 块存在、enable: true、nameserver 为国内 DNS
        content = ensureDnsConfig(content)
        content = ensureTunConfig(content, tunFd)

        runtimeFile.writeText(content, Charsets.UTF_8)
        return runtimeFile
    }

    /**
     * 确保 dns 块存在且 enable: true，并且 nameserver 使用国内
     * 可直连的 DNS（1.1.1.1 / 8.8.8.8 在国内网络会被墙，导致 DNS
     * 查询 ETIME 超时，最终表现为"找不到服务器 IP"）。
     *
     * 已有 dns 块：保留其他字段（fake-ip-filter、fallback 等），
     *              强制替换 nameserver 和 default-nameserver。
     * 无 dns 块：追加一个带国内 DNS 的最小配置。
     */
    private fun ensureDnsConfig(yaml: String): String {
        val dnsBlockPattern =
            Regex("(?ms)^dns:\\s*\\n((?:^[ \\t].*\\n?)*)")
        val match = dnsBlockPattern.find(yaml)

        return if (match != null) {
            var blockContent = match.groupValues[1]

            // 1. 强制 enable: true
            val enablePattern = Regex(
                "(?m)^[ \\t]+enable\\s*:.*$",
                RegexOption.IGNORE_CASE
            )
            blockContent = if (enablePattern.containsMatchIn(blockContent)) {
                enablePattern.replace(blockContent) { "  enable: true" }
            } else {
                "  enable: true\n$blockContent"
            }

            // 2. 强制替换 nameserver 为国内 DNS
            blockContent = replaceNestedList(
                blockContent,
                "nameserver",
                listOf("223.5.5.5", "119.29.29.29", "114.114.114.114")
            )

            // 3. 确保 default-nameserver 存在
            if (!Regex("(?m)^[ \\t]+default-nameserver\\s*:")
                    .containsMatchIn(blockContent)
            ) {
                blockContent =
                    "  default-nameserver:\n" +
                    "    - 223.5.5.5\n" +
                    "    - 119.29.29.29\n" +
                    blockContent
            }

            yaml.replaceRange(match.range, "dns:\n$blockContent")
        } else {
            val dnsBlock =
                "dns:\n" +
                "  enable: true\n" +
                "  default-nameserver:\n" +
                "    - 223.5.5.5\n" +
                "    - 119.29.29.29\n" +
                "  nameserver:\n" +
                "    - 223.5.5.5\n" +
                "    - 119.29.29.29\n" +
                "    - 114.114.114.114\n"
            "$dnsBlock$yaml"
        }
    }

    /**
     * 在给定的 YAML 块内替换指定 key 的列表内容。
     * 匹配 `key:` 后紧跟的所有 `- xxx` 项，整体替换为 newList。
     */
    private fun replaceNestedList(
        block: String,
        key: String,
        newList: List<String>
    ): String {
        val pattern = Regex(
            "(?m)^[ \\t]+$key\\s*:\\s*\\n" +
            "((?:^[ \\t]+-.*\\n?)+)"
        )
        val replacement = buildString {
            append("  $key:\n")
            newList.forEach { append("    - $it\n") }
        }.trimEnd()

        return if (pattern.containsMatchIn(block)) {
            pattern.replaceFirst(block, Regex.escapeReplacement("$replacement\n"))
        } else {
            "$block$replacement\n"
        }
    }

    private fun ensureTunConfig(
        yaml: String,
        tunFd: Int
    ): String {
        val tunBlock = buildString {
            appendLine("tun:")
            appendLine("  enable: true")
            appendLine("  stack: gvisor")
            if (tunFd >= 0) {
                appendLine("  file-descriptor: $tunFd")
            }
            appendLine("  auto-route: false")
            appendLine("  auto-detect-interface: false")
            appendLine("  strict-route: false")
            // 关键：劫持所有发往 :53 的 DNS 请求到 Mihomo 内部 DNS 模块
            appendLine("  dns-hijack:")
            appendLine("    - any:53")
            appendLine("    - tcp://any:53")
        }.trimEnd()

        val tunPattern =
            Regex("(?ms)^tun:\\s*\\n(?:^[ \\t].*\\n?)*")

        return if (tunPattern.containsMatchIn(yaml)) {
            tunPattern.replace(yaml, "$tunBlock\n")
        } else {
            "$tunBlock\n$yaml"
        }
    }

    private fun replaceTopLevelValue(
        yaml: String,
        key: String,
        value: String
    ): String {
        val pattern = Regex(
            pattern = "^$key\\s*:[^\\n]*\\n?(?:^[ \\t].*\\n?)*",
            options = setOf(
                RegexOption.MULTILINE,
                RegexOption.IGNORE_CASE
            )
        )

        val replacement = "$key: $value\n"

        return if (pattern.containsMatchIn(yaml)) {
            pattern.replaceFirst(yaml, Regex.escapeReplacement(replacement))
        } else {
            "$replacement$yaml"
        }
    }
}