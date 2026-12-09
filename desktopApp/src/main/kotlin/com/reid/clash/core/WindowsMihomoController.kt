
package com.reid.clash.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

class WindowsMihomoController(
    private val proxyServer: String = "127.0.0.1:7890"
) {
    // 根据实际文件位置自动寻找 corecfg
    private val coreDir: File = findCoreDirectory()

    private val coreExe = File(coreDir, "mihomo.exe")
    private val configFile = File(coreDir, "config.yaml")
    private val logFile = File(coreDir, "mihomo.log")

    private var process: Process? = null

    companion object {
        private fun findCoreDirectory(): File {
            val workingDir = File(System.getProperty("user.dir")).canonicalFile

            val candidates = listOf(
                File(workingDir, "corecfg"),
                File(workingDir, "../corecfg"),
                File(workingDir, "../../corecfg"),
                File(workingDir, "desktopApp/corecfg")
            ).map { it.canonicalFile }

            // 优先选择真正包含 mihomo.exe 的目录
            return candidates.firstOrNull {
                File(it, "mihomo.exe").isFile
            } ?: candidates.first()
        }
    }

    fun isRunning(): Boolean {
        return process?.isAlive == true
    }

    suspend fun startCore(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            println("[Mihomo] Working directory: ${System.getProperty("user.dir")}")
            println("[Mihomo] Core directory: ${coreDir.absolutePath}")
            println("[Mihomo] Executable: ${coreExe.absolutePath}")
            println("[Mihomo] Config: ${configFile.absolutePath}")

            if (isRunning()) {
                println("[Mihomo] Core is already running")
                return@withContext Result.success(Unit)
            }

            if (!coreDir.isDirectory) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Core directory not found: ${coreDir.absolutePath}"
                    )
                )
            }

            if (!coreExe.isFile) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Mihomo executable not found: ${coreExe.absolutePath}"
                    )
                )
            }

            if (!configFile.isFile) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Config file not found: ${configFile.absolutePath}"
                    )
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

            println("[Mihomo] Core started successfully")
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
            println("[Mihomo] Core stopped")

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setSystemProxy(enabled: Boolean): Result<Unit> {
        return WindowsSystemProxy.setEnabled(
            enabled = enabled,
            proxyServer = proxyServer
        )
    }
}
