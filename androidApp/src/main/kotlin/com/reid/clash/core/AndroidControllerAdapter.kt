package com.reid.clash

import android.content.Context
import android.content.Intent
import java.io.File

class AndroidControllerAdapter(
    private val context: Context,
    private val controller: AndroidMihomoController
) {
    private var activeConfigFile: File? = null

    private val appContext =
        context.applicationContext

    private val mihomoApi =
        MihomoHttpApi(
            baseUrl = "http://127.0.0.1:9090",
            secret = null
        )

    fun isRunning(): Boolean {
        return controller.isRunning()
    }

    fun isCoreInstalled(): Boolean {
        return controller.isCoreInstalled()
    }

    fun installCore(): Result<String> {
        return controller.installCore().map {
            "Mihomo Android ARM64 核心部署成功"
        }
    }

    fun setActiveConfigFile(
        filePath: String?
    ): Result<Unit> {
        return runCatching {
            if (filePath.isNullOrBlank()) {
                activeConfigFile = null
                return@runCatching
            }

            val file =
                File(filePath)

            if (!file.exists() ||
                !file.isFile
            ) {
                throw IllegalArgumentException(
                    "配置文件不存在：" +
                        file.absolutePath
                )
            }

            activeConfigFile = file
        }
    }

    fun getActiveConfigFile(): File? {
        return activeConfigFile
    }

    fun startCore(): Result<Unit> {
        return runCatching {
            val tunFd =
                MihomoVpnService.currentTunFd

            if (tunFd < 0) {
                throw IllegalStateException(
                    "VPN 尚未建立，TUN fd 无效"
                )
            }

            val configFile =
                activeConfigFile
                    ?: controller.defaultConfigFile

            controller.startCore(
                configFile = configFile,
                tunFd = tunFd
            ).getOrThrow()
        }
    }

    fun stopCore(): Result<Unit> {
        return controller.stopCore()
    }

    fun startVpn(): Result<Unit> {
        return runCatching {
            val prepareIntent =
                android.net.VpnService.prepare(
                    appContext
                )

            if (prepareIntent != null) {
                throw IllegalStateException(
                    "尚未取得 VPN 权限，请先授权"
                )
            }

            val intent =
                Intent(
                    appContext,
                    MihomoVpnService::class.java
                ).apply {
                    action =
                        MihomoVpnService.ACTION_START
                }

            appContext.startService(intent)

            var tunFd = -1

            repeat(30) {
                tunFd =
                    MihomoVpnService.currentTunFd

                if (tunFd >= 0) {
                    return@repeat
                }

                Thread.sleep(100)
            }

            if (tunFd < 0) {
                throw IllegalStateException(
                    "VPN 建立失败，未取得 TUN fd"
                )
            }
        }
    }

    fun stopVpn(): Result<Unit> {
        return runCatching {
            val intent =
                Intent(
                    appContext,
                    MihomoVpnService::class.java
                ).apply {
                    action =
                        MihomoVpnService.ACTION_STOP
                }

            appContext.startService(intent)

            repeat(20) {
                if (MihomoVpnService.currentTunFd < 0) {
                    return@repeat
                }

                Thread.sleep(100)
            }
        }
    }

    fun setSystemProxyEnabled(
        enabled: Boolean
    ): Result<String> {
        return if (enabled) {
            startVpn().map {
                "Android VPN 已启动"
            }
        } else {
            stopVpn().map {
                "Android VPN 已停止"
            }
        }
    }

    fun setTunEnabled(
        enabled: Boolean
    ): Result<String> {
        return setSystemProxyEnabled(enabled)
    }

    fun readLog(): String {
        return controller.readLog()
    }

    fun getCoreSize(): Long {
        return controller.getCoreSize()
    }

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
            mihomoApi.selectProxy(
                groupName,
                proxyName
            )
        }
    }

    fun updateConfig(
        patch: org.json.JSONObject
    ): Result<String> {
        return runCatching {
            mihomoApi.updateConfig(patch)
        }
    }

    fun setMode(
        mode: String
    ): Result<Unit> {
        return runCatching {
            val modeValue =
                when (mode) {
                    "规则", "Rule" ->
                        "rule"

                    "全局", "Global" ->
                        "global"

                    "直连", "Direct" ->
                        "direct"

                    else ->
                        mode.lowercase()
                }

            mihomoApi.updateConfig(
                org.json.JSONObject()
                    .put("mode", modeValue)
            )
        }
    }

    fun setDnsEnabled(
        enabled: Boolean
    ): Result<Unit> {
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

    fun setHttpSocksEnabled(
        enabled: Boolean
    ): Result<Unit> {
        return runCatching {
            mihomoApi.updateConfig(
                org.json.JSONObject()
                    .put(
                        "mixed-port",
                        if (enabled) {
                            7890
                        } else {
                            0
                        }
                    )
            )
        }
    }

    fun setExternalControllerEnabled(
        enabled: Boolean
    ): Result<Unit> {
        return runCatching {
            mihomoApi.updateConfig(
                org.json.JSONObject()
                    .put(
                        "external-controller",
                        if (enabled) {
                            "127.0.0.1:9090"
                        } else {
                            ""
                        }
                    )
            )
        }
    }
}