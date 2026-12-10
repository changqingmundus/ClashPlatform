package com.reid.clash.core

import com.reid.clash.main.pages.ActiveConnectionInfo
import com.reid.clash.main.pages.ExternalReferenceInfo
import com.reid.clash.main.pages.PersistentTrafficStats
import com.reid.clash.main.pages.RealtimeTrafficSpeeds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.net.ServerSocket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.math.max

data class TrafficSample(
    val speeds: RealtimeTrafficSpeeds,
    val deltaStats: PersistentTrafficStats,
    val activeConnections: Long = 0L,
    val activeConnectionsList: List<ActiveConnectionInfo> = emptyList(),
    val externalRefsList: List<ExternalReferenceInfo> = emptyList()
)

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
    private val proxyServer: String = "127.0.0.1:7890",
    private val controllerBaseUrl: String = "http://127.0.0.1:9090",
    private val randomizeProxyPort: Boolean = true,
    private val randomizeControllerPort: Boolean = true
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
    var activeListenAddress: String = proxyServer
        private set

    @Volatile
    private var activeControllerUrl: String = controllerBaseUrl

    private data class ConnBytes(val upload: Long, val download: Long)

    private val prevConnMap = HashMap<String, ConnBytes>()
    private var prevGlobalUploadTotal: Long = -1L
    private var prevGlobalDownloadTotal: Long = -1L
    private var lastSampleTimeMs: Long = 0L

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

        private fun allocateFreeLocalPort(preferredPort: Int? = null): Int {
            if (preferredPort != null && preferredPort in 1024..65535) {
                try {
                    ServerSocket(preferredPort).use { return preferredPort }
                } catch (_: Exception) {
                }
            }
            ServerSocket(0).use { socket ->
                return socket.localPort
            }
        }

        private val portRegex = Regex("""(?m)^\s*(?:mixed-port|port|socks-port)\s*:\s*(\d+)""")
        private val boundAddrRegex = Regex("""(127\.0\.0\.1:\d+|0\.0\.0\.0:\d+|\[::1\]:\d+)""")

        private fun mapUiModeToApiMode(uiMode: String): String {
            return when (uiMode.trim()) {
                "直连" -> "direct"
                "全局" -> "global"
                "脚本" -> "script"
                else -> "rule"
            }
        }
    }

    fun isRunning(): Boolean {
        return process?.isAlive == true
    }

    fun resolveListenAddress(): String {
        if (logFile.isFile) {
            val tailLog = runCatching { logFile.readText().takeLast(4000) }.getOrDefault("")
            val matches = boundAddrRegex.findAll(tailLog).map { it.value }.toList()
            if (matches.isNotEmpty()) {
                val latest = matches.last().replace("0.0.0.0:", "127.0.0.1:")
                activeListenAddress = latest
                return latest
            }
        }
        return activeListenAddress
    }

    /**
     * 安全覆写顶层配置字段生成运行时配置，避免破坏原 config.yaml 的多行块结构
     */
    private fun prepareRuntimeConfig(): File {
        val rawText = if (configFile.isFile) {
            runCatching { configFile.readText(StandardCharsets.UTF_8) }.getOrDefault("")
        } else {
            ""
        }

        val fallbackProxyPort = proxyServer.substringAfter(":", "7890").toIntOrNull() ?: 7890
        val configProxyPort = portRegex.find(rawText)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val chosenProxyPort = if (randomizeProxyPort) {
            allocateFreeLocalPort(null)
        } else {
            allocateFreeLocalPort(configProxyPort ?: fallbackProxyPort)
        }

        val defaultCtrlPort = URI.create(controllerBaseUrl).port.takeIf { it in 1024..65535 } ?: 9090
        val chosenCtrlPort = if (randomizeControllerPort) {
            allocateFreeLocalPort(null)
        } else {
            allocateFreeLocalPort(defaultCtrlPort)
        }

        val host = proxyServer.substringBefore(":", "127.0.0.1").ifBlank { "127.0.0.1" }
        activeListenAddress = "$host:$chosenProxyPort"
        activeControllerUrl = "http://127.0.0.1:$chosenCtrlPort"

        val apiMode = mapUiModeToApiMode(currentMode)
        var replacedMixedPort = false
        var replacedExtCtrl = false
        var replacedMode = false

        val updatedLines = rawText.lines().map { line ->
            val leadingSpace = line.takeWhile { it == ' ' || it == '\t' }
            val trimmed = line.trim()
            if (leadingSpace.isEmpty() && !trimmed.startsWith("#")) {
                when {
                    trimmed.startsWith("mixed-port:") -> {
                        replacedMixedPort = true
                        "mixed-port: $chosenProxyPort"
                    }
                    trimmed.startsWith("external-controller:") -> {
                        replacedExtCtrl = true
                        "external-controller: 127.0.0.1:$chosenCtrlPort"
                    }
                    trimmed.startsWith("mode:") -> {
                        replacedMode = true
                        "mode: $apiMode"
                    }
                    else -> line
                }
            } else {
                line
            }
        }

        val prefixLines = buildList {
            if (!replacedMixedPort) add("mixed-port: $chosenProxyPort")
            if (!replacedExtCtrl) add("external-controller: 127.0.0.1:$chosenCtrlPort")
            if (!replacedMode) add("mode: $apiMode")
        }

        val finalContent = if (prefixLines.isEmpty()) {
            updatedLines.joinToString("\n")
        } else {
            prefixLines.joinToString("\n") + "\n" + updatedLines.joinToString("\n")
        }

        runtimeConfigFile.writeText(finalContent, StandardCharsets.UTF_8)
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

    suspend fun startCore(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            println("[Mihomo] Working directory: ${System.getProperty("user.dir")}")
            println("[Mihomo] Core directory: ${coreDir.absolutePath}")
            println("[Mihomo] Executable: ${coreExe.absolutePath}")
            println("[Mihomo] Config: ${configFile.absolutePath}")

            if (isRunning()) {
                println("[Mihomo] Core is already running")
                resolveListenAddress()
                return@withContext Result.success(Unit)
            }

            if (!coreDir.isDirectory) {
                return@withContext Result.failure(
                    IllegalStateException("Core directory not found: ${coreDir.absolutePath}")
                )
            }

            if (!coreExe.isFile) {
                return@withContext Result.failure(
                    IllegalStateException("Mihomo executable not found: ${coreExe.absolutePath}")
                )
            }

            if (!configFile.isFile) {
                return@withContext Result.failure(
                    IllegalStateException("Config file not found: ${configFile.absolutePath}")
                )
            }

            if (!logFile.exists()) {
                logFile.createNewFile()
            }

            val activeConfig = prepareRuntimeConfig()
            var newProcess = launchProcess(activeConfig)
            delay(1000)

            // 若运行时配置因原 YAML 特殊格式解析失败，自动回退使用原始 config.yaml 启动
            if (!newProcess.isAlive && configFile.isFile) {
                val errTail = runCatching { logFile.readText().takeLast(2000) }.getOrDefault("")
                if (errTail.contains("Parse config error", ignoreCase = true)) {
                    println("[Mihomo] Runtime config parse warning, fallback to original config.yaml")
                    activeListenAddress = portRegex.find(configFile.readText())?.groupValues?.getOrNull(1)?.let {
                        "${proxyServer.substringBefore(":", "127.0.0.1")}:$it"
                    } ?: proxyServer
                    activeControllerUrl = controllerBaseUrl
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
                        "Mihomo exited during startup. Exit code: $exitCode\n$logContent"
                    )
                )
            }

            process = newProcess
            resolveListenAddress()
            prevConnMap.clear()
            prevGlobalUploadTotal = -1L
            prevGlobalDownloadTotal = -1L
            lastSampleTimeMs = System.currentTimeMillis()

            println("[Mihomo] Core started, proxy=$activeListenAddress, controller=$activeControllerUrl")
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

    suspend fun setSystemProxy(enabled: Boolean, listenAddress: String? = null): Result<String> {
        val targetServer = if (enabled) {
            (listenAddress ?: activeListenAddress).ifBlank { proxyServer }
        } else {
            activeListenAddress.ifBlank { proxyServer }
        }

        val res = WindowsSystemProxy.setEnabled(
            enabled = enabled,
            proxyServer = targetServer
        )
        return if (res.isSuccess) {
            Result.success(targetServer)
        } else {
            Result.failure(res.exceptionOrNull() ?: IllegalStateException("设置系统代理失败"))
        }
    }

    private fun sendPatchJson(urlStr: String, jsonBody: String): Pair<Int, String> {
        val request = HttpRequest.newBuilder()
            .uri(URI.create(urlStr))
            .timeout(Duration.ofSeconds(2))
            .header("Content-Type", "application/json; charset=utf-8")
            .header("Accept", "application/json")
            .method("PATCH", HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
            .build()

        val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
        return response.statusCode() to response.body().orEmpty()
    }

    suspend fun setMode(mode: String): Result<Unit> = withContext(Dispatchers.IO) {
        currentMode = mode
        if (!isRunning()) {
            return@withContext Result.success(Unit)
        }

        val apiMode = mapUiModeToApiMode(mode)
        val urlStr = "${activeControllerUrl.trimEnd('/')}/configs"
        val body = """{"mode":"$apiMode"}"""

        return@withContext try {
            val (code, respBody) = sendPatchJson(urlStr, body)
            if (code in 200..299) {
                println("[Mihomo] PATCH /configs success: mode=$mode ($apiMode)")
                Result.success(Unit)
            } else {
                println("[Mihomo] PATCH /configs failed: HTTP $code $respBody")
                Result.failure(IllegalStateException("切换模式失败 (HTTP $code): $respBody"))
            }
        } catch (e: Exception) {
            println("[Mihomo] PATCH /configs error: ${e.message}")
            Result.failure(IllegalStateException("无法连接控制接口 $urlStr: ${e.message}", e))
        }
    }

    suspend fun setTunEnabled(enabled: Boolean): Result<String> = withContext(Dispatchers.IO) {
        if (!isRunning()) {
            return@withContext Result.success(if (enabled) "TUN 已开启" else "TUN 已关闭")
        }
        val urlStr = "${activeControllerUrl.trimEnd('/')}/configs"
        val body = """{"tun":{"enable":$enabled}}"""
        return@withContext try {
            val (code, respBody) = sendPatchJson(urlStr, body)
            if (code in 200..299) {
                Result.success(if (enabled) "TUN 已开启" else "TUN 已关闭")
            } else {
                Result.failure(IllegalStateException("TUN 设置失败 (HTTP $code): $respBody"))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("控制接口请求异常: ${e.message}", e))
        }
    }

    suspend fun setDnsEnabled(enabled: Boolean): Result<String> = withContext(Dispatchers.IO) {
        Result.success(if (enabled) "DNS 服务器状态已记录" else "DNS 服务器状态已关闭")
    }

    suspend fun setHttpSocksEnabled(enabled: Boolean): Result<String> = withContext(Dispatchers.IO) {
        Result.success(if (enabled) "HTTP 与 Socks5 状态已记录" else "HTTP 与 Socks5 状态已关闭")
    }

    suspend fun setExternalCtrlEnabled(enabled: Boolean): Result<String> = withContext(Dispatchers.IO) {
        Result.success(if (enabled) "外部控制状态已记录" else "外部控制状态已关闭")
    }

    fun scanExternalReferences(): List<ExternalReferenceInfo> {
        val refs = ArrayList<ExternalReferenceInfo>()

        if (configFile.isFile) {
            val lines = runCatching { configFile.readLines(StandardCharsets.UTF_8) }.getOrDefault(emptyList())
            var currentSection = ""
            var currentProviderName = ""
            var currentProviderType = ""
            var currentProviderDetail = ""

            fun flushProvider() {
                if (currentProviderName.isNotBlank()) {
                    refs.add(
                        ExternalReferenceInfo(
                            name = currentProviderName,
                            type = currentProviderType.ifBlank { currentSection },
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
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue

                if (!rawLine.startsWith(" ") && !rawLine.startsWith("\t") && trimmed.endsWith(":")) {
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

                if (currentSection == "Rule Provider" || currentSection == "Proxy Provider") {
                    val indent = rawLine.indexOfFirst { !it.isWhitespace() }
                    if (indent in 1..4 && trimmed.endsWith(":")) {
                        flushProvider()
                        currentProviderName = trimmed.removeSuffix(":").trim()
                    } else if (currentProviderName.isNotBlank() && trimmed.contains(":")) {
                        val k = trimmed.substringBefore(":").trim()
                        val v = trimmed.substringAfter(":").trim().trim('"', '\'')
                        when (k) {
                            "type" -> currentProviderType = "$currentSection ($v)"
                            "url", "path" -> if (currentProviderDetail.isBlank()) currentProviderDetail = v
                        }
                    }
                } else if (currentSection == "GeoX URL" && trimmed.contains(":")) {
                    val k = trimmed.substringBefore(":").trim()
                    val v = trimmed.substringAfter(":").trim().trim('"', '\'')
                    if (v.isNotBlank()) {
                        refs.add(ExternalReferenceInfo(name = k, type = "Geo 数据库", detail = v))
                    }
                }
            }
            flushProvider()
        }

        val geoFiles = listOf("Country.mmdb", "geoip.dat", "geosite.dat", "ASN.mmdb")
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

        return refs
    }

    suspend fun sampleRealTraffic(mode: String = currentMode): TrafficSample = withContext(Dispatchers.IO) {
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
            max(0.25, (nowMs - lastSampleTimeMs) / 1000.0)
        } else {
            1.0
        }
        lastSampleTimeMs = nowMs

        val urlStr = "${activeControllerUrl.trimEnd('/')}/connections"
        val jsonText = runCatching {
            val request = HttpRequest.newBuilder()
                .uri(URI.create(urlStr))
                .timeout(Duration.ofMillis(1500))
                .header("Accept", "application/json")
                .GET()
                .build()
            val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
            if (response.statusCode() in 200..299) response.body().orEmpty() else ""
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

        val globalUploadTotal = extractTopLevelLong(jsonText, "uploadTotal")
        val globalDownloadTotal = extractTopLevelLong(jsonText, "downloadTotal")

        var globalUpDelta = 0L
        var globalDownDelta = 0L
        if (globalUploadTotal != null && globalUploadTotal >= 0L) {
            if (prevGlobalUploadTotal >= 0L && globalUploadTotal >= prevGlobalUploadTotal) {
                globalUpDelta = globalUploadTotal - prevGlobalUploadTotal
            }
            prevGlobalUploadTotal = globalUploadTotal
        }
        if (globalDownloadTotal != null && globalDownloadTotal >= 0L) {
            if (prevGlobalDownloadTotal >= 0L && globalDownloadTotal >= prevGlobalDownloadTotal) {
                globalDownDelta = globalDownloadTotal - prevGlobalDownloadTotal
            }
            prevGlobalDownloadTotal = globalDownloadTotal
        }

        val parsedConns = parseConnectionsJson(jsonText)
        val currentMap = HashMap<String, ConnBytes>(parsedConns.size)
        val activeInfoList = ArrayList<ActiveConnectionInfo>(parsedConns.size)

        var directUpDelta = 0L
        var directDownDelta = 0L
        var proxyUpDelta = 0L
        var proxyDownDelta = 0L
        var newConnCount = 0L

        for (item in parsedConns) {
            currentMap[item.id] = ConnBytes(item.upload, item.download)
            val prev = prevConnMap[item.id]
            if (prev == null) {
                newConnCount += 1L
            }

            val upInc = max(0L, item.upload - (prev?.upload ?: 0L))
            val downInc = max(0L, item.download - (prev?.download ?: 0L))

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
        val uncountedUp = max(0L, globalUpDelta - accountedUp)
        val uncountedDown = max(0L, globalDownDelta - accountedDown)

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

        val dUpRate = (directUpDelta / elapsedSec).toLong()
        val dDownRate = (directDownDelta / elapsedSec).toLong()
        val pUpRate = (proxyUpDelta / elapsedSec).toLong()
        val pDownRate = (proxyDownDelta / elapsedSec).toLong()

        TrafficSample(
            speeds = RealtimeTrafficSpeeds(
                directUploadSpeed = formatRate(dUpRate),
                directDownloadSpeed = formatRate(dDownRate),
                proxyUploadSpeed = formatRate(pUpRate),
                proxyDownloadSpeed = formatRate(pDownRate)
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

    private fun extractTopLevelLong(json: String, key: String): Long? {
        val arrIdx = json.indexOf("\"connections\"")
        val headerPart = if (arrIdx > 0) json.substring(0, arrIdx) else json
        return extractJsonLong(headerPart, key)
    }

    private fun isDirectChain(chains: List<String>, mode: String): Boolean {
        if (mode == "直连") return true
        if (chains.isEmpty()) return mode == "直连"
        val last = chains.lastOrNull()?.uppercase()
        if (last == "DIRECT" && chains.size == 1) return true
        if (chains.any { it.equals("DIRECT", ignoreCase = true) } &&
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
        val upload: Long,
        val download: Long,
        val chains: List<String>,
        val hostOrTarget: String,
        val processName: String
    )

    private fun parseConnectionsJson(json: String): List<ParsedConn> {
        val result = ArrayList<ParsedConn>()
        val arrayStart = json.indexOf("\"connections\"")
        if (arrayStart < 0) return result
        val bracketStart = json.indexOf('[', arrayStart)
        if (bracketStart < 0) return result

        var depth = 0
        var objStart = -1
        var inString = false
        var escape = false

        for (i in bracketStart until json.length) {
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
            if (inString) continue

            when (ch) {
                '{' -> {
                    if (depth == 1) objStart = i
                    depth++
                }
                '}' -> {
                    depth--
                    if (depth == 1 && objStart >= 0) {
                        val objStr = json.substring(objStart, i + 1)
                        val id = extractJsonString(objStr, "id") ?: "conn_$i"
                        val up = extractJsonLong(objStr, "upload") ?: 0L
                        val down = extractJsonLong(objStr, "download") ?: 0L
                        val chains = extractJsonStringArray(objStr, "chains")

                        val host = extractJsonString(objStr, "host").orEmpty()
                        val sniffHost = extractJsonString(objStr, "sniffHost").orEmpty()
                        val destIp = extractJsonString(objStr, "destinationIP").orEmpty()
                        val destPort = extractJsonString(objStr, "destinationPort").orEmpty()
                        val process = extractJsonString(objStr, "process").orEmpty()
                            .ifBlank { extractJsonString(objStr, "processPath").orEmpty().substringAfterLast('\\').substringAfterLast('/') }

                        val resolvedHost = when {
                            host.isNotBlank() -> if (destPort.isNotBlank() && !host.contains(":")) "$host:$destPort" else host
                            sniffHost.isNotBlank() -> if (destPort.isNotBlank() && !sniffHost.contains(":")) "$sniffHost:$destPort" else sniffHost
                            destIp.isNotBlank() -> if (destPort.isNotBlank()) "$destIp:$destPort" else destIp
                            else -> id
                        }

                        result.add(
                            ParsedConn(
                                id = id,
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
                    if (depth <= 1) break
                }
            }
        }
        return result
    }

    private fun extractJsonString(obj: String, key: String): String? {
        val pattern = Regex("\"$key\"\\s*:\\s*\"([^\"]*)\"")
        return pattern.find(obj)?.groupValues?.getOrNull(1)
    }

    private fun extractJsonLong(obj: String, key: String): Long? {
        val pattern = Regex("\"$key\"\\s*:\\s*(-?\\d+)")
        return pattern.find(obj)?.groupValues?.getOrNull(1)?.toLongOrNull()
    }

    private fun extractJsonStringArray(obj: String, key: String): List<String> {
        val keyIdx = obj.indexOf("\"$key\"")
        if (keyIdx < 0) return emptyList()
        val arrStart = obj.indexOf('[', keyIdx)
        val arrEnd = obj.indexOf(']', arrStart + 1)
        if (arrStart < 0 || arrEnd < 0) return emptyList()
        val inner = obj.substring(arrStart + 1, arrEnd)
        return Regex("\"([^\"]*)\"").findAll(inner).map { it.groupValues[1] }.toList()
    }
}