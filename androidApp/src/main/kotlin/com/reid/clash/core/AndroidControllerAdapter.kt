package com.reid.clash

import java.io.File

/**
 * Android Mihomo 控制器适配器。
 *
 * 负责：
 * 1. 对外提供统一的核心启动、停止接口。
 * 2. 管理当前使用的配置文件。
 * 3. 转换控制器返回结果。
 * 4. 为后续接入 App() 回调提供统一入口。
 *
 * 注意：
 * Android 系统代理和 VPN 功能不能直接复用桌面端实现。
 */
class AndroidControllerAdapter(
    private val controller: AndroidMihomoController
) {

    /**
     * 当前激活的配置文件。
     */
    private var activeConfigFile: File? = null

    /**
     * 当前 Mihomo 是否运行。
     */
    fun isRunning(): Boolean {
        return controller.isRunning()
    }

    /**
     * 是否已经部署 Mihomo 核心。
     */
    fun isCoreInstalled(): Boolean {
        return controller.isCoreInstalled()
    }

    /**
     * 部署 Mihomo 核心。
     */
    fun installCore(): Result<String> {
        return controller.installCore().map {
            "Mihomo Android ARM64 核心部署成功"
        }
    }

    /**
     * 设置当前激活配置文件。
     */
    fun setActiveConfigFile(filePath: String?): Result<Unit> {
        return runCatching {
            if (filePath.isNullOrBlank()) {
                activeConfigFile = null
                return@runCatching
            }

            val file = File(filePath)

            if (!file.exists() || !file.isFile) {
                throw IllegalArgumentException(
                    "配置文件不存在：${file.absolutePath}"
                )
            }

            activeConfigFile = file
        }
    }

    /**
     * 获取当前激活配置文件。
     */
    fun getActiveConfigFile(): File? {
        return activeConfigFile
    }

    /**
     * 启动 Mihomo。
     *
     * 优先使用当前激活配置文件；
     * 如果尚未设置，则使用控制器默认配置。
     */
    fun startCore(): Result<Unit> {
        val configFile = activeConfigFile

        return if (configFile != null) {
            controller.startCore(configFile)
        } else {
            controller.startCore()
        }
    }

    /**
     * 停止 Mihomo。
     */
    fun stopCore(): Result<Unit> {
        return controller.stopCore()
    }

    /**
     * 读取 Mihomo 日志。
     */
    fun readLog(): String {
        return controller.readLog()
    }

    /**
     * 获取 Mihomo 核心文件大小。
     */
    fun getCoreSize(): Long {
        return controller.getCoreSize()
    }

    /**
     * Android 暂不支持直接修改系统全局代理。
     *
     * 后续通过 Android VPNService 实现代理接管。
     */
    fun setSystemProxyEnabled(enabled: Boolean): Result<String> {
        return Result.failure(
            UnsupportedOperationException(
                "Android 系统代理功能尚未实现，请等待 VPNService 接入。"
            )
        )
    }

    /**
     * Android VPN 功能暂未实现。
     */
    fun setTunEnabled(enabled: Boolean): Result<String> {
        return Result.failure(
            UnsupportedOperationException(
                "Android VPNService 尚未实现，暂时无法启用 TUN。"
            )
        )
    }

    private val mihomoApi = MihomoHttpApi(
        baseUrl = "http://127.0.0.1:9090",
        secret = null
    )

    fun checkMihomoApi(): Result<String> {
        return mihomoApi.healthCheck()
    }

    fun getMihomoVersion(): Result<String> {
        return runCatching {
            mihomoApi.getVersion()
        }
    }

    fun getProxies(): Result<String> {
        return runCatching {
            mihomoApi.getProxies()
        }
    }

    fun selectProxy(
        groupName: String,
        proxyName: String
    ): Result<Unit> {
        return runCatching {
            mihomoApi.selectProxy(groupName, proxyName)
        }
    }

    fun updateConfig(
        patch: org.json.JSONObject
    ): Result<String> {
        return runCatching {
            mihomoApi.updateConfig(patch)
        }
    }

    fun setMode(mode: String): Result<Unit> {
        return runCatching {
            val modeValue = when (mode) {
                "规则", "Rule" -> "rule"
                "全局", "Global" -> "global"
                "直连", "Direct" -> "direct"
                else -> mode.lowercase()
            }

            mihomoApi.updateConfig(
                org.json.JSONObject()
                    .put("mode", modeValue)
            )
        }
    }

    fun setDnsEnabled(enabled: Boolean): Result<Unit> {
        return runCatching {
            mihomoApi.updateConfig(
                org.json.JSONObject()
                    .put(
                        "dns",
                        org.json.JSONObject()
                            .put("enable", enabled)
                    )
            )
        }
    }

    fun setHttpSocksEnabled(enabled: Boolean): Result<Unit> {
        return runCatching {
            mihomoApi.updateConfig(
                org.json.JSONObject()
                    .put("mixed-port", if (enabled) 7890 else 0)
            )
        }
    }

    fun setExternalControllerEnabled(enabled: Boolean): Result<Unit> {
        return runCatching {
            mihomoApi.updateConfig(
                org.json.JSONObject()
                    .put(
                        "external-controller",
                        if (enabled) "127.0.0.1:9090" else ""
                    )
            )
        }
    }
}