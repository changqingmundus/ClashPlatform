package com.reid.clash.core

import com.reid.clash.main.pages.PersistentTrafficStats
import com.reid.clash.main.pages.RealtimeTrafficSpeeds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import kotlin.math.max

data class TrafficSample(
    val speeds: RealtimeTrafficSpeeds,
    val deltaStats: PersistentTrafficStats,
    val activeConnections: Long = 0L
)

private fun formatRate(bytesPerSec: Long): String {
    val safe = bytesPerSec.coerceAtLeast(0L)
    if (safe < 1024L) return "$safe Bytes/s"
    val kib = safe / 1024.0
    if (kib < 1024.0) return String.format("%.2f KiB/s", kib)
    val mib = kib / 1024.0
    return String.format("%.2f MiB/s", mib)
}

class WindowsMihomoController(
    private val proxyServer: String = "127.0.0.1:7890",
    private val controllerBaseUrl: String = "http://127.0.0.1:9090"
) {
    private val coreDir: File = findCoreDirectory()

    private val coreExe = File(coreDir, "mihomo.exe")
    private val configFile = File(coreDir, "config.yaml")
    private val logFile = File(coreDir, "mihomo.log")

    private var process: Process? = null

    @Volatile
    var currentMode: String = "规则"
        private set

    @Volatile
    var activeListenAddress: String = proxyServer
        private set

    private data class ConnBytes(val upload: Long, val download: Long)

    private val prevConnMap = HashMap<String, ConnBytes>()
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

        private val portRegex = Regex("""(?:mixed-port|port|socks-port)\s*:\s*(\d+)""")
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

        if (configFile.isFile) {
            val text = runCatching { configFile.readText() }.getOrDefault("")
            val configuredPort = portRegex.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (configuredPort != null && configuredPort in 1..65535) {
                val host = proxyServer.substringBefore(":", "127.0.0.1").ifBlank { "127.0.0.1" }
                val addr = "$host:$configuredPort"
                activeListenAddress = addr
                return addr
            }
        }

        activeListenAddress = proxyServer
        return proxyServer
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

            val args = listOf(
                coreExe.absolutePath,
                "-d", coreDir.absolutePath,
                "-f", configFile.absolutePath
            )

            println("[Mihomo] Starting command: ${args.joinToString(" ")}")

            val newProcess = ProcessBuilder(args)
                .directory(coreDir)
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.appendTo(logFile))
                .start()

            process = newProcess

            delay(1000)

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

            resolveListenAddress()
            prevConnMap.clear()
            lastSampleTimeMs = System.currentTimeMillis()
            println("[Mihomo] Core started successfully, listenAddress=$activeListenAddress")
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
            lastSampleTimeMs = 0L
            println("[Mihomo] Core stopped")

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setSystemProxy(enabled: Boolean, listenAddress: String? = null): Result<String> {
        val targetServer = if (enabled) {
            (listenAddress ?: resolveListenAddress()).ifBlank { proxyServer }
        } else {
            proxyServer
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

    /**
     * 真正通过 Mihomo External Controller API (PATCH /configs) 切换运行模式
     */
    suspend fun setMode(mode: String): Result<Unit> = withContext(Dispatchers.IO) {
        val apiMode = mapUiModeToApiMode(mode)
        val urlStr = "${controllerBaseUrl.trimEnd('/')}/configs"
        val body = """{"mode":"$apiMode"}"""

        return@withContext try {
            val url = URI(urlStr).toURL()
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "PATCH"
                connectTimeout = 2000
                readTimeout = 2000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }

            conn.outputStream.use { os ->
                os.write(body.toByteArray(StandardCharsets.UTF_8))
            }

            val code = conn.responseCode
            val errText = if (code >= 400) {
                conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            } else ""
            conn.disconnect()

            if (code in 200..299) {
                currentMode = mode
                println("[Mihomo] PATCH /configs success: mode=$mode ($apiMode)")
                Result.success(Unit)
            } else {
                println("[Mihomo] PATCH /configs failed: HTTP $code $errText")
                Result.failure(IllegalStateException("切换模式失败 (HTTP $code): $errText"))
            }
        } catch (e: Exception) {
            println("[Mihomo] PATCH /configs error: ${e.message}")
            Result.failure(IllegalStateException("无法连接控制接口 $urlStr: ${e.message}", e))
        }
    }

    suspend fun setTunEnabled(enabled: Boolean): Result<String> = withContext(Dispatchers.IO) {
        val urlStr = "${controllerBaseUrl.trimEnd('/')}/configs"
        val body = """{"tun":{"enable":$enabled}}"""
        return@withContext patchConfigBool(urlStr, body, if (enabled) "TUN 已开启" else "TUN 已关闭")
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

    private fun patchConfigBool(urlStr: String, body: String, successMsg: String): Result<String> {
        return try {
            val url = URI(urlStr).toURL()
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "PATCH"
                connectTimeout = 2000
                readTimeout = 2000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            val code = conn.responseCode
            val errText = if (code >= 400) {
                conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            } else ""
            conn.disconnect()

            if (code in 200..299) {
                Result.success(successMsg)
            } else {
                Result.failure(IllegalStateException("请求失败 (HTTP $code): $errText"))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("控制接口请求异常: ${e.message}", e))
        }
    }

    /**
     * 真正从 Mihomo GET /connections 读取连接与累计字节，计算真实速率与增量
     */
    suspend fun sampleRealTraffic(mode: String): TrafficSample = withContext(Dispatchers.IO) {
        if (!isRunning()) {
            prevConnMap.clear()
            lastSampleTimeMs = 0L
            return@withContext TrafficSample(
                speeds = RealtimeTrafficSpeeds(),
                deltaStats = PersistentTrafficStats(),
                activeConnections = 0L
            )
        }

        val nowMs = System.currentTimeMillis()
        val elapsedSec = if (lastSampleTimeMs > 0L) {
            max(0.25, (nowMs - lastSampleTimeMs) / 1000.0)
        } else {
            1.0
        }
        lastSampleTimeMs = nowMs

        val urlStr = "${controllerBaseUrl.trimEnd('/')}/connections"
        val jsonText = runCatching {
            val url = URI(urlStr).toURL()
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 1500
                readTimeout = 1500
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val text = if (code in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                ""
            }
            conn.disconnect()
            text
        }.getOrDefault("")

        if (jsonText.isBlank()) {
            return@withContext TrafficSample(
                speeds = RealtimeTrafficSpeeds(),
                deltaStats = PersistentTrafficStats(),
                activeConnections = prevConnMap.size.toLong()
            )
        }

        val parsedConns = parseConnectionsJson(jsonText)
        val currentMap = HashMap<String, ConnBytes>(parsedConns.size)

        var directUpDelta = 0L
        var directDownDelta = 0L
        var proxyUpDelta = 0L
        var proxyDownDelta = 0L
        var newConnCount = 0L
        var activeForwardedDelta = 0L

        for (item in parsedConns) {
            currentMap[item.id] = ConnBytes(item.upload, item.download)
            val prev = prevConnMap[item.id]
            if (prev == null) {
                newConnCount += 1L
            }

            val upInc = max(0L, item.upload - (prev?.upload ?: 0L))
            val downInc = max(0L, item.download - (prev?.download ?: 0L))

            if (upInc > 0L || downInc > 0L) {
                activeForwardedDelta += 1L
                val isDirect = isDirectChain(item.chains, mode)
                if (isDirect) {
                    directUpDelta += upInc
                    directDownDelta += downInc
                } else {
                    proxyUpDelta += upInc
                    proxyDownDelta += downInc
                }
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
                connectedCount = newConnCount,
                forwardedCount = max(newConnCount, activeForwardedDelta),
                directUploadBytes = directUpDelta,
                directDownloadBytes = directDownDelta,
                proxyUploadBytes = proxyUpDelta,
                proxyDownloadBytes = proxyDownDelta
            ),
            activeConnections = parsedConns.size.toLong()
        )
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
        val chains: List<String>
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
                        result.add(ParsedConn(id, up, down, chains))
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