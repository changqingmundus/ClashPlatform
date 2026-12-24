
package com.reid.clash.core

import com.reid.clash.main.pages.ActiveConnectionInfo
import com.reid.clash.main.pages.ExternalReferenceInfo
import com.reid.clash.main.pages.OverviewCardsRuntimeInfo
import com.reid.clash.main.pages.PersistentTrafficStats
import com.reid.clash.main.pages.RealtimeTrafficSpeeds
import com.reid.clash.main.pages.RuntimeEndpointConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.math.max

private fun formatMacRate(bytesPerSec: Long): String {
    val safe = bytesPerSec.coerceAtLeast(0L)

    if (safe < 1024L) return "$safe Bytes/s"

    val kib = safe / 1024.0
    if (kib < 1024.0) return String.format("%.2f KiB/s", kib)

    val mib = kib / 1024.0
    if (mib < 1024.0) return String.format("%.2f MiB/s", mib)

    val gib = mib / 1024.0
    return String.format("%.2f GiB/s", gib)
}

class MacOSMihomoController(
    private val defaultProxyServer: String = "127.0.0.1:7890",
    private val defaultControllerAddress: String = "127.0.0.1:9090"
) {
    private val coreDir: File = findCoreDirectory()

    private val coreExe = File(coreDir, "mihomo")
    private val configFile = File(coreDir, "config.yaml")
    private val runtimeConfigFile = File(coreDir, "runtime.generated.yaml")
    private val logFile = File(coreDir, "mihomo.log")

    private var process: Process? = null

    @Volatile
    private var runtimeMixedPortOverride: Int? = null

    private val httpClient: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(2))
        .build()

    @Volatile
    var currentMode: String = "规则"
        private set

    @Volatile
    var endpointConfig: RuntimeEndpointConfig = RuntimeEndpointConfig()
        private set

    @Volatile
    var activeListenAddress: String = defaultProxyServer
        private set

    @Volatile
    var activeControllerAddress: String = defaultControllerAddress
        private set

    private data class ConnBytes(
        val upload: Long,
        val download: Long
    )

    private val prevConnMap = HashMap<String, ConnBytes>()

    private var prevGlobalUploadTotal: Long = -1L
    private var prevGlobalDownloadTotal: Long = -1L
    private var lastSampleTimeMs: Long = 0L

    init {
        syncEffectiveAddressesFromConfig()
    }

    companion object {
        private fun findCoreDirectory(): File {
            val workingDir = File(System.getProperty("user.dir")).canonicalFile

            val candidates = listOf(
                File(workingDir, "corecfg"),
                File(workingDir, "../corecfg"),
                File(workingDir, "../../corecfg"),
                File(workingDir, "desktopApp/corecfg")
            ).map { it.canonicalFile }

            return candidates.firstOrNull {
                File(it, "mihomo").isFile
            } ?: candidates.first()
        }

        private val mixedPortRegex =
            Regex("""(?m)^\s*mixed-port\s*:\s*(\d+)""")

        private val portRegex =
            Regex("""(?m)^\s*(?:mixed-port|port|socks-port)\s*:\s*(\d+)""")

        private val extCtrlRegex =
            Regex("""(?m)^\s*external-controller\s*:\s*['"]?([^\s'"#]+)['"]?""")

        private val secretRegex =
            Regex("""(?m)^\s*secret\s*:\s*['"]?([^\r\n'"#]+)['"]?""")

        private val dnsListenRegex =
            Regex("""(?m)^\s*listen\s*:\s*['"]?([^\s'"#]+)['"]?""")

        private fun mapUiModeToApiMode(uiMode: String): String {
            return when (uiMode.trim()) {
                "直连" -> "direct"
                "全局" -> "global"
                "脚本" -> "script"
                else -> "rule"
            }
        }

        private fun allocateFreePort(): Int = ServerSocket(0).use { it.localPort }
    }

    fun isRunning(): Boolean {
        return process?.isAlive == true
    }

    /**
     * 解析当前生效的代理端口、外部控制端口。
     */
    fun syncEffectiveAddressesFromConfig(): OverviewCardsRuntimeInfo {
        val rawText = if (configFile.isFile) {
            runCatching {
                configFile.readText(StandardCharsets.UTF_8)
            }.getOrDefault("")
        } else {
            ""
        }

        val cfgProxyPort =
            mixedPortRegex.find(rawText)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: portRegex.find(rawText)?.groupValues?.getOrNull(1)?.toIntOrNull()

        val cfgExtCtrl =
            extCtrlRegex.find(rawText)?.groupValues?.getOrNull(1)?.trim()

        val cfgSecret =
            secretRegex.find(rawText)?.groupValues?.getOrNull(1)?.trim().orEmpty()

        val cfgDnsListen =
            dnsListenRegex.find(rawText)?.groupValues?.getOrNull(1)?.trim()

        // macOS runtime always owns the effective mixed-port. Do not reuse the
        // static config port (usually 7890), otherwise the UI and system proxy
        // can point to a port Mihomo is not actually listening on.
        val effectiveHttpPort = runtimeMixedPortOverride
            ?: endpointConfig.httpSocksPort?.takeIf { it > 0 }
            ?: allocateFreePort().also { runtimeMixedPortOverride = it }

        val httpHost = endpointConfig.httpSocksHost.ifBlank {
            "127.0.0.1"
        }

        val httpSocksListen = "$httpHost:$effectiveHttpPort"

        val sysProxyListen =
            endpointConfig.systemProxyAddress?.takeIf {
                it.isNotBlank() && !it.endsWith(":7890")
            }
                ?: httpSocksListen

        val normalizedCfgCtrl = when {
            cfgExtCtrl.isNullOrBlank() -> null

            cfgExtCtrl.startsWith(":") ->
                "127.0.0.1$cfgExtCtrl"

            cfgExtCtrl.startsWith("0.0.0.0:") ->
                "127.0.0.1:${cfgExtCtrl.substringAfter(":")}"

            else -> cfgExtCtrl
        }

        val effectiveCtrlListen = when {
            endpointConfig.externalCtrlPort != null -> {
                val ctrlHost = endpointConfig.externalCtrlHost.ifBlank {
                    "127.0.0.1"
                }

                "$ctrlHost:${endpointConfig.externalCtrlPort}"
            }

            !endpointConfig.externalCtrlAddress.isNullOrBlank() ->
                endpointConfig.externalCtrlAddress!!

            !normalizedCfgCtrl.isNullOrBlank() ->
                normalizedCfgCtrl

            else ->
                defaultControllerAddress
        }

        val normalizedCfgDns = when {
            cfgDnsListen.isNullOrBlank() ->
                "127.0.0.1:1053"

            cfgDnsListen.startsWith(":") ->
                "127.0.0.1$cfgDnsListen"

            cfgDnsListen.startsWith("0.0.0.0:") ->
                "127.0.0.1:${cfgDnsListen.substringAfter(":")}"

            else ->
                cfgDnsListen
        }

        val effectiveDnsListen =
            endpointConfig.dnsListenAddress?.takeIf { it.isNotBlank() }
                ?: normalizedCfgDns

        val effectiveSecret =
            endpointConfig.externalCtrlSecret ?: cfgSecret

        activeListenAddress = sysProxyListen
        activeControllerAddress = effectiveCtrlListen

        return OverviewCardsRuntimeInfo(
            systemProxyListen = sysProxyListen,
            tunAddress = endpointConfig.tunAddress.ifBlank {
                "198.18.0.1/16"
            },
            tunAutoRoute = endpointConfig.tunAutoRoute,
            tunDnsHijack = endpointConfig.tunDnsHijack,
            tunStrictRoute = endpointConfig.tunStrictRoute,
            dnsListen = effectiveDnsListen,
            dnsIpv6 = endpointConfig.dnsIpv6,
            dnsFakeIp = endpointConfig.dnsFakeIp,
            dnsHosts = endpointConfig.dnsHosts,
            httpSocksListen = httpSocksListen,
            httpSocksAuthEnabled = endpointConfig.httpSocksAuthEnabled,
            externalCtrlListen = effectiveCtrlListen,
            externalCtrlSecretEnabled = effectiveSecret.isNotBlank()
        )
    }

    /**
     * 更新设置页的监听与端口配置。
     * 如果内核正在运行，则自动重启应用新配置。
     */
    suspend fun updateEndpointConfig(
        newConfig: RuntimeEndpointConfig
    ): Result<OverviewCardsRuntimeInfo> = withContext(Dispatchers.IO) {
        endpointConfig = newConfig
        runtimeMixedPortOverride = null

        val runtimeInfo = syncEffectiveAddressesFromConfig()

        if (isRunning()) {
            stopCore()

            val startRes = startCore()

            if (startRes.isFailure) {
                return@withContext Result.failure(
                    startRes.exceptionOrNull()
                        ?: IllegalStateException("应用新端口配置重启内核失败")
                )
            }
        }

        Result.success(runtimeInfo)
    }

    fun resolveListenAddress(): String {
        return syncEffectiveAddressesFromConfig().systemProxyListen
    }

    private fun getControllerBaseUrl(): String {
        val addr = activeControllerAddress.trim()
            .removePrefix("http://")
            .removePrefix("https://")

        return "http://$addr"
    }

    private fun getEffectiveSecret(): String {
        if (!endpointConfig.externalCtrlSecret.isNullOrBlank()) {
            return endpointConfig.externalCtrlSecret!!
        }

        if (configFile.isFile) {
            val rawText = runCatching {
                configFile.readText(StandardCharsets.UTF_8)
            }.getOrDefault("")

            return secretRegex.find(rawText)
                ?.groupValues
                ?.getOrNull(1)
                ?.trim()
                .orEmpty()
        }

        return ""
    }

    /**
     * 生成运行时配置文件。
     */
    private fun prepareRuntimeConfig(): File {
        if (!configFile.isFile) {
            throw IllegalStateException(
                "Config file not found: ${configFile.absolutePath}"
            )
        }

        val rawText = configFile.readText(StandardCharsets.UTF_8)
        val lines = rawText.lines().toMutableList()

        val info = syncEffectiveAddressesFromConfig()

        val targetMixedPort = info.httpSocksListen.substringAfterLast(":")
            .toIntOrNull()
            ?: throw IllegalStateException("找不到有效的 Mihomo 监听端口")

        val targetExtCtrl = info.externalCtrlListen
        val apiMode = mapUiModeToApiMode(currentMode)

        val customSecret =
            endpointConfig.externalCtrlSecret?.takeIf { it.isNotBlank() }

        var replacedMixedPort = false
        var replacedExtCtrl = false
        var replacedMode = false
        var replacedSecret = false

        val updatedLines = lines.map { line ->
            when {
                mixedPortRegex.containsMatchIn(line) -> {
                    replacedMixedPort = true
                    line.replace(
                        mixedPortRegex,
                        "mixed-port: $targetMixedPort"
                    )
                }

                extCtrlRegex.containsMatchIn(line) -> {
                    replacedExtCtrl = true
                    line.replace(
                        extCtrlRegex,
                        "external-controller: $targetExtCtrl"
                    )
                }

                Regex("""(?m)^\s*mode\s*:""").containsMatchIn(line) -> {
                    replacedMode = true
                    line.replace(
                        Regex("""(?m)^\s*mode\s*:\s*.*$"""),
                        "mode: $apiMode"
                    )
                }

                secretRegex.containsMatchIn(line) && customSecret != null -> {
                    replacedSecret = true
                    line.replace(
                        Regex("""(?m)^\s*secret\s*:\s*.*$"""),
                        "secret: \"$customSecret\""
                    )
                }

                else -> line
            }
        }

        val prefixLines = buildList {
            if (!replacedMixedPort) {
                add("mixed-port: $targetMixedPort")
            }

            if (!replacedExtCtrl) {
                add("external-controller: $targetExtCtrl")
            }

            if (!replacedMode) {
                add("mode: $apiMode")
            }

            if (customSecret != null && !replacedSecret) {
                add("secret: \"$customSecret\"")
            }
        }

        val finalContent = if (prefixLines.isEmpty()) {
            updatedLines.joinToString("\n")
        } else {
            prefixLines.joinToString("\n") +
                "\n" +
                updatedLines.joinToString("\n")
        }

        runtimeConfigFile.writeText(
            finalContent,
            StandardCharsets.UTF_8
        )

        return runtimeConfigFile
    }

    private fun launchProcess(configToUse: File): Process {
        val args = listOf(
            coreExe.absolutePath,
            "-d",
            coreDir.absolutePath,
            "-f",
            configToUse.absolutePath
        )

        println(
            "[Mihomo] Starting command: ${args.joinToString(" ")}"
        )

        return ProcessBuilder(args)
            .directory(coreDir)
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.appendTo(logFile))
            .start()
    }

    /**
     * 启动 Mihomo。
     */
    suspend fun startCore(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (isRunning()) {
                syncEffectiveAddressesFromConfig()
                return@withContext Result.success(Unit)
            }

            if (!coreDir.isDirectory) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Core directory not found: ${coreDir.absolutePath}"
                    )
                )
            }

            if (!coreExe.isFile) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Mihomo executable not found: ${coreExe.absolutePath}"
                    )
                )
            }

            if (!coreExe.canExecute() && !coreExe.setExecutable(true)) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "无法为 Mihomo 设置可执行权限: ${coreExe.absolutePath}"
                    )
                )
            }

            if (!configFile.isFile) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Config file not found: ${configFile.absolutePath}"
                    )
                )
            }

            if (!logFile.exists()) {
                logFile.createNewFile()
            }

            val activeConfig = prepareRuntimeConfig()

            var newProcess = launchProcess(activeConfig)

            delay(1000)

            if (!newProcess.isAlive && configFile.isFile) {
                val errTail = runCatching {
                    logFile.readText().takeLast(2000)
                }.getOrDefault("")

                if (errTail.contains(
                        "Parse config error",
                        ignoreCase = true
                    )
                ) {
                    println(
                        "[Mihomo] Runtime config parse warning, " +
                            "fallback to original config.yaml"
                    )

                    newProcess = launchProcess(configFile)
                    delay(1000)
                }
            }

            if (!newProcess.isAlive) {
                val exitCode = newProcess.exitValue()
                process = null

                val logContent = runCatching {
                    logFile.readText().takeLast(4000)
                }.getOrDefault("Unable to read Mihomo log")

                return@withContext Result.failure(
                    IllegalStateException(
                        "Mihomo exited during startup. " +
                            "Exit code: $exitCode\n$logContent"
                    )
                )
            }

            process = newProcess

            syncEffectiveAddressesFromConfig()

            prevConnMap.clear()
            prevGlobalUploadTotal = -1L
            prevGlobalDownloadTotal = -1L
            lastSampleTimeMs = System.currentTimeMillis()

            println(
                "[Mihomo] Core started, proxy=$activeListenAddress, " +
                    "controller=$activeControllerAddress"
            )

            Result.success(Unit)
        } catch (e: Exception) {
            process = null
            e.printStackTrace()
            Result.failure(e)
        }
    }

    /**
     * 停止 Mihomo。
     */
    suspend fun stopCore(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val currentProcess = process

            if (currentProcess != null && currentProcess.isAlive) {
                currentProcess.destroy()

                val stopped = currentProcess.waitFor(
                    2,
                    TimeUnit.SECONDS
                )

                if (!stopped) {
                    currentProcess.destroyForcibly()
                    currentProcess.waitFor(2, TimeUnit.SECONDS)
                }
            }

            process = null

            prevConnMap.clear()
            prevGlobalUploadTotal = -1L
            prevGlobalDownloadTotal = -1L
            lastSampleTimeMs = 0L

            println("[Mihomo] Core stopped")

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 设置 macOS 系统代理。
     */
    suspend fun setSystemProxy(
        enabled: Boolean,
        listenAddress: String? = null
    ): Result<String> {
        val info = syncEffectiveAddressesFromConfig()

        val targetServer = if (enabled) {
            (listenAddress ?: info.systemProxyListen)
                .ifBlank { activeListenAddress }
        } else {
            info.systemProxyListen.ifBlank { activeListenAddress }
        }

        val res = MacOSSystemProxy.setEnabled(
            enabled = enabled,
            proxyServer = targetServer
        )

        return if (res.isSuccess) {
            Result.success(targetServer)
        } else {
            Result.failure(
                res.exceptionOrNull()
                    ?: IllegalStateException("设置系统代理失败")
            )
        }
    }

    private fun newAuthorizedRequestBuilder(
        urlStr: String
    ): HttpRequest.Builder {
        val builder = HttpRequest.newBuilder()
            .uri(URI.create(urlStr))
            .timeout(Duration.ofSeconds(2))
            .header("Accept", "application/json")

        val secret = getEffectiveSecret()

        if (secret.isNotBlank()) {
            builder.header(
                "Authorization",
                "Bearer $secret"
            )
        }

        return builder
    }

    /**
     * 发送 PATCH JSON 请求。
     */
    private fun sendPatchJson(
        urlStr: String,
        jsonBody: String
    ): Pair<Int, String> {
        val request = newAuthorizedRequestBuilder(urlStr)
            .header(
                "Content-Type",
                "application/json; charset=utf-8"
            )
            .method(
                "PATCH",
                HttpRequest.BodyPublishers.ofString(
                    jsonBody,
                    StandardCharsets.UTF_8
                )
            )
            .build()

        val response = httpClient.send(
            request,
            HttpResponse.BodyHandlers.ofString(
                StandardCharsets.UTF_8
            )
        )

        return response.statusCode() to response.body().orEmpty()
    }

    /**
     * 发送 PUT JSON 请求。
     */
    private fun sendPutJson(
        urlStr: String,
        jsonBody: String
    ): Pair<Int, String> {
        val request = newAuthorizedRequestBuilder(urlStr)
            .header(
                "Content-Type",
                "application/json; charset=utf-8"
            )
            .PUT(
                HttpRequest.BodyPublishers.ofString(
                    jsonBody,
                    StandardCharsets.UTF_8
                )
            )
            .build()

        val response = httpClient.send(
            request,
            HttpResponse.BodyHandlers.ofString(
                StandardCharsets.UTF_8
            )
        )

        return response.statusCode() to response.body().orEmpty()
    }

    /**
     * 设置运行模式。
     */
    suspend fun setMode(
        mode: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            currentMode = mode

            if (!isRunning()) {
                return@withContext Result.success(Unit)
            }

            val url = "${getControllerBaseUrl()}/configs"

            val json =
                """{"mode":"${mapUiModeToApiMode(mode)}"}"""

            val (status, body) = sendPatchJson(url, json)

            if (status !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "设置运行模式失败：HTTP $status $body"
                    )
                )
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 开启或关闭 TUN。
     */
    suspend fun setTunEnabled(
        enabled: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!isRunning()) {
                return@withContext Result.success(Unit)
            }

            val url = "${getControllerBaseUrl()}/configs"
            val json = """{"tun":{"enable":$enabled}}"""

            val (status, body) = sendPatchJson(url, json)

            if (status !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "设置 TUN 失败：HTTP $status $body"
                    )
                )
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 开启或关闭 DNS。
     */
    suspend fun setDnsEnabled(
        enabled: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!isRunning()) {
                return@withContext Result.success(Unit)
            }

            val url = "${getControllerBaseUrl()}/configs"
            val json = """{"dns":{"enable":$enabled}}"""

            val (status, body) = sendPatchJson(url, json)

            if (status !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "设置 DNS 失败：HTTP $status $body"
                    )
                )
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 开启或关闭 HTTP 与 Socks5。
     */
    suspend fun setHttpSocksEnabled(
        enabled: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!isRunning()) {
                return@withContext Result.success(Unit)
            }

            val url = "${getControllerBaseUrl()}/configs"

            val port = syncEffectiveAddressesFromConfig().httpSocksListen
                .substringAfterLast(":")
                .toIntOrNull()
                ?: return@withContext Result.failure(
                    IllegalStateException("找不到有效的 Mihomo 监听端口")
                )
            val json = """{"mixed-port":${if (enabled) port else 0}}"""

            val (status, body) = sendPatchJson(url, json)

            if (status !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "设置 HTTP 与 Socks5 失败：HTTP $status $body"
                    )
                )
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 开启或关闭外部控制。
     */
    suspend fun setExternalCtrlEnabled(
        enabled: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!isRunning()) {
                return@withContext Result.success(Unit)
            }

            val url = "${getControllerBaseUrl()}/configs"

            val json =
                """{"external-controller":"${if (enabled) activeControllerAddress else ""}"}"""

            val (status, body) = sendPatchJson(url, json)

            if (status !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "设置外部控制失败：HTTP $status $body"
                    )
                )
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 扫描 Mihomo 核心目录中的外部资源。
     */
    suspend fun scanExternalReferences(): List<ExternalReferenceInfo> =
        withContext(Dispatchers.IO) {
            val refs = mutableListOf<ExternalReferenceInfo>()

            if (!coreDir.isDirectory) {
                return@withContext refs
            }

            val geoFiles = listOf(
                "geoip.dat",
                "geosite.dat",
                "Country.mmdb",
                "ASN.mmdb"
            )

            for (fileName in geoFiles) {
                val file = File(coreDir, fileName)

                if (file.isFile) {
                    refs.add(
                        ExternalReferenceInfo(
                            name = fileName,
                            type = "本地数据文件",
                            detail = "${file.length() / 1024} KiB"
                        )
                    )
                }
            }

            refs
        }

    /**
     * 采样实时流量和活动连接。
     */
    suspend fun sampleRealTraffic(
        mode: String = currentMode
    ): TrafficSample = withContext(Dispatchers.IO) {
        val externalRefs = scanExternalReferences()

        if (!isRunning()) {
            prevConnMap.clear()
            prevGlobalUploadTotal = -1L
            prevGlobalDownloadTotal = -1L
            lastSampleTimeMs = 0L

            return@withContext TrafficSample(
                speeds = RealtimeTrafficSpeeds(),
                deltaStats = PersistentTrafficStats(),
                activeConnections = 0L,
                activeConnectionsList = emptyList(),
                externalRefsList = externalRefs
            )
        }

        val nowMs = System.currentTimeMillis()

        val elapsedSec = if (lastSampleTimeMs > 0L) {
            max(
                0.25,
                (nowMs - lastSampleTimeMs) / 1000.0
            )
        } else {
            1.0
        }

        lastSampleTimeMs = nowMs

        val urlStr =
            "${getControllerBaseUrl().trimEnd('/')}/connections"

        val jsonText = runCatching {
            val request = newAuthorizedRequestBuilder(urlStr)
                .GET()
                .build()

            val response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString(
                    StandardCharsets.UTF_8
                )
            )

            if (response.statusCode() in 200..299) {
                response.body().orEmpty()
            } else {
                ""
            }
        }.getOrDefault("")

        if (jsonText.isBlank()) {
            return@withContext TrafficSample(
                speeds = RealtimeTrafficSpeeds(),
                deltaStats = PersistentTrafficStats(),
                activeConnections = prevConnMap.size.toLong(),
                activeConnectionsList = emptyList(),
                externalRefsList = externalRefs
            )
        }

        val globalUploadTotal =
            extractTopLevelLong(jsonText, "uploadTotal")

        val globalDownloadTotal =
            extractTopLevelLong(jsonText, "downloadTotal")

        var globalUpDelta = 0L
        var globalDownDelta = 0L

        if (globalUploadTotal != null && globalUploadTotal >= 0L) {
            if (
                prevGlobalUploadTotal >= 0L &&
                globalUploadTotal >= prevGlobalUploadTotal
            ) {
                globalUpDelta =
                    globalUploadTotal - prevGlobalUploadTotal
            }

            prevGlobalUploadTotal = globalUploadTotal
        }

        if (globalDownloadTotal != null && globalDownloadTotal >= 0L) {
            if (
                prevGlobalDownloadTotal >= 0L &&
                globalDownloadTotal >= prevGlobalDownloadTotal
            ) {
                globalDownDelta =
                    globalDownloadTotal - prevGlobalDownloadTotal
            }

            prevGlobalDownloadTotal = globalDownloadTotal
        }

        val parsedConns = parseConnectionsJson(jsonText)

        val currentMap =
            HashMap<String, ConnBytes>(parsedConns.size)

        val activeInfoList =
            ArrayList<ActiveConnectionInfo>(parsedConns.size)

        var directUpDelta = 0L
        var directDownDelta = 0L
        var proxyUpDelta = 0L
        var proxyDownDelta = 0L
        var newConnCount = 0L

        for (item in parsedConns) {
            currentMap[item.id] = ConnBytes(
                item.upload,
                item.download
            )

            val prev = prevConnMap[item.id]

            if (prev == null) {
                newConnCount += 1L
            }

            val upInc = max(
                0L,
                item.upload - (prev?.upload ?: 0L)
            )

            val downInc = max(
                0L,
                item.download - (prev?.download ?: 0L)
            )

            val isDirect = isDirectChain(item.chains, mode)

            if (upInc > 0L || downInc > 0L) {
                if (isDirect) {
                    directUpDelta += upInc
                    directDownDelta += downInc
                } else {
                    proxyUpDelta += upInc
                    proxyDownDelta += downInc
                }
            }

            val chainDisplay = if (item.chains.isNotEmpty()) {
                item.chains.asReversed().joinToString(" -> ")
            } else if (isDirect) {
                "DIRECT"
            } else {
                mode
            }

            activeInfoList.add(
                ActiveConnectionInfo(
                    id = item.id,
                    hostOrTarget = item.hostOrTarget,
                    processName = item.processName,
                    chainSummary = chainDisplay,
                    uploadBytes = item.upload,
                    downloadBytes = item.download
                )
            )
        }

        val accountedUp = directUpDelta + proxyUpDelta
        val accountedDown = directDownDelta + proxyDownDelta

        val uncountedUp =
            max(0L, globalUpDelta - accountedUp)

        val uncountedDown =
            max(0L, globalDownDelta - accountedDown)

        if (uncountedUp > 0L || uncountedDown > 0L) {
            if (mode == "直连") {
                directUpDelta += uncountedUp
                directDownDelta += uncountedDown
            } else {
                proxyUpDelta += uncountedUp
                proxyDownDelta += uncountedDown
            }

            if (newConnCount == 0L) {
                newConnCount = 1L
            }
        }

        prevConnMap.clear()
        prevConnMap.putAll(currentMap)

        val dUpRate =
            (directUpDelta / elapsedSec).toLong()

        val dDownRate =
            (directDownDelta / elapsedSec).toLong()

        val pUpRate =
            (proxyUpDelta / elapsedSec).toLong()

        val pDownRate =
            (proxyDownDelta / elapsedSec).toLong()

        TrafficSample(
            speeds = RealtimeTrafficSpeeds(
                directUploadSpeed = formatMacRate(dUpRate),
                directDownloadSpeed = formatMacRate(dDownRate),
                proxyUploadSpeed = formatMacRate(pUpRate),
                proxyDownloadSpeed = formatMacRate(pDownRate)
            ),
            deltaStats = PersistentTrafficStats(
                connectedCount = 0L,
                forwardedCount = newConnCount,
                directUploadBytes = directUpDelta,
                directDownloadBytes = directDownDelta,
                proxyUploadBytes = proxyUpDelta,
                proxyDownloadBytes = proxyDownDelta
            ),
            activeConnections = parsedConns.size.toLong(),
            activeConnectionsList = activeInfoList,
            externalRefsList = externalRefs
        )
    }

    private fun extractTopLevelLong(
        json: String,
        key: String
    ): Long? {
        val arrIdx = json.indexOf("\"connections\"")

        val headerPart = if (arrIdx > 0) {
            json.substring(0, arrIdx)
        } else {
            json
        }

        return extractJsonLong(headerPart, key)
    }

    private fun extractJsonLong(
        json: String,
        key: String
    ): Long? {
        val regex = Regex(""""$key"\s*:\s*(\d+)""")

        return regex.find(json)
            ?.groupValues
            ?.getOrNull(1)
            ?.toLongOrNull()
    }

    private data class ParsedConnection(
        val id: String,
        val hostOrTarget: String,
        val processName: String,
        val chains: List<String>,
        val upload: Long,
        val download: Long
    )

    /**
     * 解析 connections 数组。
     *
     * 修复原先直接寻找第一个右中括号的问题：
     * connections 内部的 chains 等字段也可能包含数组。
     */
    private fun parseConnectionsJson(
        json: String
    ): List<ParsedConnection> {
        val connectionsStart = json.indexOf("\"connections\"")

        if (connectionsStart < 0) {
            return emptyList()
        }

        val arrayStart = json.indexOf('[', connectionsStart)

        if (arrayStart < 0) {
            return emptyList()
        }

        var depth = 0
        var inString = false
        var escape = false
        var arrayEnd = -1

        for (i in arrayStart until json.length) {
            val char = json[i]

            if (escape) {
                escape = false
                continue
            }

            if (char == '\\' && inString) {
                escape = true
                continue
            }

            if (char == '"') {
                inString = !inString
                continue
            }

            if (!inString) {
                when (char) {
                    '[' -> depth++

                    ']' -> {
                        depth--

                        if (depth == 0) {
                            arrayEnd = i
                            break
                        }
                    }
                }
            }
        }

        if (arrayEnd < 0) {
            return emptyList()
        }

        val arrayContent =
            json.substring(arrayStart + 1, arrayEnd)

        if (arrayContent.isBlank()) {
            return emptyList()
        }

        return splitJsonObjects(arrayContent)
            .mapNotNull { parseConnectionObject(it) }
    }

    /**
     * 将 JSON 数组中的对象拆分出来。
     */
    private fun splitJsonObjects(
        input: String
    ): List<String> {
        val result = mutableListOf<String>()

        var depth = 0
        var inString = false
        var escape = false
        var start = -1

        input.forEachIndexed { index, char ->
            if (escape) {
                escape = false
                return@forEachIndexed
            }

            if (char == '\\' && inString) {
                escape = true
                return@forEachIndexed
            }

            if (char == '"') {
                inString = !inString
                return@forEachIndexed
            }

            if (!inString) {
                when (char) {
                    '{' -> {
                        if (depth == 0) {
                            start = index
                        }

                        depth++
                    }

                    '}' -> {
                        depth--

                        if (depth == 0 && start >= 0) {
                            result.add(
                                input.substring(start, index + 1)
                            )

                            start = -1
                        }
                    }
                }
            }
        }

        return result
    }

    /**
     * 解析单个连接对象。
     */
    private fun parseConnectionObject(
        obj: String
    ): ParsedConnection? {
        val id = extractJsonString(obj, "id")
            ?: return null

        val metadataStart = obj.indexOf("\"metadata\"")

        val metadata = if (metadataStart >= 0) {
            obj.substring(metadataStart)
        } else {
            obj
        }

        val host =
            extractJsonString(metadata, "host") ?: ""

        val destinationIP =
            extractJsonString(metadata, "destinationIP") ?: ""

        val destinationPort =
            extractJsonString(metadata, "destinationPort") ?: ""

        val process =
            extractJsonString(metadata, "process") ?: "Unknown"

        val hostOrTarget = when {
            host.isNotBlank() ->
                host

            destinationIP.isNotBlank() &&
                destinationPort.isNotBlank() ->
                "$destinationIP:$destinationPort"

            destinationIP.isNotBlank() ->
                destinationIP

            else ->
                "Unknown"
        }

        val chains = extractJsonStringArray(obj, "chains")

        val upload =
            extractJsonLong(obj, "upload") ?: 0L

        val download =
            extractJsonLong(obj, "download") ?: 0L

        return ParsedConnection(
            id = id,
            hostOrTarget = hostOrTarget,
            processName = process,
            chains = chains,
            upload = upload,
            download = download
        )
    }

    private fun extractJsonString(
        json: String,
        key: String
    ): String? {
        val regex =
            Regex(""""$key"\s*:\s*"((?:\\.|[^"\\])*)"""")

        return regex.find(json)
            ?.groupValues
            ?.getOrNull(1)
            ?.replace("\\\"", "\"")
            ?.replace("\\\\", "\\")
    }

    private fun extractJsonStringArray(
        json: String,
        key: String
    ): List<String> {
        val regex =
            Regex(""""$key"\s*:\s*\[([^\]]*)\]""")

        val content = regex.find(json)
            ?.groupValues
            ?.getOrNull(1)
            ?: return emptyList()

        return Regex(""""((?:\\.|[^"\\])*)"""")
            .findAll(content)
            .map { it.groupValues[1] }
            .toList()
    }

    private fun isDirectChain(
        chains: List<String>,
        mode: String
    ): Boolean {
        if (chains.isEmpty()) {
            return mode == "直连"
        }

        return chains.any {
            it.equals("DIRECT", ignoreCase = true)
        }
    }
}
