package com.reid.clash

import android.content.Context
import java.io.File
import java.io.IOException

/**
 * Android Mihomo 核心控制器。
 *
 * 当前版本负责：
 * 1. 从 APK assets 部署 ARM64 Mihomo 核心。
 * 2. 设置核心可执行权限。
 * 3. 启动 Mihomo 进程。
 * 4. 停止 Mihomo 进程。
 * 5. 检查运行状态。
 * 6. 保存运行日志。
 *
 * 暂不负责：
 * - HTTP API
 * - 流量统计
 * - Android VPNService
 * - 系统代理设置
 */
class AndroidMihomoController(
    context: Context
) {

    companion object {
        private const val CORE_ASSET_NAME = "mihomo-android-arm64-v8"
        private const val CORE_FILE_NAME = "mihomo"
        private const val START_CHECK_DELAY_MS = 1000L
    }

    private val appContext = context.applicationContext

    /**
     * Android 应用私有核心目录：
     *
     * /data/user/0/<package>/files/corecfg/
     */
    val coreDir: File = File(appContext.filesDir, "corecfg")

    /**
     * 部署后的 Mihomo 可执行文件。
     */
    val coreExecutable: File = File(coreDir, CORE_FILE_NAME)

    /**
     * 默认配置文件。
     *
     * 后续会根据用户当前激活的配置文件传入实际路径。
     */
    val defaultConfigFile: File = File(coreDir, "config.yaml")

    /**
     * Mihomo 运行日志。
     */
    val logFile: File = File(coreDir, "mihomo.log")

    /**
     * 当前 Mihomo 进程。
     */
    @Volatile
    private var mihomoProcess: Process? = null

    /**
     * 获取核心部署状态。
     */
    fun isCoreInstalled(): Boolean {
        return coreExecutable.exists() &&
                coreExecutable.isFile &&
                coreExecutable.canExecute()
    }

    /**
     * 获取核心运行状态。
     */
    fun isRunning(): Boolean {
        val process = mihomoProcess ?: return false

        if (!process.isAlive) {
            mihomoProcess = null
            return false
        }

        return true
    }

    /**
     * 部署 Mihomo Android ARM64 核心。
     *
     * 从：
     * assets/mihomo-android-arm64-v8
     *
     * 复制到：
     * files/corecfg/mihomo
     */
    @Synchronized
    fun installCore(): Result<File> {
        return runCatching {
            if (!coreDir.exists() && !coreDir.mkdirs()) {
                throw IOException("无法创建核心目录：${coreDir.absolutePath}")
            }

            val assetSize = appContext.assets
                .open(CORE_ASSET_NAME)
                .use { it.available().toLong() }

            val shouldCopy =
                !coreExecutable.exists() ||
                        coreExecutable.length() != assetSize

            if (shouldCopy) {
                val tempFile = File(coreDir, "$CORE_FILE_NAME.tmp")

                appContext.assets.open(CORE_ASSET_NAME).use { input ->
                    tempFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                if (coreExecutable.exists() && !coreExecutable.delete()) {
                    tempFile.delete()
                    throw IOException("无法替换旧的 Mihomo 核心文件")
                }

                if (!tempFile.renameTo(coreExecutable)) {
                    tempFile.delete()
                    throw IOException("无法完成 Mihomo 核心文件部署")
                }
            }

            // 只允许当前应用用户执行。
            if (!coreExecutable.setExecutable(true, true)) {
                throw IOException("无法设置 Mihomo 核心可执行权限")
            }

            if (!coreExecutable.canExecute()) {
                throw IOException("Mihomo 核心没有可执行权限")
            }

            coreExecutable
        }
    }

    /**
     * 启动 Mihomo。
     *
     * @param configFile Mihomo 配置文件。
     *
     * 默认使用：
     * files/corecfg/config.yaml
     *
     * 后续接入 ProfilesPage 后，将传入当前激活配置文件。
     */
    @Synchronized
    fun startCore(
        configFile: File = defaultConfigFile
    ): Result<Unit> {
        return runCatching {

            if (isRunning()) {
                return@runCatching
            }

            // 确保核心已经部署。
            installCore().getOrThrow()

            if (!configFile.exists() || !configFile.isFile) {
                throw IOException(
                    "找不到 Mihomo 配置文件：${configFile.absolutePath}"
                )
            }

            if (!logFile.parentFile!!.exists() &&
                !logFile.parentFile!!.mkdirs()
            ) {
                throw IOException("无法创建 Mihomo 日志目录")
            }

            // 清理旧日志。
            if (logFile.exists()) {
                logFile.writeText("")
            }

            val command = listOf(
                coreExecutable.absolutePath,
                "-d",
                coreDir.absolutePath,
                "-f",
                configFile.absolutePath
            )

            val process = ProcessBuilder(command)
                .directory(coreDir)
                .redirectErrorStream(true)
                .redirectOutput(logFile)
                .start()

            mihomoProcess = process

            // 等待核心启动并检查是否立即退出。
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
        }
    }

    /**
     * 停止 Mihomo。
     */
    @Synchronized
    fun stopCore(): Result<Unit> {
        return runCatching {

            val process = mihomoProcess

            if (process == null || !process.isAlive) {
                mihomoProcess = null
                return@runCatching
            }

            process.destroy()

            // 等待正常退出。
            val stopped = process.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)

            if (!stopped) {
                process.destroyForcibly()
                process.waitFor()
            }

            mihomoProcess = null
        }
    }

    /**
     * 获取 Mihomo 日志内容。
     */
    fun readLog(): String {
        return runCatching {
            if (logFile.exists()) {
                logFile.readText()
            } else {
                ""
            }
        }.getOrDefault("")
    }

    /**
     * 获取核心文件大小。
     */
    fun getCoreSize(): Long {
        return if (coreExecutable.exists()) {
            coreExecutable.length()
        } else {
            0L
        }
    }
}