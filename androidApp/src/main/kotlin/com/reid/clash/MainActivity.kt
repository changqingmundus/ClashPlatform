package com.reid.clash

import android.content.Intent
import android.graphics.Color
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import com.reid.clash.main.pages.ActiveConnectionInfo
import com.reid.clash.main.pages.ExternalReferenceInfo
import com.reid.clash.main.pages.OverviewCardsRuntimeInfo
import com.reid.clash.main.pages.PersistentTrafficStats
import com.reid.clash.main.pages.RealtimeTrafficSpeeds
import com.reid.clash.platform.AndroidFilePickerBridge
import com.reid.clash.core.AndroidControllerAdapter
import com.reid.clash.core.AndroidMihomoController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {

    private lateinit var mihomoController: AndroidMihomoController
    private lateinit var controllerAdapter: AndroidControllerAdapter

    private val mainHandler = Handler(Looper.getMainLooper())
    private val controllerExecutor = Executors.newSingleThreadExecutor()

    private var pendingVpnStart = false

    private val filePickerLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            AndroidFilePickerBridge.onResult(
                if (result.resultCode == RESULT_OK) result.data?.data else null
            )
        }

    private val vpnPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK && pendingVpnStart) {
                pendingVpnStart = false
                startVpnService()
            } else {
                pendingVpnStart = false
                Toast.makeText(this, "VPN 权限未允许", Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }

        AndroidPlatformContext.initialize(applicationContext)

        mihomoController = AndroidMihomoController(applicationContext)

        controllerAdapter = AndroidControllerAdapter(
            context = applicationContext,
            controller = mihomoController
        )

        AndroidPlatformContext.trafficSampleProvider = { mode ->
            controllerAdapter.sampleRealTraffic(mode)
        }

        AndroidFilePickerBridge.register { title ->
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_TITLE, title)
                putExtra(
                    Intent.EXTRA_MIME_TYPES,
                    arrayOf(
                        "application/x-yaml",
                        "application/yaml",
                        "text/yaml",
                        "text/plain",
                        "application/octet-stream"
                    )
                )
            }
            filePickerLauncher.launch(intent)
        }

        setContent {
            var activeProfileName by remember { mutableStateOf<String?>(null) }
            var activeConfigFilePath by remember { mutableStateOf<String?>(null) }
            var activeMode by remember { mutableStateOf("规则") }
            var coreRunning by remember { mutableStateOf(false) }

            var speeds by remember { mutableStateOf(RealtimeTrafficSpeeds()) }
            var deltaStats by remember { mutableStateOf<PersistentTrafficStats?>(null) }
            var activeConnectionsList by remember {
                mutableStateOf<List<ActiveConnectionInfo>>(emptyList())
            }
            var externalRefsList by remember {
                mutableStateOf<List<ExternalReferenceInfo>>(emptyList())
            }
            var liveConnectionsCount by remember { mutableStateOf(0L) }
            var cardsRuntimeInfo by remember {
                mutableStateOf(
                    OverviewCardsRuntimeInfo().copy(
                        externalCtrlListen = "127.0.0.1:9090"
                    )
                )
            }

            // 定时轮询 9090 /connections，驱动共享 UI 刷新
            LaunchedEffect(Unit) {
                while (true) {
                    val running = MihomoVpnService.currentTunFd >= 0
                    if (running) {
                        val sample = withContext(Dispatchers.IO) {
                            controllerAdapter.sampleRealTraffic(activeMode)
                        }

                        speeds = sample.speeds
                        deltaStats = sample.deltaStats
                        activeConnectionsList = sample.activeConnectionsList
                        externalRefsList = sample.externalRefsList
                        liveConnectionsCount = sample.activeConnections
                        coreRunning = true
                    } else {
                        coreRunning = false
                        speeds = RealtimeTrafficSpeeds()
                        deltaStats = PersistentTrafficStats()
                        activeConnectionsList = emptyList()
                        liveConnectionsCount = 0L
                    }

                    delay(1000L)
                }
            }

            val startVpnWithConfig: ((Boolean, String?, String?) -> Unit) -> Unit = { onDone ->
                controllerExecutor.execute {
                    val result = runCatching {
                        val sourcePath = activeConfigFilePath
                        val sourceConfig = if (!sourcePath.isNullOrBlank()) {
                            File(sourcePath)
                        } else {
                            mihomoController.defaultConfigFile
                        }

                        if (!sourceConfig.exists() || !sourceConfig.isFile) {
                            throw IllegalStateException("请先选择配置文件")
                        }

                        controllerAdapter
                            .setActiveConfigFile(sourceConfig.absolutePath)
                            .getOrThrow()

                        mihomoController
                            .generateRuntimeConfig(sourceConfig)
                            .getOrThrow()
                    }

                    mainHandler.post {
                        if (result.isFailure) {
                            val message = result.exceptionOrNull()?.message
                                ?: "生成运行配置失败"
                            Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                            onDone(false, message, null)
                            return@post
                        }

                        val prepareIntent = VpnService.prepare(this@MainActivity)
                        if (prepareIntent != null) {
                            pendingVpnStart = true
                            vpnPermissionLauncher.launch(prepareIntent)
                            onDone(false, "请先允许 VPN 权限", null)
                        } else {
                            startVpnService()
                            coreRunning = true
                            onDone(true, null, null)
                        }
                    }
                }
            }

            val stopVpnAndReset: () -> Unit = {
                stopVpnService()
                controllerAdapter.resetTrafficSampler()
                coreRunning = false
                speeds = RealtimeTrafficSpeeds()
                deltaStats = PersistentTrafficStats()
                activeConnectionsList = emptyList()
                liveConnectionsCount = 0L
            }

            // 稳定 Proxy 页回调，避免顶层流量更新导致回调实例变化
            val onFetchProxiesGroups = remember {
                suspend { controllerAdapter.fetchProxiesGroups() }
            }

            val onSelectProxyNode = remember {
                suspend { groupName: String, nodeName: String ->
                    controllerAdapter.selectProxyNode(groupName, nodeName)
                }
            }

            val onTestProxyGroupDelay = remember {
                suspend { _: String, nodeNames: List<String> ->
                    controllerAdapter.testGroupDelays(nodeNames)
                }
            }

            App(
                onSystemProxyToggle = { enabled, onDone ->
                    if (enabled) {
                        startVpnWithConfig { ok, msg, code -> onDone(ok, msg, code) }
                    } else {
                        stopVpnAndReset()
                        onDone(true, null, null)
                    }
                },

                onModeChange = { mode, onDone ->
                    controllerExecutor.execute {
                        val result = runCatching { controllerAdapter.setMode(mode) }
                        mainHandler.post {
                            if (result.isSuccess) {
                                activeMode = mode
                            } else {
                                Toast.makeText(
                                    this@MainActivity,
                                    result.exceptionOrNull()?.message ?: "模式切换失败",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                            onDone(result.isSuccess, result.exceptionOrNull()?.message)
                        }
                    }
                },

                onTunToggle = { enabled, onDone ->
                    if (enabled) {
                        startVpnWithConfig { ok, msg, _ -> onDone(ok, msg) }
                    } else {
                        stopVpnAndReset()
                        onDone(true, null)
                    }
                },

                onDnsToggle = { enabled, onDone ->
                    controllerExecutor.execute {
                        val result = controllerAdapter.setDnsEnabled(enabled)
                        mainHandler.post {
                            onDone(result.isSuccess, result.exceptionOrNull()?.message)
                        }
                    }
                },

                onHttpSocksToggle = { enabled, onDone ->
                    controllerExecutor.execute {
                        val result = controllerAdapter.setHttpSocksEnabled(enabled)
                        mainHandler.post {
                            onDone(result.isSuccess, result.exceptionOrNull()?.message)
                        }
                    }
                },

                onExternalCtrlToggle = { enabled, onDone ->
                    controllerExecutor.execute {
                        val result = controllerAdapter.setExternalControllerEnabled(enabled)
                        mainHandler.post {
                            onDone(result.isSuccess, result.exceptionOrNull()?.message)
                        }
                    }
                },

                onActiveProfileChanged = { profileName, configFilePath ->
                    activeProfileName = profileName
                    activeConfigFilePath = configFilePath

                    controllerExecutor.execute {
                        val result = controllerAdapter.setActiveConfigFile(configFilePath)
                        if (result.isFailure) {
                            val message = result.exceptionOrNull()?.message
                                ?: "配置文件设置失败"
                            mainHandler.post {
                                Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                },

                activeProfileName = activeProfileName,
                activeMode = activeMode,

                speeds = speeds,
                incomingDeltaStats = deltaStats,
                activeConnectionsList = activeConnectionsList,
                externalRefsList = externalRefsList,
                liveConnectionsCount = liveConnectionsCount,
                cardsRuntimeInfo = cardsRuntimeInfo,
                onClearStats = {
                    controllerAdapter.resetTrafficSampler()
                    deltaStats = PersistentTrafficStats()
                    speeds = RealtimeTrafficSpeeds()
                    activeConnectionsList = emptyList()
                    liveConnectionsCount = 0L
                },

                // Proxy 页：拉分组、选节点、测速
                onFetchProxiesGroups = onFetchProxiesGroups,
                onSelectProxyNode = onSelectProxyNode,
                onTestProxyGroupDelay = onTestProxyGroupDelay
            )
        }
    }

    private fun startVpnService() {
        val intent = Intent(this, MihomoVpnService::class.java).apply {
            action = MihomoVpnService.ACTION_START
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun stopVpnService() {
        val intent = Intent(this, MihomoVpnService::class.java).apply {
            action = MihomoVpnService.ACTION_STOP
        }
        startService(intent)
    }

    override fun onDestroy() {
        AndroidFilePickerBridge.unregister()
        controllerExecutor.shutdownNow()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
    }
}

@Preview
@androidx.compose.runtime.Composable
fun AppAndroidPreview() {
    App()
}