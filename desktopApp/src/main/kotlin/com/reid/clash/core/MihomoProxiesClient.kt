package com.reid.clash.core

import com.reid.clash.main.pages.ProxyGroupItem
import com.reid.clash.main.pages.ProxyNodeItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class MihomoProxiesClient(
    private val baseUrlProvider: () -> String,
    private val secretProvider: () -> String = { "" }
) {
    private fun normalizedBaseUrl(): String {
        val raw = baseUrlProvider().trim()
        val withScheme = when {
            raw.startsWith("http://") || raw.startsWith("https://") -> raw
            raw.startsWith(":") -> "http://127.0.0.1$raw"
            raw.isBlank() -> "http://127.0.0.1:9090"
            else -> "http://$raw"
        }
        return withScheme.trimEnd('/')
    }

    private fun openConnection(path: String, method: String): HttpURLConnection {
        val url = URL("${normalizedBaseUrl()}$path")
        return (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 4000
            readTimeout = 6000
            setRequestProperty("Accept", "application/json")
            val secret = secretProvider().trim()
            if (secret.isNotEmpty()) {
                setRequestProperty("Authorization", "Bearer $secret")
            }
        }
    }

    private fun encodeSegment(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    suspend fun fetchGroups(): Result<List<ProxyGroupItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = openConnection("/proxies", "GET")
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            if (code !in 200..299) {
                error("读取内核节点失败 (HTTP $code)")
            }

            val rootObj = (JsonParser(body).parseValue() as? Map<*, *>).orEmpty()

            @Suppress("UNCHECKED_CAST")
            val proxiesMap = (rootObj["proxies"] as? Map<String, Any?>).orEmpty()

            data class RawProxy(
                val name: String,
                val type: String,
                val now: String?,
                val all: List<String>,
                val latestDelay: Long?
            )

            val map = mutableMapOf<String, RawProxy>()
            for ((name, rawEntry) in proxiesMap) {
                @Suppress("UNCHECKED_CAST")
                val obj = rawEntry as? Map<String, Any?> ?: continue
                val type = (obj["type"] as? String)?.takeIf { it.isNotBlank() } ?: "Proxy"
                val now = (obj["now"] as? String)?.takeIf { it.isNotBlank() }

                @Suppress("UNCHECKED_CAST")
                val allList = (obj["all"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()

                @Suppress("UNCHECKED_CAST")
                val historyList = obj["history"] as? List<*>
                val latestDelay = if (!historyList.isNullOrEmpty()) {
                    @Suppress("UNCHECKED_CAST")
                    val last = historyList.lastOrNull() as? Map<String, Any?>
                    val d = (last?.get("delay") as? Number)?.toLong() ?: -1L
                    if (d > 0L) d else -1L
                } else {
                    null
                }
                map[name] = RawProxy(name, type, now, allList, latestDelay)
            }

            val groupTypes = setOf("Selector", "URLTest", "Fallback", "LoadBalance")
            val groupEntries = map.values.filter { entry ->
                entry.name.equals("GLOBAL", ignoreCase = true) ||
                        (entry.type in groupTypes && entry.all.isNotEmpty())
            }

            val (globals, others) = groupEntries.partition { it.name.equals("GLOBAL", ignoreCase = true) }
            (globals + others).map { group ->
                val nodes = group.all.map { nodeName ->
                    val detail = map[nodeName]
                    ProxyNodeItem(
                        name = nodeName,
                        typeLabel = detail?.type ?: "Proxy",
                        delayMs = detail?.latestDelay
                    )
                }
                val selected = group.now?.takeIf { it.isNotBlank() } ?: nodes.firstOrNull()?.name.orEmpty()
                ProxyGroupItem(
                    name = group.name,
                    selectedNode = selected,
                    nodes = nodes
                )
            }
        }
    }

    suspend fun selectProxy(groupName: String, nodeName: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = openConnection("/proxies/${encodeSegment(groupName)}", "PUT").apply {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                outputStream.use { out ->
                    out.write("""{"name":"${escapeJson(nodeName)}"}""".toByteArray(Charsets.UTF_8))
                }
            }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            if (code !in 200..299) {
                error("切换节点失败 (HTTP $code): $body")
            }
        }
    }

    suspend fun testSingleDelay(
        nodeName: String,
        testUrl: String = "https://www.gstatic.com/generate_204",
        timeoutMs: Int = 5000
    ): Long = withContext(Dispatchers.IO) {
        runCatching {
            val path = "/proxies/${encodeSegment(nodeName)}/delay" +
                    "?url=${encodeSegment(testUrl)}&timeout=$timeoutMs"
            val conn = openConnection(path, "GET")
            val code = conn.responseCode
            val body = if (code in 200..299) {
                conn.inputStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            } else {
                ""
            }
            conn.disconnect()
            if (code !in 200..299) return@runCatching -1L
            val obj = (JsonParser(body).parseValue() as? Map<*, *>).orEmpty()
            val delay = (obj["delay"] as? Number)?.toLong() ?: -1L
            if (delay > 0L) delay else -1L
        }.getOrDefault(-1L)
    }

    suspend fun testGroupDelays(
        nodeNames: List<String>,
        testUrl: String = "https://www.gstatic.com/generate_204",
        timeoutMs: Int = 5000
    ): Map<String, Long?> = withContext(Dispatchers.IO) {
        nodeNames.distinct().map { name ->
            async { name to testSingleDelay(name, testUrl, timeoutMs) }
        }.awaitAll().toMap()
    }

    private fun escapeJson(raw: String): String = buildString {
        for (ch in raw) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    private class JsonParser(private val text: String) {
        private var index = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (index >= text.length) return null
            return when (text[index]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> {
                    consumeLiteral("true")
                    true
                }

                'f' -> {
                    consumeLiteral("false")
                    false
                }

                'n' -> {
                    consumeLiteral("null")
                    null
                }

                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            val map = linkedMapOf<String, Any?>()
            index++ // '{'
            skipWhitespace()
            if (index < text.length && text[index] == '}') {
                index++
                return map
            }
            while (index < text.length) {
                skipWhitespace()
                if (text[index] != '"') break
                val key = parseString()
                skipWhitespace()
                if (index < text.length && text[index] == ':') index++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (index < text.length && text[index] == ',') {
                    index++
                } else if (index < text.length && text[index] == '}') {
                    index++
                    break
                } else {
                    break
                }
            }
            return map
        }

        private fun parseArray(): List<Any?> {
            val list = mutableListOf<Any?>()
            index++ // '['
            skipWhitespace()
            if (index < text.length && text[index] == ']') {
                index++
                return list
            }
            while (index < text.length) {
                list.add(parseValue())
                skipWhitespace()
                if (index < text.length && text[index] == ',') {
                    index++
                } else if (index < text.length && text[index] == ']') {
                    index++
                    break
                } else {
                    break
                }
            }
            return list
        }

        private fun parseString(): String {
            index++ // opening '"'
            val sb = StringBuilder()
            while (index < text.length) {
                val ch = text[index++]
                if (ch == '"') break
                if (ch == '\\' && index < text.length) {
                    when (val esc = text[index++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (index + 4 <= text.length) {
                                val hex = text.substring(index, index + 4)
                                sb.append(hex.toInt(16).toChar())
                                index += 4
                            }
                        }

                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(ch)
                }
            }
            return sb.toString()
        }

        private fun parseNumber(): Number {
            val start = index
            while (index < text.length && (text[index].isDigit() || text[index] in setOf('-', '+', '.', 'e', 'E'))) {
                index++
            }
            val raw = text.substring(start, index)
            return raw.toLongOrNull() ?: raw.toDoubleOrNull() ?: 0L
        }

        private fun consumeLiteral(literal: String) {
            if (text.startsWith(literal, index)) {
                index += literal.length
            } else {
                index++
            }
        }

        private fun skipWhitespace() {
            while (index < text.length && text[index].isWhitespace()) {
                index++
            }
        }
    }
}