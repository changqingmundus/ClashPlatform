package com.reid.clash.core

import com.reid.clash.main.pages.ActiveConnectionInfo
import com.reid.clash.main.pages.ExternalReferenceInfo
import com.reid.clash.main.pages.PersistentTrafficStats
import com.reid.clash.main.pages.RealtimeTrafficSpeeds
import kotlin.math.max

private fun formatAndroidRate(bytesPerSec: Long): String {
    val safe = bytesPerSec.coerceAtLeast(0L)
    if (safe < 1024L) return "$safe Bytes/s"
    val kib = safe / 1024.0
    if (kib < 1024.0) return "%.2f KiB/s".format(kib)
    val mib = kib / 1024.0
    if (mib < 1024.0) return "%.2f MiB/s".format(mib)
    return "%.2f GiB/s".format(mib / 1024.0)
}

class AndroidTrafficSampler(
    private val controllerHost: String = "127.0.0.1",
    private val controllerPort: Int = 9090
) {
    private data class ConnBytes(val upload: Long, val download: Long)

    private val prevConnMap = HashMap<String, ConnBytes>()
    private var prevGlobalUploadTotal = -1L
    private var prevGlobalDownloadTotal = -1L
    private var lastSampleTimeMs = 0L

    private data class ParsedConn(
        val id: String,
        val upload: Long,
        val download: Long,
        val chains: List<String>,
        val hostOrTarget: String,
        val processName: String
    )

    fun reset() {
        prevConnMap.clear()
        prevGlobalUploadTotal = -1L
        prevGlobalDownloadTotal = -1L
        lastSampleTimeMs = 0L
    }

    fun sample(mode: String): TrafficSample {
        val nowMs = System.currentTimeMillis()
        val elapsedSec = if (lastSampleTimeMs > 0L) {
            max(0.25, (nowMs - lastSampleTimeMs) / 1000.0)
        } else 1.0
        lastSampleTimeMs = nowMs

        val jsonText = fetchConnectionsJson()
        if (jsonText.isBlank()) {
            val cnt = prevConnMap.size.toLong()
            return TrafficSample(
                speeds = RealtimeTrafficSpeeds(),
                deltaStats = PersistentTrafficStats(connectedCount = cnt),
                activeConnections = cnt,
                activeConnectionsList = emptyList(),
                externalRefsList = emptyList()
            )
        }

        val upTotal = extractTopLevelLong(jsonText, "uploadTotal")
        val downTotal = extractTopLevelLong(jsonText, "downloadTotal")

        var upDelta = 0L
        var downDelta = 0L
        if (upTotal != null && upTotal >= 0L) {
            if (prevGlobalUploadTotal >= 0L && upTotal >= prevGlobalUploadTotal) {
                upDelta = upTotal - prevGlobalUploadTotal
            }
            prevGlobalUploadTotal = upTotal
        }
        if (downTotal != null && downTotal >= 0L) {
            if (prevGlobalDownloadTotal >= 0L && downTotal >= prevGlobalDownloadTotal) {
                downDelta = downTotal - prevGlobalDownloadTotal
            }
            prevGlobalDownloadTotal = downTotal
        }

        val parsed = parseConnectionsJson(jsonText)
        val currentMap = HashMap<String, ConnBytes>(parsed.size)
        val infoList = ArrayList<ActiveConnectionInfo>(parsed.size)

        var directUp = 0L
        var directDown = 0L
        var proxyUp = 0L
        var proxyDown = 0L
        var newConn = 0L

        for (item in parsed) {
            currentMap[item.id] = ConnBytes(item.upload, item.download)
            val prev = prevConnMap[item.id]
            if (prev == null) newConn++

            val upInc = max(0L, item.upload - (prev?.upload ?: 0L))
            val downInc = max(0L, item.download - (prev?.download ?: 0L))
            val isDirect = isDirectChain(item.chains, mode)

            if (upInc > 0L || downInc > 0L) {
                if (isDirect) {
                    directUp += upInc
                    directDown += downInc
                } else {
                    proxyUp += upInc
                    proxyDown += downInc
                }
            }

            val chainDisplay = if (item.chains.isNotEmpty()) {
                item.chains.asReversed().joinToString(" -> ")
            } else if (isDirect) {
                "DIRECT"
            } else {
                mode
            }

            infoList.add(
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

        val accountedUp = directUp + proxyUp
        val accountedDown = directDown + proxyDown
        val uncountedUp = max(0L, upDelta - accountedUp)
        val uncountedDown = max(0L, downDelta - accountedDown)

        if (uncountedUp > 0L || uncountedDown > 0L) {
            if (mode == "直连" || mode.equals("direct", true)) {
                directUp += uncountedUp
                directDown += uncountedDown
            } else {
                proxyUp += uncountedUp
                proxyDown += uncountedDown
            }
            if (newConn == 0L) newConn = 1L
        }

        prevConnMap.clear()
        prevConnMap.putAll(currentMap)

        val dUpRate = (directUp / elapsedSec).toLong()
        val dDownRate = (directDown / elapsedSec).toLong()
        val pUpRate = (proxyUp / elapsedSec).toLong()
        val pDownRate = (proxyDown / elapsedSec).toLong()
        val count = parsed.size.toLong()

        return TrafficSample(
            speeds = RealtimeTrafficSpeeds(
                directUploadSpeed = formatAndroidRate(dUpRate),
                directDownloadSpeed = formatAndroidRate(dDownRate),
                proxyUploadSpeed = formatAndroidRate(pUpRate),
                proxyDownloadSpeed = formatAndroidRate(pDownRate)
            ),
            deltaStats = PersistentTrafficStats(
                connectedCount = count,
                forwardedCount = newConn,
                directUploadBytes = directUp,
                directDownloadBytes = directDown,
                proxyUploadBytes = proxyUp,
                proxyDownloadBytes = proxyDown
            ),
            activeConnections = count,
            activeConnectionsList = infoList,
            externalRefsList = emptyList<ExternalReferenceInfo>()
        )
    }

    private fun fetchConnectionsJson(): String {
        return runCatching {
            val conn = java.net.URL(
                "http://$controllerHost:$controllerPort/connections"
            ).openConnection() as java.net.HttpURLConnection
            try {
                conn.requestMethod = "GET"
                conn.connectTimeout = 800
                conn.readTimeout = 800
                conn.useCaches = false
                conn.connect()
                if (conn.responseCode in 200..299) {
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } else ""
            } finally {
                conn.disconnect()
            }
        }.getOrDefault("")
    }

    private fun extractTopLevelLong(json: String, key: String): Long? {
        val arrIdx = json.indexOf("\"connections\"")
        val header = if (arrIdx > 0) json.substring(0, arrIdx) else json
        return extractJsonLong(header, key)
    }

    private fun isDirectChain(chains: List<String>, mode: String): Boolean {
        if (mode == "直连" || mode.equals("direct", ignoreCase = true)) return true
        if (chains.isEmpty()) return false
        val last = chains.lastOrNull()?.uppercase()
        if (last == "DIRECT" && chains.size == 1) return true
        return chains.any { it.equals("DIRECT", ignoreCase = true) } &&
            chains.none {
                !it.equals("DIRECT", ignoreCase = true) &&
                    !it.startsWith("GLOBAL", ignoreCase = true) &&
                    it != "规则" && it != "全局" && it != "直连"
            }
    }

    private fun parseConnectionsJson(json: String): List<ParsedConn> {
        val result = ArrayList<ParsedConn>()
        val arrayStart = json.indexOf("\"connections\"")
        if (arrayStart < 0) return result
        val bracketStart = json.indexOf('[', arrayStart)
        if (bracketStart < 0) return result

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
                            .ifBlank {
                                extractJsonString(objStr, "processPath").orEmpty()
                                    .substringAfterLast('\\')
                                    .substringAfterLast('/')
                            }

                        val resolved = when {
                            host.isNotBlank() ->
                                if (destPort.isNotBlank() && !host.contains(":")) "$host:$destPort" else host
                            sniffHost.isNotBlank() ->
                                if (destPort.isNotBlank() && !sniffHost.contains(":")) "$sniffHost:$destPort" else sniffHost
                            destIp.isNotBlank() ->
                                if (destPort.isNotBlank()) "$destIp:$destPort" else destIp
                            else -> id
                        }

                        result.add(
                            ParsedConn(
                                id = id,
                                upload = up,
                                download = down,
                                chains = chains,
                                hostOrTarget = resolved,
                                processName = process
                            )
                        )
                        objStart = -1
                    }
                }
                ']' -> if (depth == 1) break
            }
        }
        return result
    }

    private fun extractJsonString(obj: String, key: String): String? =
        Regex("\"$key\"\\s*:\\s*\"([^\"]*)\"").find(obj)?.groupValues?.getOrNull(1)

    private fun extractJsonLong(obj: String, key: String): Long? =
        Regex("\"$key\"\\s*:\\s*(-?\\d+)").find(obj)?.groupValues?.getOrNull(1)?.toLongOrNull()

    private fun extractJsonStringArray(obj: String, key: String): List<String> {
        val keyIdx = obj.indexOf("\"$key\"")
        if (keyIdx < 0) return emptyList()
        val arrStart = obj.indexOf('[', keyIdx)
        if (arrStart < 0) return emptyList()
        val arrEnd = obj.indexOf(']', arrStart + 1)
        if (arrEnd < 0) return emptyList()
        val inner = obj.substring(arrStart + 1, arrEnd)
        return Regex("\"([^\"]*)\"").findAll(inner).map { it.groupValues[1] }.toList()
    }
}