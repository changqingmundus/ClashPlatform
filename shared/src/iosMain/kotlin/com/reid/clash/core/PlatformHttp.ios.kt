package com.reid.clash.core

internal actual suspend fun platformHttpRequest(
    method: String,
    url: String,
    headers: Map<String, String>,
    body: String?
): HttpResult {
    return HttpResult(
        statusCode = 501,
        body = "iOS platform HTTP client not implemented"
    )
}