package com.reid.clash

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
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

    fun getVersion(): String {
        return request("GET", "/version")
    }

    fun getConfigs(): String {
        return request("GET", "/configs")
    }

    fun getProxies(): String {
        return request("GET", "/proxies")
    }

    fun getProxy(name: String): String {
        return request(
            "GET",
            "/proxies/${encodePath(name)}"
        )
    }

    fun selectProxy(
        groupName: String,
        proxyName: String
    ) {
        val body = JSONObject()
            .put("name", proxyName)
            .toString()

        request(
            method = "PUT",
            path = "/proxies/${encodePath(groupName)}",
            body = body
        )
    }

    fun updateConfig(
        patch: JSONObject
    ): String {
        return request(
            method = "PATCH",
            path = "/configs",
            body = patch.toString()
        )
    }

    fun reloadConfig(
        payload: JSONObject
    ): String {
        return request(
            method = "PUT",
            path = "/configs",
            body = payload.toString()
        )
    }

    fun getConnections(): String {
        return request("GET", "/connections")
    }

    fun closeConnection(id: String) {
        request(
            method = "DELETE",
            path = "/connections/${encodePath(id)}"
        )
    }

    fun healthCheck(): Result<String> {
        return runCatching {
            getVersion()
        }
    }

    private fun encodePath(value: String): String {
        return java.net.URLEncoder
            .encode(value, Charsets.UTF_8.name())
            .replace("+", "%20")
    }
}