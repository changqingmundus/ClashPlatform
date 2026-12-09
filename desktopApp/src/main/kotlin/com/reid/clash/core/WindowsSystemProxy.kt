package com.reid.clash.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object WindowsSystemProxy {
    private const val REG_PATH = """HKCU\Software\Microsoft\Windows\CurrentVersion\Internet Settings"""

    suspend fun setEnabled(enabled: Boolean, proxyServer: String = "127.0.0.1:7890"): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val enableValue = if (enabled) "1" else "0"
                val code1 = ProcessBuilder(
                    "reg", "add", REG_PATH,
                    "/v", "ProxyEnable", "/t", "REG_DWORD", "/d", enableValue, "/f"
                ).start().waitFor()

                if (code1 != 0) {
                    return@withContext Result.failure(IllegalStateException("设置 ProxyEnable 失败"))
                }

                if (enabled) {
                    val code2 = ProcessBuilder(
                        "reg", "add", REG_PATH,
                        "/v", "ProxyServer", "/t", "REG_SZ", "/d", proxyServer, "/f"
                    ).start().waitFor()

                    if (code2 != 0) {
                        return@withContext Result.failure(IllegalStateException("设置 ProxyServer 失败"))
                    }
                }

                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}