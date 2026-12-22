package com.reid.clash

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

class MihomoHttpApi(
    private val baseUrl: String = "http://127.0.0.1:9090",
    private val secret: String? = null
) {
    private fun request(
        method: String,
        path: String,
        body: String? = null
    ): String {
        // Android 的 HttpURLConnection 不支持 PATCH，走原始 Socket
        if (method.equals("PATCH", ignoreCase = true)) {
            return patchViaSocket(path, body.orEmpty())
        }

        val connection = URL("$baseUrl$path")
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = method
            connection.connectTimeout = 5_000
            connection.readTimeout = 10_000
            connection.doInput = true

            secret
                ?.takeIf { it.isNotBlank() }
                ?.let {
                    connection.setRequestProperty(
                        "Authorization",
                        "Bearer $it"
                    )
                }

            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty(
                    "Content-Type",
                    "application/json"
                )

                connection.outputStream.use { output ->
                    output.write(body.toByteArray(Charsets.UTF_8))
                }
            }

            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val response = stream?.bufferedReader()?.use {
                it.readText()
            }.orEmpty()

            if (statusCode !in 200..299) {
                throw IOException(
                    "Mihomo API 请求失败：HTTP $statusCode\n$response"
                )
            }

            return response
        } finally {
            connection.disconnect()
        }
    }

    private fun patchViaSocket(path: String, body: String): String {
        val uri = URL("$baseUrl$path")
        val host = uri.host
        val port = if (uri.port > 0) uri.port else 80
        val fullPath = (uri.path.ifBlank { "/" }) +
            (if (uri.query != null) "?${uri.query}" else "")
        val bodyBytes = body.toByteArray(Charsets.UTF_8)

        Socket().use { socket ->
            socket.connect(InetSocketAddress(host, port), 5_000)
            socket.soTimeout = 10_000

            val header = buildString {
                append("PATCH $fullPath HTTP/1.1\r\n")
                append("Host: $host:$port\r\n")
                if (!secret.isNullOrBlank()) {
                    append("Authorization: Bearer $secret\r\n")
                }
                append("Content-Type: application/json; charset=utf-8\r\n")
                append("Content-Length: ${bodyBytes.size}\r\n")
                append("Connection: close\r\n")
                append("\r\n")
            }

            val out = socket.getOutputStream()
            out.write(header.toByteArray(Charsets.UTF_8))
            out.write(bodyBytes)
            out.flush()

            val raw = socket.getInputStream()
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }

            val splitIdx = raw.indexOf("\r\n\r\n")
            val headerPart = if (splitIdx >= 0) raw.substring(0, splitIdx) else raw
            val bodyPart = if (splitIdx >= 0) raw.substring(splitIdx + 4) else ""

            val statusLine = headerPart.lineSequence().firstOrNull().orEmpty()
            val code = statusLine.split(" ").getOrNull(1)?.toIntOrNull() ?: 0

            if (code !in 200..299) {
                throw IOException("Mihomo API 请求失败：HTTP $code\n$bodyPart")
            }

            return bodyPart
        }
    }

    fun getVersion(): String = request("GET", "/version")
    fun getConfigs(): String = request("GET", "/configs")
    fun getProxies(): String = request("GET", "/proxies")
    fun getProxy(name: String): String = request("GET", "/proxies/${encodePath(name)}")

    fun getProxyDelay(
        proxyName: String,
        url: String = "http://www.gstatic.com/generate_204",
        timeout: Int = 3000
    ): String {
        val encodedUrl = java.net.URLEncoder.encode(
            url,
            Charsets.UTF_8.name()
        )
        return request(
            "GET",
            "/proxies/${encodePath(proxyName)}/delay?timeout=$timeout&url=$encodedUrl"
        )
    }

    fun selectProxy(groupName: String, proxyName: String) {
        val body = JSONObject().put("name", proxyName).toString()
        request("PUT", "/proxies/${encodePath(groupName)}", body)
    }

    fun updateConfig(patch: JSONObject): String =
        request("PATCH", "/configs", patch.toString())

    fun reloadConfig(payload: JSONObject): String =
        request("PUT", "/configs", payload.toString())

    fun getConnections(): String = request("GET", "/connections")

    fun closeConnection(id: String) {
        request("DELETE", "/connections/${encodePath(id)}")
    }

    fun healthCheck(): Result<String> = runCatching { getVersion() }

    private fun encodePath(value: String): String =
        java.net.URLEncoder.encode(value, Charsets.UTF_8.name())
            .replace("+", "%20")
}