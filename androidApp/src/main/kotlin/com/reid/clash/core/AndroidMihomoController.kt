package com.reid.clash.core

import android.content.Context
import com.reid.clash.core.AndroidTrafficSampler
import com.reid.clash.core.TrafficSample
import com.reid.clash.main.pages.PersistentTrafficStats
import com.reid.clash.main.pages.RealtimeTrafficSpeeds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class AndroidMihomoController(
    context: Context
) {
    companion object {
        private const val CORE_FILE_NAME = "libmihomo.so"
        private const val CONTROLLER_HOST = "127.0.0.1"
        private const val CONTROLLER_PORT = 9090
        private const val HTTP_TIMEOUT_MS = 800
    }

    private val appContext = context.applicationContext

    val coreDir = File(appContext.filesDir, "corecfg")

    val coreExecutable = File(
        appContext.applicationInfo.nativeLibraryDir,
        CORE_FILE_NAME
    )

    val defaultConfigFile = File(coreDir, "config.yaml")

    val runtimeConfigFile = File(
        coreDir,
        "runtime.generated.yaml"
    )

    val logFile = File(coreDir, "mihomo.log")

    val debugLogFile = File(
        appContext.filesDir,
        "mihomo_debug.txt"
    )

    private val runtimeConfigGenerator =
        RuntimeConfigGenerator(coreDir)

    private val trafficSampler = AndroidTrafficSampler()

    private fun writeDebugLog(message: String) {
        runCatching {
            debugLogFile.appendText(
                "${System.currentTimeMillis()} $message\n"
            )
        }
    }

    private fun readLogSafely(): String {
        return runCatching {
            if (logFile.exists()) {
                logFile.readText(Charsets.UTF_8)
            } else {
                ""
            }
        }.getOrDefault("")
    }

    private fun isControllerReady(): Boolean {
        return runCatching {
            val connection =
                URL("http://$CONTROLLER_HOST:$CONTROLLER_PORT/version")
                    .openConnection() as HttpURLConnection

            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = HTTP_TIMEOUT_MS
                connection.readTimeout = HTTP_TIMEOUT_MS
                connection.useCaches = false
                connection.connect()
                connection.responseCode in 100..599
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(false)
    }

    suspend fun sampleRealTraffic(mode: String): TrafficSample =
        withContext(Dispatchers.IO) {
            runCatching {
                trafficSampler.sample(mode)
            }.getOrElse {
                TrafficSample(
                    speeds = RealtimeTrafficSpeeds(),
                    deltaStats = PersistentTrafficStats(),
                    activeConnections = 0L,
                    activeConnectionsList = emptyList(),
                    externalRefsList = emptyList()
                )
            }
        }

    fun resetTrafficSampler() {
        trafficSampler.reset()
    }

    fun isCoreInstalled(): Boolean {
        return coreExecutable.exists() &&
            coreExecutable.isFile &&
            coreExecutable.canExecute()
    }

    fun isRunning(): Boolean {
        return MihomoVpnService.currentTunFd >= 0 &&
            isControllerReady()
    }

    fun installCore(): Result<File> {
        return runCatching {
            writeDebugLog("检查核心：${coreExecutable.absolutePath}")

            if (!coreExecutable.exists()) {
                throw IOException("找不到 Mihomo 核心：${coreExecutable.absolutePath}")
            }
            if (!coreExecutable.isFile) {
                throw IOException("Mihomo 核心不是文件：${coreExecutable.absolutePath}")
            }
            if (!coreExecutable.canExecute()) {
                throw IOException("Mihomo 核心没有执行权限：${coreExecutable.absolutePath}")
            }

            writeDebugLog("核心检查成功，大小=${coreExecutable.length()}")
            coreExecutable
        }.onFailure { error ->
            writeDebugLog("核心检查失败：${error.stackTraceToString()}")
        }
    }

    fun generateRuntimeConfig(
        sourceConfig: File
    ): Result<File> {
        return runCatching {
            if (!sourceConfig.exists() || !sourceConfig.isFile) {
                throw IOException("原始配置不存在：${sourceConfig.absolutePath}")
            }

            val generated = runtimeConfigGenerator.generate(
                sourceConfig = sourceConfig,
                externalController = "$CONTROLLER_HOST:$CONTROLLER_PORT",
                mixedPort = 7893,
                mode = "rule"
            )

            writeDebugLog("运行配置已生成：${generated.absolutePath}")
            generated
        }.onFailure { error ->
            writeDebugLog("生成运行配置失败：${error.stackTraceToString()}")
        }
    }

    fun startCore(
        configFile: File = defaultConfigFile
    ): Result<Unit> {
        return runCatching {
            installCore().getOrThrow()
            generateRuntimeConfig(configFile).getOrThrow()
            writeDebugLog("运行配置准备完成：${runtimeConfigFile.absolutePath}")
        }.onFailure { error ->
            writeDebugLog("准备核心失败：${error.stackTraceToString()}")
        }
    }

    fun stopCore(): Result<Unit> {
        trafficSampler.reset()
        return runCatching {
            NativeMihomoBridge.stop()
            writeDebugLog("已请求停止 Mihomo Go 引擎")
        }.onFailure { error ->
            writeDebugLog("停止 Mihomo 失败：${error.stackTraceToString()}")
        }
    }

    fun readLog(): String = readLogSafely()

    fun getCoreSize(): Long {
        return if (coreExecutable.exists()) coreExecutable.length() else 0L
    }
}