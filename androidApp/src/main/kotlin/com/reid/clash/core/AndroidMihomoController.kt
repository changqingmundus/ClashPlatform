package com.reid.clash

import android.content.Context
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class AndroidMihomoController(
    context: Context
) {
    companion object {
        private const val CORE_FILE_NAME = "libmihomo.so"
        private const val START_CHECK_DELAY_MS = 1000L
    }

    private val appContext = context.applicationContext

    val coreDir: File =
        File(appContext.filesDir, "corecfg")

    val coreExecutable: File =
        File(
            appContext.applicationInfo.nativeLibraryDir,
            CORE_FILE_NAME
        )

    val defaultConfigFile: File =
        File(coreDir, "config.yaml")

    val runtimeConfigFile: File =
        File(coreDir, "runtime.generated.yaml")

    val logFile: File =
        File(coreDir, "mihomo.log")

    val debugLogFile: File =
        File(appContext.filesDir, "mihomo_debug.txt")

    private val runtimeConfigGenerator =
        RuntimeConfigGenerator(coreDir)

    @Volatile
    private var mihomoProcess: Process? = null

    private fun writeDebugLog(message: String) {
        runCatching {
            debugLogFile.appendText(
                "${System.currentTimeMillis()} $message\n"
            )
        }
    }

    fun isCoreInstalled(): Boolean {
        return coreExecutable.exists() &&
            coreExecutable.isFile &&
            coreExecutable.canExecute()
    }

    fun isRunning(): Boolean {
        val process = mihomoProcess ?: return false

        if (!process.isAlive) {
            mihomoProcess = null
            return false
        }

        return true
    }

    @Synchronized
    fun installCore(): Result<File> {
        return runCatching {
            writeDebugLog("开始检查 Mihomo 核心")
            writeDebugLog(
                "nativeLibraryDir=" +
                    appContext.applicationInfo.nativeLibraryDir
            )
            writeDebugLog(
                "corePath=${coreExecutable.absolutePath}"
            )
            writeDebugLog(
                "exists=${coreExecutable.exists()}"
            )
            writeDebugLog(
                "isFile=${coreExecutable.isFile}"
            )
            writeDebugLog(
                "canExecute=${coreExecutable.canExecute()}"
            )

            if (!coreExecutable.exists()) {
                throw IOException(
                    "找不到 Mihomo 核心：${coreExecutable.absolutePath}"
                )
            }

            if (!coreExecutable.isFile) {
                throw IOException(
                    "Mihomo 核心不是文件：${coreExecutable.absolutePath}"
                )
            }

            if (!coreExecutable.canExecute()) {
                throw IOException(
                    "Mihomo 核心没有执行权限：${coreExecutable.absolutePath}"
                )
            }

            writeDebugLog(
                "核心检查成功，size=${coreExecutable.length()}"
            )

            coreExecutable
        }.onFailure { error ->
            writeDebugLog(
                "核心检查失败：${error.stackTraceToString()}"
            )
        }
    }

    fun generateRuntimeConfig(
        sourceConfig: File
    ): Result<File> {
        return runCatching {
            val generated = runtimeConfigGenerator.generate(
                sourceConfig = sourceConfig,
                externalController = "127.0.0.1:9090",
                mixedPort = 7890,
                mode = "rule"
            )

            writeDebugLog(
                "运行配置已生成：${generated.absolutePath}"
            )

            generated
        }.onFailure { error ->
            writeDebugLog(
                "生成运行配置失败：${error.stackTraceToString()}"
            )
        }
    }

    @Synchronized
    fun startCore(
        configFile: File = defaultConfigFile
    ): Result<Unit> {
        return runCatching {
            writeDebugLog("开始启动 Mihomo")
            writeDebugLog(
                "原始配置路径=${configFile.absolutePath}"
            )

            if (isRunning()) {
                writeDebugLog("Mihomo 已经在运行")
                return@runCatching
            }

            installCore().getOrThrow()

            if (!coreDir.exists() && !coreDir.mkdirs()) {
                throw IOException(
                    "无法创建核心目录：${coreDir.absolutePath}"
                )
            }

            if (!configFile.exists() || !configFile.isFile) {
                throw IOException(
                    "找不到原始配置文件：${configFile.absolutePath}"
                )
            }

            val runtimeConfig =
                generateRuntimeConfig(configFile).getOrThrow()

            if (!runtimeConfig.exists() || !runtimeConfig.isFile) {
                throw IOException(
                    "运行配置文件不存在：${runtimeConfig.absolutePath}"
                )
            }

            writeDebugLog(
                "运行配置路径=${runtimeConfig.absolutePath}"
            )

            if (logFile.exists()) {
                logFile.writeText("")
            }

            val command = listOf(
                coreExecutable.absolutePath,
                "-d",
                coreDir.absolutePath,
                "-f",
                runtimeConfig.absolutePath
            )

            writeDebugLog(
                "启动命令=${command.joinToString(" ")}"
            )

            val process = ProcessBuilder(command)
                .directory(coreDir)
                .redirectErrorStream(true)
                .redirectOutput(logFile)
                .start()

            mihomoProcess = process

            writeDebugLog("ProcessBuilder 启动成功")
            writeDebugLog(
                "processAlive=${process.isAlive}"
            )

            Thread.sleep(START_CHECK_DELAY_MS)

            if (!process.isAlive) {
                mihomoProcess = null

                val logContent = runCatching {
                    logFile.readText()
                }.getOrDefault("")

                throw IOException(
                    "Mihomo 启动失败。\n$logContent"
                )
            }

            writeDebugLog("Mihomo 启动成功")
        }.onFailure { error ->
            writeDebugLog(
                "启动失败：${error.stackTraceToString()}"
            )
        }
    }

    @Synchronized
    fun stopCore(): Result<Unit> {
        return runCatching {
            val process = mihomoProcess

            if (process == null || !process.isAlive) {
                mihomoProcess = null
                return@runCatching
            }

            process.destroy()

            val stopped = process.waitFor(
                3,
                TimeUnit.SECONDS
            )

            if (!stopped) {
                process.destroyForcibly()
                process.waitFor()
            }

            mihomoProcess = null
            writeDebugLog("Mihomo 已停止")
        }.onFailure { error ->
            writeDebugLog(
                "停止失败：${error.stackTraceToString()}"
            )
        }
    }

    fun readLog(): String {
        return runCatching {
            if (logFile.exists()) {
                logFile.readText(Charsets.UTF_8)
            } else {
                ""
            }
        }.getOrDefault("")
    }

    fun getCoreSize(): Long {
        return if (coreExecutable.exists()) {
            coreExecutable.length()
        } else {
            0L
        }
    }
}