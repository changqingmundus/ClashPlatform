package com.reid.clash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.reid.clash.core.WindowsMihomoController
import kotlinx.coroutines.launch
import java.awt.Dimension
import java.io.File
import javax.imageio.ImageIO

/**
 * 加载窗口图标
 */
private fun loadLogoPainter(): BitmapPainter? {
    val candidates = listOf(
        File("clash-multiplatform.png"),
        File("clash-multiplatform.ico")
    )
    for (file in candidates) {
        if (!file.exists()) continue
        try {
            val image = ImageIO.read(file) ?: continue
            return BitmapPainter(image.toComposeImageBitmap())
        } catch (_: Exception) {
            // 尝试下一个文件
        }
    }
    return null
}

/**
 * 自定义标题栏按钮
 */
@Composable
private fun TitleBarButton(
    onClick: () -> Unit,
    buttonSize: Int = 36,
    hoverColor: Color = Color(0xFFE2E8F0),
    content: @Composable (hovered: Boolean) -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Box(
        modifier = Modifier
            .size(buttonSize.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (hovered) hoverColor else Color.Transparent)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content(hovered)
    }
}

/**
 * 自绘最小化图标
 */
@Composable
private fun MinimizeIcon(color: Color = Color(0xFF1E293B)) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val centerY = size.height * 0.58f
        drawLine(
            color = color,
            start = Offset(size.width * 0.15f, centerY),
            end = Offset(size.width * 0.85f, centerY),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * 自绘关闭 X 图标
 */
@Composable
private fun CloseIcon(color: Color = Color(0xFF1E293B)) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.22f, size.height * 0.22f)
            lineTo(size.width * 0.78f, size.height * 0.78f)
            moveTo(size.width * 0.78f, size.height * 0.22f)
            lineTo(size.width * 0.22f, size.height * 0.78f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

fun main() = application {
    val shadowSpace = 4.dp
    val contentWidth = 800.dp
    val contentHeight = 600.dp

    val windowState = rememberWindowState(
        width = contentWidth + shadowSpace * 2,
        height = contentHeight + shadowSpace * 2
    )

    val windowIcon = remember { loadLogoPainter() }

    Window(
        onCloseRequest = ::exitApplication,
        state = windowState,
        title = "ClashPlatform",
        icon = windowIcon,
        undecorated = true,
        transparent = true
    ) {
        val mihomoController = remember {
            WindowsMihomoController()
        }

        val coroutineScope = rememberCoroutineScope()

        App(
            onSystemProxyToggle = { targetEnabled, onDone ->
                coroutineScope.launch {

                    if (targetEnabled) {
                        // 1. 启动 Mihomo
                        val startResult = mihomoController.startCore()

                        if (startResult.isFailure) {
                            onDone(
                                false,
                                startResult.exceptionOrNull()?.message
                                    ?: "Mihomo 启动失败"
                            )
                            return@launch
                        }

                        // 2. 设置 Windows 系统代理
                        val proxyResult =
                            mihomoController.setSystemProxy(true)

                        if (proxyResult.isFailure) {
                            // 设置代理失败，回收刚启动的内核
                            mihomoController.stopCore()

                            onDone(
                                false,
                                "Mihomo 已启动，但系统代理设置失败：${
                                    proxyResult.exceptionOrNull()?.message
                                }"
                            )
                            return@launch
                        }

                        onDone(true, "Mihomo 已启动，系统代理已开启")

                    } else {
                        // 1. 先关闭 Windows 系统代理
                        val proxyResult =
                            mihomoController.setSystemProxy(false)

                        if (proxyResult.isFailure) {
                            onDone(
                                false,
                                "关闭系统代理失败：${
                                    proxyResult.exceptionOrNull()?.message
                                }"
                            )
                            return@launch
                        }

                        // 2. 再停止 Mihomo
                        val stopResult = mihomoController.stopCore()

                        if (stopResult.isFailure) {
                            onDone(
                                false,
                                "系统代理已关闭，但 Mihomo 停止失败：${
                                    stopResult.exceptionOrNull()?.message
                                }"
                            )
                            return@launch
                        }

                        onDone(true, "系统代理已关闭")
                    }
                }
            }
        )

        // ✅ 仅用来设置窗口属性
        LaunchedEffect(window) {
            window.minimumSize = Dimension(300, 400)
        }

        // ✅ 正确：DisposableEffect 与 LaunchedEffect 平级
        DisposableEffect(Unit) {
            onDispose {
                coroutineScope.launch {
                    mihomoController.setSystemProxy(false)
                    mihomoController.stopCore()
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(shadowSpace)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                shadowElevation = 4.dp
            ) {
                Column(modifier = Modifier.fillMaxSize()) {

                    // 自定义标题栏
                    WindowDraggableArea {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .background(Color(0xFFF1F5F9))
                                .padding(start = 12.dp, end = 8.dp)
                        ) {
                            val isCompactTitle = maxWidth < 360.dp
                            val sideReserve = if (isCompactTitle) 84.dp else 112.dp

                            // 左侧 Logo（独立对齐）
                            if (windowIcon != null) {
                                Image(
                                    painter = windowIcon,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .size(20.dp)
                                )
                            }

                            // 中间标题
                            Text(
                                text = "ClashPlatform",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = if (isCompactTitle) 13.sp else 14.sp
                                ),
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF1E293B),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = sideReserve)
                            )

                            // 右侧窗口控制按钮
                            Row(
                                modifier = Modifier.align(Alignment.CenterEnd),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TitleBarButton(
                                    onClick = { windowState.isMinimized = true },
                                    buttonSize = 36
                                ) { hovered ->
                                    MinimizeIcon(
                                        color = if (hovered) Color(0xFF0F172A)
                                        else Color(0xFF1E293B)
                                    )
                                }

                                TitleBarButton(
                                    onClick = { exitApplication() },
                                    buttonSize = 40,
                                    hoverColor = Color(0xFFEF4444)
                                ) { hovered ->
                                    CloseIcon(
                                        color = if (hovered) Color.White
                                        else Color(0xFF1E293B)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = Color(0xFFE2E8F0)
                    )

                    Box(modifier = Modifier.weight(1f)) {
                        App(
                            onSystemProxyToggle = { targetEnabled, onDone ->
                                coroutineScope.launch {
                                    println("[Proxy] Toggle requested: $targetEnabled")

                                    if (targetEnabled) {
                                        println("[Proxy] Starting Mihomo core...")

                                        val r1 = mihomoController.startCore()

                                        println("[Proxy] startCore result: $r1")

                                        if (r1.isFailure) {
                                            val error = r1.exceptionOrNull()?.stackTraceToString()
                                            println("[Proxy] Core startup failed:\n$error")
                                            onDone(false, error)
                                            return@launch
                                        }

                                        println("[Proxy] Mihomo core started successfully")

                                        val r2 = mihomoController.setSystemProxy(true)

                                        println("[Proxy] setSystemProxy result: $r2")

                                        if (r2.isFailure) {
                                            onDone(false, r2.exceptionOrNull()?.message)
                                            return@launch
                                        }

                                        onDone(true, null)
                                    } else {
                                        println("[Proxy] Disabling system proxy...")

                                        mihomoController.setSystemProxy(false)
                                        mihomoController.stopCore()

                                        onDone(true, null)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}