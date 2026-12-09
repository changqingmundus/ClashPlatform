package com.reid.clash.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class WindowsMihomoController(
    private val coreDir: File = File("corecfg"),
    private val coreExe: File = File("corecfg/mihomo.exe"),
    private val configFile: File = File("corecfg/config.yaml"),
    private val proxyServer: String = "127.0.0.1:7890"
) {
    private var process: Process? = null

    fun isRunning(): Boolean = process?.isAlive == true

    suspend fun startCore(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (isRunning()) return@withContext Result.success(Unit)
            if (!coreExe.exists()) {
                return@withContext Result.failure(IllegalStateException("未找到 ${coreExe.path}"))
            }

            val args = mutableListOf(coreExe.absolutePath, "-d", coreDir.absolutePath)
            if (configFile.exists()) {
                args += listOf("-f", configFile.absolutePath)
            }

            process = ProcessBuilder(args)
                .directory(coreDir)
                .redirectErrorStream(true)
                .start()

            Thread.sleep(500)
            if (process?.isAlive == true) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("mihomo 启动后立即退出，请检查配置文件"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun stopCore(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            process?.destroyForcibly()
            process = null
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setSystemProxy(enabled: Boolean): Result<Unit> {
        return WindowsSystemProxy.setEnabled(enabled = enabled, proxyServer = proxyServer)
    }
}