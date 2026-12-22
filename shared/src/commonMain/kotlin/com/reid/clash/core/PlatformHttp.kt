package com.reid.clash.core

internal data class HttpResult(
    val statusCode: Int,
    val body: String
)

internal expect suspend fun platformHttpRequest(
    method: String,
    url: String,
    headers: Map<String, String>,
    body: String? = null
): HttpResult