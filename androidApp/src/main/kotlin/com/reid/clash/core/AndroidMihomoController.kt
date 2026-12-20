package com.reid.clash

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class AndroidMihomoController(
    context: Context
) {
    companion object {
        private const val CORE_FILE_NAME =
            "libmihomo.so"

        private const val CONTROLLER_HOST =
            "127.0.0.1"

        private const val CONTROLLER_PORT =
            9090

        private const val START_CHECK_DELAY_MS =
            500L

        private const val START_TIMEOUT_MS =
            10_000L

        private const val HTTP_CONNECT_TIMEOUT_MS =
            800

        private const val HTTP_READ_TIMEOUT_MS =
            800

        private const val MIHOMO_TUN_FD =
            126
    }

    private val appContext =
        context.applicationContext

    val coreDir: File =
        File(
            appContext.filesDir,
            "corecfg"
        )

    val coreExecutable: File =
        File(
            appContext.applicationInfo
                .nativeLibraryDir,
            CORE_FILE_NAME
        )

    val defaultConfigFile: File =
        File(
            coreDir,
            "config.yaml"
        )

    val runtimeConfigFile: File =
        File(
            coreDir,
            "runtime.generated.yaml"
        )

    val logFile: File =
        File(
            coreDir,
            "mihomo.log"
        )

    val debugLogFile: File =
        File(
            appContext.filesDir,
            "mihomo_debug.txt"
        )

    private val runtimeConfigGenerator =
        RuntimeConfigGenerator(coreDir)

    @Volatile
    private var mihomoPid: Int = -1

    private fun writeDebugLog(
        message: String
    ) {
        runCatching {
            debugLogFile.appendText(
                "${System.currentTimeMillis()} " +
                    "$message\n"
            )
        }
    }

    private fun readLogSafely(): String {
        return runCatching {
            if (logFile.exists()) {
                logFile.readText(
                    Charsets.UTF_8
                )
            } else {
                ""
            }
        }.getOrDefault("")
    }

    private fun buildStartupError(
        title: String,
        logContent: String
    ): String {
        val cleanLog =
            logContent.trim()

        return if (cleanLog.isEmpty()) {
            title
        } else {
            "$title\n\n核心日志：\n$cleanLog"
        }
    }

    private fun isControllerReady(): Boolean {
        return runCatching {
            val url =
                URL(
                    "http://$CONTROLLER_HOST:" +
                        "$CONTROLLER_PORT/version"
                )

            val connection =
                url.openConnection()
                    as HttpURLConnection

            try {
                connection.requestMethod =
                    "GET"

                connection.connectTimeout =
                    HTTP_CONNECT_TIMEOUT_MS

                connection.readTimeout =
                    HTTP_READ_TIMEOUT_MS

                connection.useCaches =
                    false

                connection.connect()

                val responseCode =
                    connection.responseCode

                writeDebugLog(
                    "控制接口响应码=$responseCode"
                )

                /*
                 * 只要有 HTTP 响应，就表示 9090
                 * 已经成功监听。
                 */
                responseCode in 100..599
            } finally {
                connection.disconnect()
            }
        }.getOrElse { error ->
            writeDebugLog(
                "控制接口尚未就绪：" +
                    "${error.message}"
            )

            false
        }
    }

    private fun waitForCoreReady(
        pid: Int
    ) {
        val startTime =
            System.currentTimeMillis()

        while (true) {
            val alive =
                runCatching {
                    NativeMihomoBridge
                        .nativeIsAlive(pid)
                }.getOrDefault(false)

            if (!alive) {
                val logContent =
                    readLogSafely()

                mihomoPid = -1

                throw IOException(
                    buildStartupError(
                        "Mihomo 启动后立即退出",
                        logContent
                    )
                )
            }

            if (isControllerReady()) {
                writeDebugLog(
                    "Mihomo 启动成功，" +
                        "9090 控制接口可连接"
                )
                return
            }

            val elapsed =
                System.currentTimeMillis() -
                    startTime

            if (elapsed >= START_TIMEOUT_MS) {
                val logContent =
                    readLogSafely()

                runCatching {
                    NativeMihomoBridge
                        .nativeStop(pid)
                }

                mihomoPid = -1

                throw IOException(
                    buildStartupError(
                        "Mihomo 启动超时，" +
                            "9090 控制接口无法连接",
                        logContent
                    )
                )
            }

            Thread.sleep(
                START_CHECK_DELAY_MS
            )
        }
    }

    fun isCoreInstalled(): Boolean {
        return coreExecutable.exists() &&
            coreExecutable.isFile &&
            coreExecutable.canExecute()
    }

    fun isRunning(): Boolean {
        val pid =
            mihomoPid

        if (pid <= 0) {
            return false
        }

        val alive =
            runCatching {
                NativeMihomoBridge
                    .nativeIsAlive(pid)
            }.getOrDefault(false)

        if (!alive) {
            mihomoPid = -1
        }

        return alive
    }

    @Synchronized
    fun installCore(): Result<File> {
        return runCatching {
            writeDebugLog(
                "开始检查 Mihomo 核心"
            )

            writeDebugLog(
                "nativeLibraryDir=" +
                    appContext.applicationInfo
                        .nativeLibraryDir
            )

            writeDebugLog(
                "corePath=" +
                    coreExecutable.absolutePath
            )

            writeDebugLog(
                "exists=" +
                    coreExecutable.exists()
            )

            writeDebugLog(
                "isFile=" +
                    coreExecutable.isFile
            )

            writeDebugLog(
                "canExecute=" +
                    coreExecutable.canExecute()
            )

            if (!coreExecutable.exists()) {
                throw IOException(
                    "找不到 Mihomo 核心：" +
                        coreExecutable.absolutePath
                )
            }

            if (!coreExecutable.isFile) {
                throw IOException(
                    "Mihomo 核心不是文件：" +
                        coreExecutable.absolutePath
                )
            }

            if (!coreExecutable.canExecute()) {
                throw IOException(
                    "Mihomo 核心没有执行权限：" +
                        coreExecutable.absolutePath
                )
            }

            writeDebugLog(
                "核心检查成功，" +
                    "size=${coreExecutable.length()}"
            )

            coreExecutable
        }.onFailure { error ->
            writeDebugLog(
                "核心检查失败：" +
                    error.stackTraceToString()
            )
        }
    }

    fun generateRuntimeConfig(
        sourceConfig: File
    ): Result<File> {
        return runCatching {
            val generated =
                runtimeConfigGenerator.generate(
                    sourceConfig =
                        sourceConfig,
                    externalController =
                        "$CONTROLLER_HOST:" +
                            "$CONTROLLER_PORT",
                    mixedPort = 7893,
                    mode = "rule"
                )

            writeDebugLog(
                "运行配置已生成：" +
                    generated.absolutePath
            )

            generated
        }.onFailure { error ->
            writeDebugLog(
                "生成运行配置失败：" +
                    error.stackTraceToString()
            )
        }
    }

    @Synchronized
    fun startCore(
        configFile: File = defaultConfigFile,
        tunFd: Int =
            MihomoVpnService.currentTunFd
    ): Result<Unit> {
        return runCatching {
            writeDebugLog(
                "开始启动 Mihomo"
            )

            writeDebugLog(
                "原始配置路径=" +
                    configFile.absolutePath
            )

            writeDebugLog(
                "VPN tunFd=$tunFd"
            )

            if (tunFd < 0) {
                throw IOException(
                    "VPN 尚未建立，TUN fd 无效：$tunFd"
                )
            }

            if (isRunning()) {
                if (isControllerReady()) {
                    writeDebugLog(
                        "Mihomo 已经在运行，" +
                            "9090 控制接口正常"
                    )
                    return@runCatching
                }

                writeDebugLog(
                    "Mihomo 进程存在但 9090 无法连接，" +
                        "准备重启"
                )

                stopCore()
            }

            installCore().getOrThrow()

            if (!coreDir.exists() &&
                !coreDir.mkdirs()
            ) {
                throw IOException(
                    "无法创建核心目录：" +
                        coreDir.absolutePath
                )
            }

            if (!configFile.exists() ||
                !configFile.isFile
            ) {
                throw IOException(
                    "找不到原始配置文件：" +
                        configFile.absolutePath
                )
            }

            val runtimeConfig =
                generateRuntimeConfig(
                    configFile
                ).getOrThrow()

            if (!runtimeConfig.exists() ||
                !runtimeConfig.isFile
            ) {
                throw IOException(
                    "运行配置文件不存在：" +
                        runtimeConfig.absolutePath
                )
            }

            writeDebugLog(
                "运行配置路径=" +
                    runtimeConfig.absolutePath
            )

            if (logFile.exists()) {
                logFile.writeText("")
            }

            val pid =
                NativeMihomoBridge.nativeStart(
                    executablePath =
                        coreExecutable.absolutePath,
                    workingDirectory =
                        coreDir.absolutePath,
                    configPath =
                        runtimeConfig.absolutePath,
                    tunFd = tunFd
                )

            if (pid <= 0) {
                throw IOException(
                    "Native Mihomo 启动失败，pid=$pid"
                )
            }

            mihomoPid = pid

            writeDebugLog(
                "Native Mihomo 启动成功，" +
                    "pid=$pid，tunFd=$tunFd"
            )

            waitForCoreReady(pid)

            writeDebugLog(
                "Mihomo 核心和 9090 控制接口均已就绪"
            )
        }.onFailure { error ->
            mihomoPid = -1

            writeDebugLog(
                "启动失败：" +
                    error.stackTraceToString()
            )
        }
    }

    @Synchronized
    fun stopCore(): Result<Unit> {
        return runCatching {
            val pid =
                mihomoPid

            if (pid > 0) {
                writeDebugLog(
                    "开始停止 Mihomo，pid=$pid"
                )

                NativeMihomoBridge
                    .nativeStop(pid)
            }

            mihomoPid = -1

            writeDebugLog(
                "Mihomo 已停止"
            )
        }.onFailure { error ->
            writeDebugLog(
                "停止失败：" +
                    error.stackTraceToString()
            )
        }
    }

    fun readLog(): String {
        return readLogSafely()
    }

    fun getCoreSize(): Long {
        return if (coreExecutable.exists()) {
            coreExecutable.length()
        } else {
            0L
        }
    }
}