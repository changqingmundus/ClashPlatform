package com.reid.clash

import android.content.Intent
import android.graphics.Color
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import com.reid.clash.platform.AndroidFilePickerBridge
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {

    private val filePickerLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            AndroidFilePickerBridge.onResult(
                if (result.resultCode == RESULT_OK) {
                    result.data?.data
                } else {
                    null
                }
            )
        }

    private lateinit var mihomoController: AndroidMihomoController
    private lateinit var controllerAdapter: AndroidControllerAdapter

    private val mainHandler = Handler(Looper.getMainLooper())

    private val controllerExecutor =
        Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        // 显式指定亮色透明栏，避免启动首帧自动套深色/半透明遮罩
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                Color.TRANSPARENT,
                Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                Color.TRANSPARENT,
                Color.TRANSPARENT
            )
        )

        super.onCreate(savedInstanceState)

        // 关闭 Android 10+ 系统级状态栏/导航栏对比度遮罩
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }

        AndroidPlatformContext.initialize(applicationContext)

        // 初始化 Android Mihomo 控制器
        mihomoController = AndroidMihomoController(applicationContext)
        controllerAdapter = AndroidControllerAdapter(controller = mihomoController)

        // 注册 Android 文件选择器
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

            var activeProfileName by remember {
                mutableStateOf<String?>(null)
            }

            var activeConfigFilePath by remember {
                mutableStateOf<String?>(null)
            }

            var activeMode by remember {
                mutableStateOf("规则")
            }

            // 延后到首帧后再同步运行状态，减少冷启动白屏/顶栏遮罩停留时间
            var coreRunning by remember {
                mutableStateOf(false)
            }

            androidx.compose.runtime.LaunchedEffect(Unit) {
                controllerExecutor.execute {
                    val running = runCatching { controllerAdapter.isRunning() }
                        .getOrDefault(false)
                    mainHandler.post {
                        coreRunning = running
                    }
                }
            }

            // 启动或停止 Mihomo 核心
            val handleCoreToggle:
                        (Boolean, (Boolean, String?, String?) -> Unit) -> Unit =
                { enabled, onDone ->

                    controllerExecutor.execute {

                        val result = runCatching {

                            if (enabled) {

                                // 使用当前激活的配置文件
                                controllerAdapter
                                    .setActiveConfigFile(activeConfigFilePath)
                                    .getOrThrow()

                                // 启动 Mihomo
                                controllerAdapter
                                    .startCore()
                                    .getOrThrow()

                            } else {

                                // 停止 Mihomo
                                controllerAdapter
                                    .stopCore()
                                    .getOrThrow()
                            }
                        }

                        mainHandler.post {

                            val success = result.isSuccess

                            coreRunning = if (success) {
                                enabled
                            } else {
                                controllerAdapter.isRunning()
                            }

                            val message = result.exceptionOrNull()
                                ?.let { error ->
                                    error.message ?: error.toString()
                                }

                            if (!success) {
                                Toast.makeText(
                                    this@MainActivity,
                                    message ?: "Mihomo 操作失败",
                                    Toast.LENGTH_LONG
                                ).show()
                            }

                            onDone(
                                success,
                                message,
                                null
                            )
                        }
                    }
                }

            App(
                // 第一阶段：借用系统代理开关控制 Mihomo 核心生命周期
                onSystemProxyToggle = { enabled, onDone ->
                    handleCoreToggle(enabled, onDone)
                },

                // 模式切换：HTTP API 尚未接入
                onModeChange = { mode, onDone ->
                    controllerExecutor.execute {
                        val result = runCatching {
                            controllerAdapter.setMode(mode)
                        }.fold(
                            onSuccess = { it },
                            onFailure = { error ->
                                Result.failure<Unit>(error)
                            }
                        )

                        mainHandler.post {
                            if (result.isSuccess) {
                                activeMode = mode
                            } else {
                                Toast.makeText(
                                    this@MainActivity,
                                    result.exceptionOrNull()?.message
                                        ?: "模式切换失败",
                                    Toast.LENGTH_LONG
                                ).show()
                            }

                            onDone(
                                result.isSuccess,
                                result.exceptionOrNull()?.message
                            )
                        }
                    }
                },

                // TUN：等待 Android VPNService 接入
                onTunToggle = { enabled, onDone ->

                    controllerExecutor.execute {

                        val result = controllerAdapter
                            .setTunEnabled(enabled)

                        mainHandler.post {

                            onDone(
                                result.isSuccess,
                                result.exceptionOrNull()?.message
                            )
                        }
                    }
                },

                // DNS：等待 Mihomo HTTP API 接入
                onDnsToggle = { enabled, onDone ->
                    controllerExecutor.execute {
                        val result = controllerAdapter.setDnsEnabled(enabled)

                        mainHandler.post {
                            onDone(
                                result.isSuccess,
                                result.exceptionOrNull()?.message
                            )
                        }
                    }
                },

                // HTTP / SOCKS5：等待 Mihomo HTTP API 接入
                onHttpSocksToggle = { enabled, onDone ->
                    controllerExecutor.execute {
                        val result = controllerAdapter.setHttpSocksEnabled(enabled)

                        mainHandler.post {
                            onDone(
                                result.isSuccess,
                                result.exceptionOrNull()?.message
                            )
                        }
                    }
                },

                // 外部控制：等待 Mihomo HTTP API 接入
                onExternalCtrlToggle = { enabled, onDone ->
                    controllerExecutor.execute {
                        val result =
                            controllerAdapter.setExternalControllerEnabled(enabled)

                        mainHandler.post {
                            onDone(
                                result.isSuccess,
                                result.exceptionOrNull()?.message
                            )
                        }
                    }
                },

                // 配置文件切换
                onActiveProfileChanged = { profileName, configFilePath ->

                    activeProfileName = profileName
                    activeConfigFilePath = configFilePath

                    controllerExecutor.execute {

                        val result = controllerAdapter
                            .setActiveConfigFile(configFilePath)

                        if (result.isFailure) {

                            val message = result
                                .exceptionOrNull()
                                ?.message
                                ?: "配置文件设置失败"

                            mainHandler.post {

                                Toast.makeText(
                                    this@MainActivity,
                                    message,
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                },

                activeProfileName = activeProfileName,
                activeMode = activeMode
            )
        }
    }

    override fun onDestroy() {
        AndroidFilePickerBridge.unregister()

        // 不在 Activity 销毁时自动停止 Mihomo，
        // 避免屏幕旋转等配置变更导致核心意外退出。
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()

        // 后续接入运行状态轮询时在这里扩展。
    }
}

@Preview
@androidx.compose.runtime.Composable
fun AppAndroidPreview() {
    App()
}