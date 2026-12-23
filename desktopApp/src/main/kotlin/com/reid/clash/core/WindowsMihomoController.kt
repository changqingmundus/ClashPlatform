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
import java.net.BindException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.math.max

private fun formatRate(bytesPerSec: Long): String {
    val safe = bytesPerSec.coerceAtLeast(0L)
    if (safe < 1024L) return "$safe Bytes/s"
    val kib = safe / 1024.0
    if (kib < 1024.0) return String.format("%.2f KiB/s", kib)
    val mib = kib / 1024.0
    if (mib < 1024.0) return String.format("%.2f MiB/s", mib)
    val gib = mib / 1024.0
    return String.format("%.2f GiB/s", gib)
}

class WindowsMihomoController(
    private val defaultProxyServer: String = "127.0.0.1:7890",
    private val defaultControllerAddress: String = "127.0.0.1:9090"
) {
    private val coreDir: File = findCoreDirectory()

    private val coreExe = File(coreDir, "mihomo.exe")
    private val configFile = File(coreDir, "config.yaml")
    private val runtimeConfigFile = File(coreDir, "runtime.generated.yaml")
    private val logFile = File(coreDir, "mihomo.log")

    private var process: Process? = null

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

    @Volatile
    private var runtimeMixedPortOverride: Int? = null

    @Volatile
    private var runtimeExternalCtrlOverride: String? = null

    private data class ConnBytes(
        val upload: Long,
        val download: Long
    )

    private val prevConnMap = HashMap<String, ConnBytes>()

    private var prevGlobalUploadTotal: Long = -1L
    private var prevGlobalDownloadTotal: Long = -1L
    private var lastSampleTimeMs: Long = 0L
    private var hasBaseline: Boolean = false
    private var warmupFrames: Int = 0

    @Volatile
    private var cachedExternalRefs: List<ExternalReferenceInfo> = emptyList()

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
                File(it, "mihomo.exe").isFile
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

        private fun normalizeBindHost(host: String): String {
            val clean = host.trim()
            return when {
                clean.isBlank() -> "127.0.0.1"
                clean == "0.0.0.0" || clean == "::" || clean == "[::]" -> "127.0.0.1"
                else -> clean
            }
        }

        private fun isPortAvailable(host: String, port: Int): Boolean {
            if (port !in 1..65535) return false
            return try {
                ServerSocket().use { socket ->
                    socket.reuseAddress = true
                    val addr = InetAddress.getByName(normalizeBindHost(host))
                    socket.bind(InetSocketAddress(addr, port), 1)
                    true
                }
            } catch (_: BindException) {
                false
            } catch (_: Exception) {
                false
            }
        }

        private fun allocateFreePort(host: String = "127.0.0.1"): Int {
            return ServerSocket().use { socket ->
                socket.reuseAddress = true
                val addr = InetAddress.getByName(normalizeBindHost(host))
                socket.bind(InetSocketAddress(addr, 0), 1)
                socket.localPort
            }
        }

        private fun isBindConflictLog(logTail: String): Boolean {
            return logTail.contains("bind", ignoreCase = true) ||
                    logTail.contains("address already in use", ignoreCase = true) ||
                    logTail.contains("10048")
        }
    }

    private fun resetSamplingState() {
        prevConnMap.clear()
        prevGlobalUploadTotal = -1L
        prevGlobalDownloadTotal = -1L
        lastSampleTimeMs = 0L
        hasBaseline = false
        warmupFrames = 3
    }

    fun isRunning(): Boolean {
        return process?.isAlive == true
    }

    fun syncEffectiveAddressesFromConfig(): OverviewCardsRuntimeInfo {
        val rawText = if (configFile.isFile) {
            runCatching {
                configFile.readText(StandardCharsets.UTF_8)
            }.getOrDefault("")
        } else {
            ""
        }

        val cfgExtCtrl = extCtrlRegex.find(rawText)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()

        val cfgSecret = secretRegex.find(rawText)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()

        val cfgDnsListen = dnsListenRegex.find(rawText)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()

        val httpHost = normalizeBindHost(
            endpointConfig.httpSocksHost.ifBlank { "127.0.0.1" }
        )

        // 只改代理端口：优先用本次已分配的随机端口；首次则直接申请空闲端口，不走 7890
        val effectiveHttpPort = runtimeMixedPortOverride
            ?: allocateFreePort(httpHost).also { runtimeMixedPortOverride = it }

        val httpSocksListen = "$httpHost:$effectiveHttpPort"

        val sysProxyListen = endpointConfig.systemProxyAddress
            ?.takeIf { it.isNotBlank() && !it.endsWith(":7890") }
            ?: httpSocksListen

        // 外部控制端口保留原逻辑（配置 / endpointConfig / 默认 9090），不改掉你的控制入口
        val normalizedCfgCtrl = when {
            cfgExtCtrl.isNullOrBlank() -> null
            cfgExtCtrl.startsWith(":") -> "127.0.0.1$cfgExtCtrl"
            cfgExtCtrl.startsWith("0.0.0.0:") ->
                "127.0.0.1:${cfgExtCtrl.substringAfter(":")}"

            else -> cfgExtCtrl
        }

        val effectiveCtrlListen = when {
            endpointConfig.externalCtrlPort != null -> {
                val ctrlHost = endpointConfig.externalCtrlHost.ifBlank { "127.0.0.1" }
                "$ctrlHost:${endpointConfig.externalCtrlPort}"
            }

            !endpointConfig.externalCtrlAddress.isNullOrBlank() ->
                endpointConfig.externalCtrlAddress!!

            !normalizedCfgCtrl.isNullOrBlank() ->
                normalizedCfgCtrl

            else -> defaultControllerAddress
        }

        val normalizedCfgDns = when {
            cfgDnsListen.isNullOrBlank() -> "127.0.0.1:1053"
            cfgDnsListen.startsWith(":") -> "127.0.0.1$cfgDnsListen"
            cfgDnsListen.startsWith("0.0.0.0:") ->
                "127.0.0.1:${cfgDnsListen.substringAfter(":")}"

            else -> cfgDnsListen
        }

        val effectiveDnsListen = endpointConfig.dnsListenAddress
            ?.takeIf { it.isNotBlank() }
            ?: normalizedCfgDns

        val effectiveSecret = endpointConfig.externalCtrlSecret ?: cfgSecret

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

    suspend fun updateEndpointConfig(
        newConfig: RuntimeEndpointConfig
    ): Result<OverviewCardsRuntimeInfo> =
        withContext(Dispatchers.IO) {
            endpointConfig = newConfig
            runtimeMixedPortOverride = null
            runtimeExternalCtrlOverride = null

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

            Result.success(syncEffectiveAddressesFromConfig())
        }

    fun resolveListenAddress(): String {
        return syncEffectiveAddressesFromConfig().systemProxyListen
    }

    private fun getControllerBaseUrl(): String {
        val addr = activeControllerAddress
            .trim()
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

    private fun prepareRuntimeConfig(): File {
        val info = syncEffectiveAddressesFromConfig()

        val rawText = if (configFile.isFile) {
            runCatching {
                configFile.readText(StandardCharsets.UTF_8)
            }.getOrDefault("")
        } else {
            ""
        }

        val httpHost = endpointConfig.httpSocksHost.ifBlank { "127.0.0.1" }
        val preferredMixedPort = runtimeMixedPortOverride
            ?: endpointConfig.httpSocksPort
            ?: info.httpSocksListen.substringAfter(":", "7890").toIntOrNull()
            ?: 7890

        val resolvedMixedPort = if (isPortAvailable(httpHost, preferredMixedPort)) {
            preferredMixedPort
        } else {
            allocateFreePort(httpHost).also {
                println("[Mihomo] mixed-port $preferredMixedPort in use, allocated $it")
            }
        }

        val preferredCtrl = runtimeExternalCtrlOverride ?: info.externalCtrlListen
        val ctrlHost = preferredCtrl.substringBeforeLast(":", "127.0.0.1")
        val preferredCtrlPort = preferredCtrl.substringAfterLast(":", "9090").toIntOrNull() ?: 9090

        var resolvedCtrlPort = if (isPortAvailable(ctrlHost, preferredCtrlPort)) {
            preferredCtrlPort
        } else {
            allocateFreePort(ctrlHost).also {
                println("[Mihomo] external-controller port $preferredCtrlPort in use, allocated $it")
            }
        }

        if (
            normalizeBindHost(ctrlHost) == normalizeBindHost(httpHost) &&
            resolvedCtrlPort == resolvedMixedPort
        ) {
            resolvedCtrlPort = allocateFreePort(ctrlHost)
        }

        val targetMixedPort = resolvedMixedPort
        val targetExtCtrl = "$ctrlHost:$resolvedCtrlPort"

        runtimeMixedPortOverride = targetMixedPort
        runtimeExternalCtrlOverride = targetExtCtrl
        activeListenAddress = "$httpHost:$targetMixedPort"
        activeControllerAddress = targetExtCtrl

        val apiMode = mapUiModeToApiMode(currentMode)

        var replacedMixedPort = false
        var replacedExtCtrl = false
        var replacedMode = false
        var replacedSecret = false

        val customSecret = endpointConfig.externalCtrlSecret

        val updatedLines = rawText.lines().map { line ->
            val leadingSpace = line.takeWhile {
                it == ' ' || it == '\t'
            }

            val trimmed = line.trim()

            if (leadingSpace.isEmpty() && !trimmed.startsWith("#")) {
                when {
                    trimmed.startsWith("mixed-port:") -> {
                        replacedMixedPort = true
                        "mixed-port: $targetMixedPort"
                    }

                    trimmed.startsWith("external-controller:") -> {
                        replacedExtCtrl = true
                        "external-controller: $targetExtCtrl"
                    }

                    trimmed.startsWith("mode:") -> {
                        replacedMode = true
                        "mode: $apiMode"
                    }

                    customSecret != null && trimmed.startsWith("secret:") -> {
                        replacedSecret = true
                        "secret: \"$customSecret\""
                    }

                    else -> line
                }
            } else {
                line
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
            "-d", coreDir.absolutePath,
            "-f", configToUse.absolutePath
        )

        println("[Mihomo] Starting command: ${args.joinToString(" ")}")

        return ProcessBuilder(args)
            .directory(coreDir)
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.appendTo(logFile))
            .start()
    }

    private suspend fun waitForControllerReady(
        timeoutMs: Long = 3000L
    ): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val ok = runCatching {
                val urlStr = "${getControllerBaseUrl().trimEnd('/')}/version"
                val request = newAuthorizedRequestBuilder(urlStr)
                    .GET()
                    .build()
                val response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.discarding()
                )
                response.statusCode() in 200..299
            }.getOrDefault(false)

            if (ok) return true
            delay(150)
        }
        return false
    }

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

            var activeConfig = prepareRuntimeConfig()
            var newProcess = launchProcess(activeConfig)
            delay(500)

            if (!newProcess.isAlive && configFile.isFile) {
                val errTail = runCatching {
                    logFile.readText().takeLast(2000)
                }.getOrDefault("")

                if (errTail.contains("Parse config error", ignoreCase = true)) {
                    println(
                        "[Mihomo] Runtime config parse warning, " +
                                "fallback to original config.yaml"
                    )

                    newProcess = launchProcess(configFile)
                    delay(500)
                }
            }

            var attempts = 0
            while (!newProcess.isAlive && attempts < 2) {
                val errTail = runCatching {
                    logFile.readText().takeLast(2000)
                }.getOrDefault("")

                if (!isBindConflictLog(errTail)) {
                    break
                }

                attempts++
                println("[Mihomo] Bind conflict detected, reallocating free ports (attempt $attempts)")
                runtimeMixedPortOverride = null
                runtimeExternalCtrlOverride = null
                activeConfig = prepareRuntimeConfig()
                newProcess = launchProcess(activeConfig)
                delay(500)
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

            waitForControllerReady(3000L)

            syncEffectiveAddressesFromConfig()
            resetSamplingState()
            cachedExternalRefs = scanExternalReferences()

            println(
                "[Mihomo] Core started, " +
                        "proxy=$activeListenAddress, " +
                        "controller=$activeControllerAddress"
            )

            Result.success(Unit)
        } catch (e: Exception) {
            process = null
            e.printStackTrace()
            Result.failure(e)
        }
    }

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
            runtimeMixedPortOverride = null
            runtimeExternalCtrlOverride = null
            resetSamplingState()

            println("[Mihomo] Core stopped")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setSystemProxy(
        enabled: Boolean,
        listenAddress: String? = null
    ): Result<String> {
        val info = syncEffectiveAddressesFromConfig()

        val targetServer = if (enabled) {
            (listenAddress ?: activeListenAddress.takeIf { it.isNotBlank() } ?: info.systemProxyListen)
                .ifBlank { defaultProxyServer }
        } else {
            activeListenAddress.ifBlank { info.systemProxyListen }.ifBlank { defaultProxyServer }
        }

        val res = WindowsSystemProxy.setEnabled(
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
            .timeout(Duration.ofMillis(1200))
            .header("Accept", "application/json")

        val secret = getEffectiveSecret()

        if (secret.isNotBlank()) {
            builder.header("Authorization", "Bearer $secret")
        }

        return builder
    }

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
            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        )

        return response.statusCode() to response.body().orEmpty()
    }

    suspend fun setMode(mode: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            currentMode = mode

            if (!isRunning()) {
                return@withContext Result.success(Unit)
            }

            val apiMode = mapUiModeToApiMode(mode)
            val urlStr = "${getControllerBaseUrl().trimEnd('/')}/configs"
            val body = """{"mode":"$apiMode"}"""

            return@withContext try {
                val (code, respBody) = sendPatchJson(
                    urlStr,
                    body
                )

                if (code in 200..299) {
                    Result.success(Unit)
                } else {
                    Result.failure(
                        IllegalStateException(
                            "切换模式失败 (HTTP $code):$respBody"
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(
                        "无法连接控制接口 $urlStr:${e.message}",
                        e
                    )
                )
            }
        }

    suspend fun setTunEnabled(enabled: Boolean): Result<String> =
        withContext(Dispatchers.IO) {
            if (!isRunning()) {
                if (enabled) {
                    val startRes = startCore()
                    if (startRes.isFailure) {
                        return@withContext Result.failure(
                            startRes.exceptionOrNull()
                                ?: IllegalStateException("启动内核失败")
                        )
                    }
                } else {
                    return@withContext Result.success("TUN 已关闭")
                }
            }

            val urlStr = "${getControllerBaseUrl().trimEnd('/')}/configs"
            val body = """{"tun":{"enable":$enabled}}"""

            return@withContext try {
                val (code, respBody) = sendPatchJson(
                    urlStr,
                    body
                )

                if (code in 200..299) {
                    Result.success(
                        if (enabled) "TUN 已开启" else "TUN 已关闭"
                    )
                } else {
                    Result.failure(
                        IllegalStateException(
                            "TUN 设置失败 (HTTP $code):$respBody"
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(
                        "控制接口请求异常: ${e.message}",
                        e
                    )
                )
            }
        }

    suspend fun setDnsEnabled(enabled: Boolean): Result<String> =
        withContext(Dispatchers.IO) {
            if (!isRunning()) {
                if (enabled) {
                    val startRes = startCore()
                    if (startRes.isFailure) {
                        return@withContext Result.failure(
                            startRes.exceptionOrNull()
                                ?: IllegalStateException("启动内核失败")
                        )
                    }
                } else {
                    val info = syncEffectiveAddressesFromConfig()
                    return@withContext Result.success("DNS 服务器已关闭 (${info.dnsListen})")
                }
            }

            val info = syncEffectiveAddressesFromConfig()
            val urlStr = "${getControllerBaseUrl().trimEnd('/')}/configs"
            val body = """{"dns":{"enable":$enabled}}"""

            return@withContext try {
                val (code, respBody) = sendPatchJson(urlStr, body)
                if (code in 200..299) {
                    Result.success(
                        if (enabled) {
                            "DNS 服务器已监听在 ${info.dnsListen}"
                        } else {
                            "DNS 服务器已关闭"
                        }
                    )
                } else {
                    Result.failure(
                        IllegalStateException("DNS 设置失败 (HTTP $code):$respBody")
                    )
                }
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException("控制接口请求异常: ${e.message}", e)
                )
            }
        }

    suspend fun setHttpSocksEnabled(enabled: Boolean): Result<String> =
        withContext(Dispatchers.IO) {
            val info = syncEffectiveAddressesFromConfig()

            if (enabled && !isRunning()) {
                val startRes = startCore()

                if (startRes.isFailure) {
                    return@withContext Result.failure(
                        startRes.exceptionOrNull()
                            ?: IllegalStateException("启动 HTTP/Socks5 监听失败")
                    )
                }
            }

            val latestInfo = syncEffectiveAddressesFromConfig()
            Result.success(
                if (enabled) {
                    "HTTP 与 Socks5 已监听在 ${latestInfo.httpSocksListen}"
                } else {
                    "HTTP 与 Socks5 已关闭"
                }
            )
        }

    suspend fun setExternalCtrlEnabled(
        enabled: Boolean,
        openWebUi: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        syncEffectiveAddressesFromConfig()

        if (!enabled) {
            return@withContext Result.success("外部控制已关闭")
        }

        if (!isRunning()) {
            val startRes = startCore()

            if (startRes.isFailure) {
                return@withContext Result.failure(
                    startRes.exceptionOrNull()
                        ?: IllegalStateException("启动外部控制接口失败")
                )
            }
        }

        val info = syncEffectiveAddressesFromConfig()
        val baseUrl = getControllerBaseUrl().trimEnd('/')
        val secret = getEffectiveSecret()

        val host = activeControllerAddress.substringBefore(
            ":",
            "127.0.0.1"
        )

        val port = activeControllerAddress.substringAfter(
            ":",
            "9090"
        )

        val webDashboardUrl =
            endpointConfig.externalWebUiUrl?.takeIf {
                it.isNotBlank()
            } ?: buildString {
                append("$baseUrl/ui")

                if (secret.isNotBlank()) {
                    append("?hostname=$host&port=$port&secret=$secret")
                }
            }

        if (openWebUi) {
            runCatching {
                if (
                    Desktop.isDesktopSupported() &&
                    Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)
                ) {
                    Desktop.getDesktop().browse(
                        URI.create(webDashboardUrl)
                    )
                }
            }
        }

        Result.success(
            "外部控制已开启 (${info.externalCtrlListen})"
        )
    }

    fun scanExternalReferences(): List<ExternalReferenceInfo> {
        val refs = ArrayList<ExternalReferenceInfo>()

        if (configFile.isFile) {
            val lines = runCatching {
                configFile.readLines(StandardCharsets.UTF_8)
            }.getOrDefault(emptyList())

            var currentSection = ""
            var currentProviderName = ""
            var currentProviderType = ""
            var currentProviderDetail = ""

            fun flushProvider() {
                if (currentProviderName.isNotBlank()) {
                    refs.add(
                        ExternalReferenceInfo(
                            name = currentProviderName,
                            type = currentProviderType.ifBlank {
                                currentSection
                            },
                            detail = currentProviderDetail
                        )
                    )
                }

                currentProviderName = ""
                currentProviderType = ""
                currentProviderDetail = ""
            }

            for (rawLine in lines) {
                val trimmed = rawLine.trim()

                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue
                }

                if (
                    !rawLine.startsWith(" ") &&
                    !rawLine.startsWith("\t") &&
                    trimmed.endsWith(":")
                ) {
                    flushProvider()

                    val topKey = trimmed.removeSuffix(":").trim()

                    currentSection = when (topKey) {
                        "rule-providers" -> "Rule Provider"
                        "proxy-providers" -> "Proxy Provider"
                        "geox-url" -> "GeoX URL"
                        else -> ""
                    }

                    continue
                }

                if (
                    currentSection == "Rule Provider" ||
                    currentSection == "Proxy Provider"
                ) {
                    val indent = rawLine.indexOfFirst {
                        !it.isWhitespace()
                    }

                    if (indent in 1..4 && trimmed.endsWith(":")) {
                        flushProvider()

                        currentProviderName =
                            trimmed.removeSuffix(":").trim()
                    } else if (
                        currentProviderName.isNotBlank() &&
                        trimmed.contains(":")
                    ) {
                        val k = trimmed.substringBefore(":").trim()

                        val v = trimmed.substringAfter(":")
                            .trim()
                            .trim('"', '\'')

                        when (k) {
                            "type" -> {
                                currentProviderType =
                                    "$currentSection ($v)"
                            }

                            "url", "path" -> {
                                if (currentProviderDetail.isBlank()) {
                                    currentProviderDetail = v
                                }
                            }
                        }
                    }
                } else if (
                    currentSection == "GeoX URL" &&
                    trimmed.contains(":")
                ) {
                    val k = trimmed.substringBefore(":").trim()

                    val v = trimmed.substringAfter(":")
                        .trim()
                        .trim('"', '\'')

                    if (v.isNotBlank()) {
                        refs.add(
                            ExternalReferenceInfo(
                                name = k,
                                type = "Geo 数据库",
                                detail = v
                            )
                        )
                    }
                }
            }

            flushProvider()
        }

        val geoFiles = listOf(
            "Country.mmdb",
            "geoip.dat",
            "geosite.dat",
            "ASN.mmdb"
        )

        for (fileName in geoFiles) {
            val f = File(coreDir, fileName)

            if (f.isFile) {
                refs.add(
                    ExternalReferenceInfo(
                        name = fileName,
                        type = "本地数据文件",
                        detail = "${f.length() / 1024} KiB"
                    )
                )
            }
        }

        cachedExternalRefs = refs
        return refs
    }

    // ============================================================
    // 实时流量与连接统计
    // ============================================================

    private fun buildActiveConnectionList(
        parsedConns: List<ParsedConn>,
        mode: String
    ): List<ActiveConnectionInfo> {
        val activeInfoList = ArrayList<ActiveConnectionInfo>(parsedConns.size)

        for (item in parsedConns) {
            val isDirect = isDirectChain(item.chains, mode)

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

        return activeInfoList
    }

    private fun connKey(item: ParsedConn): String {
        return if (item.start.isNotBlank()) {
            "${item.id}|${item.start}"
        } else {
            item.id
        }
    }

    suspend fun sampleRealTraffic(
        mode: String = currentMode
    ): TrafficSample = withContext(Dispatchers.IO) {

        val externalRefs = cachedExternalRefs

        if (!isRunning()) {
            resetSamplingState()

            return@withContext TrafficSample(
                speeds = RealtimeTrafficSpeeds(),
                deltaStats = PersistentTrafficStats(),
                activeConnections = 0L,
                activeConnectionsList = emptyList(),
                externalRefsList = externalRefs
            )
        }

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

        val sampleTimeMs = System.currentTimeMillis()

        if (jsonText.isBlank()) {
            val lastConnectionCount = prevConnMap.size.toLong()
            resetSamplingState()

            return@withContext TrafficSample(
                speeds = RealtimeTrafficSpeeds(),
                deltaStats = PersistentTrafficStats(
                    connectedCount = lastConnectionCount
                ),
                activeConnections = lastConnectionCount,
                activeConnectionsList = emptyList(),
                externalRefsList = externalRefs
            )
        }

        val globalUploadTotal = extractTopLevelLong(
            jsonText,
            "uploadTotal"
        )

        val globalDownloadTotal = extractTopLevelLong(
            jsonText,
            "downloadTotal"
        )

        val parsedConns = parseConnectionsJson(jsonText)
        val activeInfoList = buildActiveConnectionList(parsedConns, mode)
        val actualConnectionCount = parsedConns.size.toLong()

        if (warmupFrames > 0) {
            prevConnMap.clear()
            for (item in parsedConns) {
                prevConnMap[connKey(item)] = ConnBytes(
                    item.upload,
                    item.download
                )
            }

            if (globalUploadTotal != null && globalUploadTotal >= 0L) {
                prevGlobalUploadTotal = globalUploadTotal
            }
            if (globalDownloadTotal != null && globalDownloadTotal >= 0L) {
                prevGlobalDownloadTotal = globalDownloadTotal
            }

            lastSampleTimeMs = sampleTimeMs
            hasBaseline = true
            warmupFrames -= 1

            return@withContext TrafficSample(
                speeds = RealtimeTrafficSpeeds(),
                deltaStats = PersistentTrafficStats(
                    connectedCount = actualConnectionCount,
                    forwardedCount = 0L
                ),
                activeConnections = actualConnectionCount,
                activeConnectionsList = activeInfoList,
                externalRefsList = externalRefs
            )
        }

        if (!hasBaseline) {
            prevConnMap.clear()
            for (item in parsedConns) {
                prevConnMap[connKey(item)] = ConnBytes(
                    item.upload,
                    item.download
                )
            }

            if (globalUploadTotal != null && globalUploadTotal >= 0L) {
                prevGlobalUploadTotal = globalUploadTotal
            }
            if (globalDownloadTotal != null && globalDownloadTotal >= 0L) {
                prevGlobalDownloadTotal = globalDownloadTotal
            }

            lastSampleTimeMs = sampleTimeMs
            hasBaseline = true

            return@withContext TrafficSample(
                speeds = RealtimeTrafficSpeeds(),
                deltaStats = PersistentTrafficStats(
                    connectedCount = actualConnectionCount,
                    forwardedCount = 0L
                ),
                activeConnections = actualConnectionCount,
                activeConnectionsList = activeInfoList,
                externalRefsList = externalRefs
            )
        }

        val elapsedSec = if (lastSampleTimeMs > 0L) {
            max(
                0.2,
                (sampleTimeMs - lastSampleTimeMs) / 1000.0
            )
        } else {
            1.0
        }

        lastSampleTimeMs = sampleTimeMs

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

        val currentMap = HashMap<String, ConnBytes>(parsedConns.size)

        var directUpActive = 0L
        var directDownActive = 0L
        var proxyUpActive = 0L
        var proxyDownActive = 0L
        var newConnCount = 0L

        for (item in parsedConns) {
            val key = connKey(item)
            currentMap[key] = ConnBytes(
                item.upload,
                item.download
            )

            val prev = prevConnMap[key]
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

            val isDirect = isDirectChain(
                item.chains,
                mode
            )

            if (upInc > 0L || downInc > 0L) {
                if (isDirect) {
                    directUpActive += upInc
                    directDownActive += downInc
                } else {
                    proxyUpActive += upInc
                    proxyDownActive += downInc
                }
            }
        }

        val accountedUp = directUpActive + proxyUpActive
        val accountedDown = directDownActive + proxyDownActive

        val uncountedUp = max(0L, globalUpDelta - accountedUp)
        val uncountedDown = max(0L, globalDownDelta - accountedDown)

        var directUpStats = directUpActive
        var directDownStats = directDownActive
        var proxyUpStats = proxyUpActive
        var proxyDownStats = proxyDownActive

        if (uncountedUp > 0L || uncountedDown > 0L) {
            if (mode == "直连") {
                directUpStats += uncountedUp
                directDownStats += uncountedDown
            } else {
                proxyUpStats += uncountedUp
                proxyDownStats += uncountedDown
            }
        }

        prevConnMap.clear()
        prevConnMap.putAll(currentMap)

        val dUpRate = (directUpActive / elapsedSec).toLong()
        val dDownRate = (directDownActive / elapsedSec).toLong()
        val pUpRate = (proxyUpActive / elapsedSec).toLong()
        val pDownRate = (proxyDownActive / elapsedSec).toLong()

        TrafficSample(
            speeds = RealtimeTrafficSpeeds(
                directUploadSpeed = formatRate(dUpRate),
                directDownloadSpeed = formatRate(dDownRate),
                proxyUploadSpeed = formatRate(pUpRate),
                proxyDownloadSpeed = formatRate(pDownRate)
            ),
            deltaStats = PersistentTrafficStats(
                connectedCount = actualConnectionCount,
                forwardedCount = newConnCount,
                directUploadBytes = directUpStats,
                directDownloadBytes = directDownStats,
                proxyUploadBytes = proxyUpStats,
                proxyDownloadBytes = proxyDownStats
            ),
            activeConnections = actualConnectionCount,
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

    private fun isDirectChain(
        chains: List<String>,
        mode: String
    ): Boolean {
        if (mode == "直连") return true

        if (chains.isEmpty()) {
            return mode == "直连"
        }

        val last = chains.lastOrNull()?.uppercase()

        if (last == "DIRECT" && chains.size == 1) {
            return true
        }

        if (
            chains.any {
                it.equals("DIRECT", ignoreCase = true)
            } &&
            chains.none {
                !it.equals("DIRECT", ignoreCase = true) &&
                        !it.startsWith("GLOBAL", ignoreCase = true) &&
                        it != "规则" &&
                        it != "全局" &&
                        it != "直连"
            }
        ) {
            return true
        }

        return false
    }

    private data class ParsedConn(
        val id: String,
        val start: String,
        val upload: Long,
        val download: Long,
        val chains: List<String>,
        val hostOrTarget: String,
        val processName: String
    )

    private fun parseConnectionsJson(
        json: String
    ): List<ParsedConn> {
        val result = ArrayList<ParsedConn>()

        val arrayStart = json.indexOf("\"connections\"")

        if (arrayStart < 0) {
            return result
        }

        val bracketStart = json.indexOf('[', arrayStart)

        if (bracketStart < 0) {
            return result
        }

        var depth = 1

        var objStart = -1
        var inString = false
        var escape = false

        for (i in (bracketStart + 1) until json.length) {
            val ch = json[i]

            if (escape) {
                escape = false
                continue
            }

            if (ch == '\\' && inString) {
                escape = true
                continue
            }

            if (ch == '"') {
                inString = !inString
                continue
            }

            if (inString) {
                continue
            }

            when (ch) {
                '{' -> {
                    if (depth == 1) {
                        objStart = i
                    }

                    depth++
                }

                '}' -> {
                    depth--

                    if (depth == 1 && objStart >= 0) {
                        val objStr = json.substring(
                            objStart,
                            i + 1
                        )

                        val id = extractJsonString(
                            objStr,
                            "id"
                        ) ?: "conn_$i"

                        val start = extractJsonString(
                            objStr,
                            "start"
                        ).orEmpty()

                        val up = extractJsonLong(
                            objStr,
                            "upload"
                        ) ?: 0L

                        val down = extractJsonLong(
                            objStr,
                            "download"
                        ) ?: 0L

                        val chains = extractJsonStringArray(
                            objStr,
                            "chains"
                        )

                        val host = extractJsonString(
                            objStr,
                            "host"
                        ).orEmpty()

                        val sniffHost = extractJsonString(
                            objStr,
                            "sniffHost"
                        ).orEmpty()

                        val destIp = extractJsonString(
                            objStr,
                            "destinationIP"
                        ).orEmpty()

                        val destPort = extractJsonString(
                            objStr,
                            "destinationPort"
                        ).orEmpty()

                        val process = extractJsonString(
                            objStr,
                            "process"
                        ).orEmpty().ifBlank {
                            extractJsonString(
                                objStr,
                                "processPath"
                            ).orEmpty()
                                .substringAfterLast('\\')
                                .substringAfterLast('/')
                        }

                        val resolvedHost = when {
                            host.isNotBlank() -> {
                                if (
                                    destPort.isNotBlank() &&
                                    !host.contains(":")
                                ) {
                                    "$host:$destPort"
                                } else {
                                    host
                                }
                            }

                            sniffHost.isNotBlank() -> {
                                if (
                                    destPort.isNotBlank() &&
                                    !sniffHost.contains(":")
                                ) {
                                    "$sniffHost:$destPort"
                                } else {
                                    sniffHost
                                }
                            }

                            destIp.isNotBlank() -> {
                                if (destPort.isNotBlank()) {
                                    "$destIp:$destPort"
                                } else {
                                    destIp
                                }
                            }

                            else -> id
                        }

                        result.add(
                            ParsedConn(
                                id = id,
                                start = start,
                                upload = up,
                                download = down,
                                chains = chains,
                                hostOrTarget = resolvedHost,
                                processName = process
                            )
                        )

                        objStart = -1
                    }
                }

                ']' -> {
                    if (depth == 1) {
                        break
                    }
                }
            }
        }

        return result
    }

    private fun extractJsonString(
        obj: String,
        key: String
    ): String? {
        val pattern = Regex(
            "\"$key\"\\s*:\\s*\"([^\"]*)\""
        )

        return pattern.find(obj)
            ?.groupValues
            ?.getOrNull(1)
    }

    private fun extractJsonLong(
        obj: String,
        key: String
    ): Long? {
        val pattern = Regex(
            "\"$key\"\\s*:\\s*(-?\\d+)"
        )

        return pattern.find(obj)
            ?.groupValues
            ?.getOrNull(1)
            ?.toLongOrNull()
    }

    private fun extractJsonStringArray(
        obj: String,
        key: String
    ): List<String> {
        val keyIdx = obj.indexOf("\"$key\"")

        if (keyIdx < 0) {
            return emptyList()
        }

        val arrStart = obj.indexOf('[', keyIdx)

        if (arrStart < 0) {
            return emptyList()
        }

        val arrEnd = obj.indexOf(']', arrStart + 1)

        if (arrEnd < 0) {
            return emptyList()
        }

        val inner = obj.substring(
            arrStart + 1,
            arrEnd
        )

        return Regex("\"([^\"]*)\"")
            .findAll(inner)
            .map {
                it.groupValues[1]
            }
            .toList()
    }
}