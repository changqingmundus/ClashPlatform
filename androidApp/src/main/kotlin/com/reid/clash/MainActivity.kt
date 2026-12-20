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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import com.reid.clash.platform.AndroidFilePickerBridge
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {

    private lateinit var mihomoController: AndroidMihomoController
    private lateinit var controllerAdapter: AndroidControllerAdapter

    private val mainHandler =
        Handler(Looper.getMainLooper())

    private val controllerExecutor =
        Executors.newSingleThreadExecutor()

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

    private val vpnPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode != RESULT_OK) {
                Toast.makeText(
                    this,
                    "VPN 权限未允许",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                Toast.makeText(
                    this,
                    "VPN 权限已允许，请再次点击 Proxy",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    override fun onCreate(
        savedInstanceState: Bundle?
    ) {
        enableEdgeToEdge(
            statusBarStyle =
                SystemBarStyle.light(
                    Color.TRANSPARENT,
                    Color.TRANSPARENT
                ),
            navigationBarStyle =
                SystemBarStyle.light(
                    Color.TRANSPARENT,
                    Color.TRANSPARENT
                )
        )

        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced =
                false

            window.isNavigationBarContrastEnforced =
                false
        }

        AndroidPlatformContext.initialize(
            applicationContext
        )

        mihomoController =
            AndroidMihomoController(
                applicationContext
            )

        controllerAdapter =
            AndroidControllerAdapter(
                context = applicationContext,
                controller = mihomoController
            )

        AndroidFilePickerBridge.register { title ->

            val intent =
                Intent(
                    Intent.ACTION_OPEN_DOCUMENT
                ).apply {
                    addCategory(
                        Intent.CATEGORY_OPENABLE
                    )

                    type = "*/*"

                    putExtra(
                        Intent.EXTRA_TITLE,
                        title
                    )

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

            var coreRunning by remember {
                mutableStateOf(false)
            }

            androidx.compose.runtime.LaunchedEffect(
                Unit
            ) {
                controllerExecutor.execute {
                    val running =
                        runCatching {
                            controllerAdapter.isRunning()
                        }.getOrDefault(false)

                    mainHandler.post {
                        coreRunning = running
                    }
                }
            }

            val handleCoreToggle:
                        (Boolean, (Boolean, String?, String?) -> Unit) -> Unit =
                { enabled, onDone ->

                    val prepareIntent =
                        if (enabled) {
                            VpnService.prepare(this@MainActivity)
                        } else {
                            null
                        }

                    if (prepareIntent != null) {
                        vpnPermissionLauncher.launch(
                            prepareIntent
                        )

                        onDone(
                            false,
                            "请先允许 VPN 权限",
                            null
                        )
                    } else {
                        controllerExecutor.execute {
                            val result =
                                runCatching {
                                    if (enabled) {
                                        controllerAdapter
                                            .setActiveConfigFile(
                                                activeConfigFilePath
                                            )
                                            .getOrThrow()

                                        controllerAdapter
                                            .startVpn()
                                            .getOrThrow()

                                        controllerAdapter
                                            .startCore()
                                            .getOrThrow()
                                    } else {
                                        controllerAdapter
                                            .stopCore()
                                            .getOrThrow()

                                        controllerAdapter
                                            .stopVpn()
                                            .getOrThrow()
                                    }
                                }

                            mainHandler.post {
                                val success =
                                    result.isSuccess

                                /*
                                 * 只有 VPN 和 Mihomo 都成功，
                                 * 开关才显示开启。
                                 */
                                coreRunning =
                                    success && enabled

                                val message =
                                    result
                                        .exceptionOrNull()
                                        ?.message
                                        ?: result
                                            .exceptionOrNull()
                                            ?.toString()

                                if (!success) {
                                    Toast.makeText(
                                        this@MainActivity,
                                        message
                                            ?: "Mihomo 操作失败",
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
                }

            App(
                onSystemProxyToggle = { enabled,
                                        onDone ->

                    handleCoreToggle(
                        enabled,
                        onDone
                    )
                },

                onModeChange = { mode,
                                 onDone ->

                    controllerExecutor.execute {
                        val result =
                            runCatching {
                                controllerAdapter
                                    .setMode(mode)
                            }.fold(
                                onSuccess = {
                                    it
                                },
                                onFailure = { error ->
                                    Result.failure<Unit>(
                                        error
                                    )
                                }
                            )

                        mainHandler.post {
                            if (result.isSuccess) {
                                activeMode = mode
                            } else {
                                Toast.makeText(
                                    this@MainActivity,
                                    result
                                        .exceptionOrNull()
                                        ?.message
                                        ?: "模式切换失败",
                                    Toast.LENGTH_LONG
                                ).show()
                            }

                            onDone(
                                result.isSuccess,
                                result
                                    .exceptionOrNull()
                                    ?.message
                            )
                        }
                    }
                },

                onTunToggle = { enabled,
                                onDone ->

                    controllerExecutor.execute {
                        val result =
                            if (enabled) {
                                controllerAdapter
                                    .startVpn()
                            } else {
                                controllerAdapter
                                    .stopVpn()
                            }

                        mainHandler.post {
                            onDone(
                                result.isSuccess,
                                result
                                    .exceptionOrNull()
                                    ?.message
                            )
                        }
                    }
                },

                onDnsToggle = { enabled,
                                onDone ->

                    controllerExecutor.execute {
                        val result =
                            controllerAdapter
                                .setDnsEnabled(enabled)

                        mainHandler.post {
                            onDone(
                                result.isSuccess,
                                result
                                    .exceptionOrNull()
                                    ?.message
                            )
                        }
                    }
                },

                onHttpSocksToggle = { enabled,
                                      onDone ->

                    controllerExecutor.execute {
                        val result =
                            controllerAdapter
                                .setHttpSocksEnabled(
                                    enabled
                                )

                        mainHandler.post {
                            onDone(
                                result.isSuccess,
                                result
                                    .exceptionOrNull()
                                    ?.message
                            )
                        }
                    }
                },

                onExternalCtrlToggle = { enabled,
                                         onDone ->

                    controllerExecutor.execute {
                        val result =
                            controllerAdapter
                                .setExternalControllerEnabled(
                                    enabled
                                )

                        mainHandler.post {
                            onDone(
                                result.isSuccess,
                                result
                                    .exceptionOrNull()
                                    ?.message
                            )
                        }
                    }
                },

                onActiveProfileChanged = { profileName,
                                           configFilePath ->

                    activeProfileName =
                        profileName

                    activeConfigFilePath =
                        configFilePath

                    controllerExecutor.execute {
                        val result =
                            controllerAdapter
                                .setActiveConfigFile(
                                    configFilePath
                                )

                        if (result.isFailure) {
                            val message =
                                result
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

                activeProfileName =
                    activeProfileName,

                activeMode =
                    activeMode
            )
        }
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