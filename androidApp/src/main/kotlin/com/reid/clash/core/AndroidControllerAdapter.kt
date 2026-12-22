package com.reid.clash.core

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import com.reid.clash.core.TrafficSample
import com.reid.clash.main.pages.ProxyGroupItem
import com.reid.clash.main.pages.parseProxyGroupsFromYaml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

class AndroidControllerAdapter(
    context: Context,
    private val controller: AndroidMihomoController
) {
    private val appContext = context.applicationContext

    private var activeConfigFile: File? = null

    private val mihomoApi = MihomoHttpApi(
        baseUrl = "http://127.0.0.1:9090",
        secret = null
    )

    fun isRunning(): Boolean = controller.isRunning()

    fun isCoreInstalled(): Boolean = controller.isCoreInstalled()

    fun installCore(): Result<String> {
        return controller.installCore().map {
            "Mihomo Android ARM64 核心已准备"
        }
    }

    fun setActiveConfigFile(filePath: String?): Result<Unit> {
        return runCatching {
            if (filePath.isNullOrBlank()) {
                activeConfigFile = null
                return@runCatching
            }

            val file = File(filePath)
            require(file.exists() && file.isFile) {
                "配置文件不存在：${file.absolutePath}"
            }
            activeConfigFile = file
        }
    }

    fun getActiveConfigFile(): File? = activeConfigFile

    fun startCore(): Result<Unit> {
        return runCatching {
            val configFile = activeConfigFile ?: controller.defaultConfigFile
            controller.startCore(configFile).getOrThrow()
        }
    }

    fun stopCore(): Result<Unit> = controller.stopCore()

    suspend fun sampleRealTraffic(mode: String): TrafficSample {
        return controller.sampleRealTraffic(mode)
    }

    fun resetTrafficSampler() = controller.resetTrafficSampler()

    fun startVpn(): Result<Unit> {
        return runCatching {
            val prepareIntent = VpnService.prepare(appContext)
            require(prepareIntent == null) { "尚未取得 VPN 权限，请先授权" }

            val intent = Intent(appContext, MihomoVpnService::class.java).apply {
                action = MihomoVpnService.ACTION_START
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(intent)
            } else {
                appContext.startService(intent)
            }

            var started = false
            for (i in 0 until 50) {
                if (MihomoVpnService.currentTunFd >= 0) {
                    started = true
                    break
                }
                Thread.sleep(100)
            }

            require(started) { "VPN 建立失败，未取得 TUN FD" }
        }
    }

    fun stopVpn(): Result<Unit> {
        return runCatching {
            val intent = Intent(appContext, MihomoVpnService::class.java).apply {
                action = MihomoVpnService.ACTION_STOP
            }
            appContext.startService(intent)

            for (i in 0 until 30) {
                if (MihomoVpnService.currentTunFd < 0) break
                Thread.sleep(100)
            }
            controller.resetTrafficSampler()
        }
    }

    fun setSystemProxyEnabled(enabled: Boolean): Result<String> {
        return if (enabled) {
            startVpn().map { "Android VPN 已启动" }
        } else {
            stopVpn().map { "Android VPN 已停止" }
        }
    }

    fun setTunEnabled(enabled: Boolean): Result<String> = setSystemProxyEnabled(enabled)

    fun checkMihomoApi(): Result<String> = mihomoApi.healthCheck()

    fun getMihomoVersion(): Result<String> = runCatching { mihomoApi.getVersion() }

    fun getProxies(): Result<String> = runCatching { mihomoApi.getProxies() }

    fun selectProxy(groupName: String, proxyName: String): Result<Unit> {
        return runCatching { mihomoApi.selectProxy(groupName, proxyName) }
    }

    suspend fun selectProxyNode(
        groupName: String,
        nodeName: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            mihomoApi.selectProxy(groupName, nodeName)
        }
    }

    suspend fun testGroupDelays(
        nodeNames: List<String>
    ): Map<String, Long?> = coroutineScope {
        nodeNames.map { node ->
            async(Dispatchers.IO) {
                val delay = runCatching {
                    val raw = mihomoApi.getProxyDelay(node)
                    JSONObject(raw).optLong("delay", -1L)
                        .takeIf { it > 0L }
                }.getOrNull()

                node to delay
            }
        }.awaitAll().toMap(LinkedHashMap())
    }

    suspend fun fetchProxiesGroups(): Result<List<ProxyGroupItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val configFile = activeConfigFile ?: controller.defaultConfigFile
                val yaml = if (configFile.exists() && configFile.isFile) {
                    configFile.readText(Charsets.UTF_8)
                } else {
                    ""
                }
                parseProxyGroupsFromYaml(yaml)
            }
        }

    fun updateConfig(patch: JSONObject): Result<String> {
        return runCatching { mihomoApi.updateConfig(patch) }
    }

    fun setMode(mode: String): Result<Unit> {
        return runCatching {
            val value = when (mode) {
                "规则", "Rule" -> "rule"
                "全局", "Global" -> "global"
                "直连", "Direct" -> "direct"
                else -> mode.lowercase()
            }
            mihomoApi.updateConfig(JSONObject().put("mode", value))
        }
    }

    fun setDnsEnabled(enabled: Boolean): Result<Unit> {
        return runCatching {
            mihomoApi.updateConfig(
                JSONObject().put("dns", JSONObject().put("enable", enabled))
            )
        }
    }

    fun setHttpSocksEnabled(enabled: Boolean): Result<Unit> {
        return runCatching {
            mihomoApi.updateConfig(
                JSONObject().put("mixed-port", if (enabled) 7893 else 0)
            )
        }
    }

    fun setExternalControllerEnabled(enabled: Boolean): Result<Unit> {
        return runCatching {
            mihomoApi.updateConfig(
                JSONObject().put(
                    "external-controller",
                    if (enabled) "127.0.0.1:9090" else ""
                )
            )
        }
    }
}