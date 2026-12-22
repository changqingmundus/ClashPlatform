package com.reid.clash.core

import java.net.HttpURLConnection
import java.net.URL

internal actual suspend fun platformHttpRequest(
    method: String,
    url: String,
    headers: Map<String, String>,
    body: String?
): HttpResult {
    val connection = URL(url).openConnection() as HttpURLConnection

    try {
        connection.requestMethod = method
        connection.connectTimeout = 4000
        connection.readTimeout = 6000

        headers.forEach { (key, value) ->
            connection.setRequestProperty(key, value)
        }

        if (body != null) {
            connection.doOutput = true
            connection.outputStream.use { out ->
                out.write(body.toByteArray(Charsets.UTF_8))
            }
        }

        val code = connection.responseCode
        val stream = if (code in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream
        }

        val responseBody = stream
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            .orEmpty()

        return HttpResult(code, responseBody)
    } finally {
        connection.disconnect()
    }
}