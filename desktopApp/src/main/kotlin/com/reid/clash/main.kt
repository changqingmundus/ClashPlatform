
package com.reid.clash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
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
import com.reid.clash.core.MacOSMihomoController
import com.reid.clash.core.MihomoProxiesClient
import com.reid.clash.core.TrafficSample
import com.reid.clash.core.WindowsMihomoController
import com.reid.clash.main.pages.ActiveConnectionInfo
import com.reid.clash.main.pages.ExternalReferenceInfo
import com.reid.clash.main.pages.OverviewCardsRuntimeInfo
import com.reid.clash.main.pages.PersistentTrafficStats
import com.reid.clash.main.pages.RealtimeTrafficSpeeds
import com.reid.clash.main.pages.RuntimeEndpointConfig
import com.reid.clash.main.pages.parseProxyGroupsFromYamlFile
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.awt.Dimension
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO

/**
 * 桌面平台类型
 */
private enum class DesktopPlatform {
    WINDOWS,
    MACOS,
    OTHER
}

/**
 * 自动识别当前桌面系统
 */
private fun detectDesktopPlatform(): DesktopPlatform {
    val osName = System.getProperty("os.name", "").lowercase()

    return when {
        osName.contains("windows") -> DesktopPlatform.WINDOWS
        osName.contains("mac") || osName.contains("darwin") ->
            DesktopPlatform.MACOS
        else -> DesktopPlatform.OTHER
    }
}

/**
 * 桌面端统一 Mihomo 控制器接口
 *
 * Windows 和 macOS 使用各自独立的控制器。
 * 页面只调用统一接口，不直接区分底层平台。
 *
 * 四个开关方法统一使用 Result<String>：
 * Windows 原本返回 Result<String>；
 * macOS 在适配器中将 Result<Unit> 转换为 Result<String>。
 */
private interface DesktopMihomoController {

    fun isRunning(): Boolean

    fun syncEffectiveAddressesFromConfig(): OverviewCardsRuntimeInfo

    suspend fun startCore(): Result<Unit>

    suspend fun stopCore(): Result<Unit>

    suspend fun setSystemProxy(
        enabled: Boolean,
        listenAddress: String? = null
    ): Result<String>

    suspend fun setMode(mode: String): Result<Unit>

    suspend fun setTunEnabled(enabled: Boolean): Result<String>

    suspend fun setDnsEnabled(enabled: Boolean): Result<String>

    suspend fun setHttpSocksEnabled(enabled: Boolean): Result<String>

    suspend fun setExternalCtrlEnabled(
        enabled: Boolean,
        openWebUi: Boolean = false
    ): Result<String>

    suspend fun updateEndpointConfig(
        config: RuntimeEndpointConfig
    ): Result<OverviewCardsRuntimeInfo>

    suspend fun sampleRealTraffic(mode: String): TrafficSample

    suspend fun scanExternalReferences(): List<ExternalReferenceInfo>
}

/**
 * Windows 控制器适配器
 *
 * 不修改原有 WindowsMihomoController。
 */
private class WindowsControllerAdapter(
    private val controller: WindowsMihomoController
) : DesktopMihomoController {

    override fun isRunning() =
        controller.isRunning()

    override fun syncEffectiveAddressesFromConfig() =
        controller.syncEffectiveAddressesFromConfig()

    override suspend fun startCore() =
        controller.startCore()

    override suspend fun stopCore() =
        controller.stopCore()

    override suspend fun setSystemProxy(
        enabled: Boolean,
        listenAddress: String?
    ) = controller.setSystemProxy(
        enabled,
        listenAddress
    )

    override suspend fun setMode(mode: String) =
        controller.setMode(mode)

    override suspend fun setTunEnabled(enabled: Boolean) =
        controller.setTunEnabled(enabled)

    override suspend fun setDnsEnabled(enabled: Boolean) =
        controller.setDnsEnabled(enabled)

    override suspend fun setHttpSocksEnabled(enabled: Boolean) =
        controller.setHttpSocksEnabled(enabled)

    override suspend fun setExternalCtrlEnabled(
        enabled: Boolean,
        openWebUi: Boolean
    ) = controller.setExternalCtrlEnabled(
        enabled,
        openWebUi = openWebUi
    )

    override suspend fun updateEndpointConfig(
        config: RuntimeEndpointConfig
    ) = controller.updateEndpointConfig(config)

    override suspend fun sampleRealTraffic(mode: String) =
        controller.sampleRealTraffic(mode)

    override suspend fun scanExternalReferences() =
        controller.scanExternalReferences()
}

/**
 * macOS 控制器适配器
 *
 * 不调用 Windows 的系统代理实现。
 * macOS 控制器的四个开关方法返回 Result<Unit>，
 * 在这里转换为统一接口要求的 Result<String>。
 */
private class MacOSControllerAdapter(
    private val controller: MacOSMihomoController
) : DesktopMihomoController {

    override fun isRunning() =
        controller.isRunning()

    override fun syncEffectiveAddressesFromConfig() =
        controller.syncEffectiveAddressesFromConfig()

    override suspend fun startCore() =
        controller.startCore()

    override suspend fun stopCore() =
        controller.stopCore()

    override suspend fun setSystemProxy(
        enabled: Boolean,
        listenAddress: String?
    ) = controller.setSystemProxy(
        enabled,
        listenAddress
    )

    override suspend fun setMode(mode: String) =
        controller.setMode(mode)

    override suspend fun setTunEnabled(enabled: Boolean): Result<String> {
        return controller.setTunEnabled(enabled).map {
            if (enabled) "TUN 已开启" else "TUN 已关闭"
        }
    }

    override suspend fun setDnsEnabled(enabled: Boolean): Result<String> {
        return controller.setDnsEnabled(enabled).map {
            if (enabled) "DNS 已开启" else "DNS 已关闭"
        }
    }

    override suspend fun setHttpSocksEnabled(enabled: Boolean): Result<String> {
        return controller.setHttpSocksEnabled(enabled).map {
            if (enabled) {
                "HTTP 与 Socks5 已开启"
            } else {
                "HTTP 与 Socks5 已关闭"
            }
        }
    }

    override suspend fun setExternalCtrlEnabled(
        enabled: Boolean,
        openWebUi: Boolean
    ): Result<String> {
        return controller.setExternalCtrlEnabled(enabled).map {
            if (enabled) {
                "外部控制已开启"
            } else {
                "外部控制已关闭"
            }
        }
    }

    override suspend fun updateEndpointConfig(
        config: RuntimeEndpointConfig
    ) = controller.updateEndpointConfig(config)

    override suspend fun sampleRealTraffic(mode: String) =
        controller.sampleRealTraffic(mode)

    override suspend fun scanExternalReferences() =
        controller.scanExternalReferences()
}

/**
 * 优先加载高清 PNG 应用图标
 * 兼容连字符与下划线命名，未找到 PNG 时回退 .ico 最高清图层
 */
private fun loadAppBufferedImage(): BufferedImage? {
    val baseNames = listOf(
        "clash-multiplatform",
        "clash_multiplatform",
        "clash",
        "app",
        "icon",
        "logo"
    )

    val pngNames = baseNames.flatMap { name ->
        listOf(
            "${name.replace('_', '-')}.png",
            "${name.replace('-', '_')}.png",
            "$name.png"
        )
    }.distinct()

    val icoNames = baseNames.flatMap { name ->
        listOf(
            "${name.replace('_', '-')}.ico",
            "${name.replace('-', '_')}.ico",
            "$name.ico"
        )
    }.distinct()

    for (fileName in pngNames) {
        val stream =
            Thread.currentThread().contextClassLoader
                ?.getResourceAsStream(fileName)

        if (stream != null) {
            try {
                val image = stream.use { ImageIO.read(it) }
                if (image != null) return image
            } catch (_: Exception) {
            }
        }
    }

    val searchDirs = listOf(
        File("shared/src/commonMain/composeResources/drawable"),
        File("../shared/src/commonMain/composeResources/drawable"),
        File("../../shared/src/commonMain/composeResources/drawable"),
        File("composeApp/src/commonMain/composeResources/drawable"),
        File("desktopApp/src/main/resources"),
        File("src/main/resources"),
        File("."),
        File(".."),
        File("../..")
    )

    for (dir in searchDirs) {
        if (!dir.exists() || !dir.isDirectory) continue

        for (fileName in pngNames) {
            val file = File(dir, fileName)

            if (!file.exists() || !file.isFile) continue

            try {
                val image = ImageIO.read(file)
                if (image != null) return image
            } catch (_: Exception) {
            }
        }
    }

    for (fileName in icoNames) {
        val stream =
            Thread.currentThread().contextClassLoader
                ?.getResourceAsStream(fileName)

        if (stream != null) {
            try {
                val image = stream.use {
                    decodeIcoEntry(it.readBytes())
                }
                if (image != null) return image
            } catch (_: Exception) {
            }
        }
    }

    for (dir in searchDirs) {
        if (!dir.exists() || !dir.isDirectory) continue

        for (fileName in icoNames) {
            val file = File(dir, fileName)

            if (!file.exists() || !file.isFile) continue

            try {
                val image =
                    ImageIO.read(file) ?: decodeIcoEntry(file.readBytes())

                if (image != null) return image
            } catch (_: Exception) {
            }
        }
    }

    return null
}

private fun decodeIcoEntry(bytes: ByteArray): BufferedImage? {
    if (bytes.size < 22) return null

    val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

    val reserved = buf.short.toInt()
    val type = buf.short.toInt()
    val count = buf.short.toInt() and 0xFFFF

    if (reserved != 0 || type != 1 || count <= 0) return null

    var bestImage: BufferedImage? = null
    var bestScore = -1L

    for (i in 0 until count) {
        val entryOffset = 6 + i * 16

        if (entryOffset + 16 > bytes.size) break

        val rawW = bytes[entryOffset].toInt() and 0xFF
        val rawH = bytes[entryOffset + 1].toInt() and 0xFF
        val bpp = buf.getShort(entryOffset + 6).toInt() and 0xFFFF

        val w = if (rawW == 0) 256 else rawW
        val h = if (rawH == 0) 256 else rawH

        val size = buf.getInt(entryOffset + 8)
        val offset = buf.getInt(entryOffset + 12)

        if (size <= 0 || offset < 0 || offset + size > bytes.size) continue

        val entryBytes = bytes.copyOfRange(offset, offset + size)

        val decoded = try {
            ImageIO.read(ByteArrayInputStream(entryBytes))
        } catch (_: Exception) {
            null
        } ?: continue

        val score = w.toLong() * h.toLong() * 1000L + bpp

        if (score > bestScore) {
            bestScore = score
            bestImage = decoded
        }
    }

    return bestImage
}

/**
 * 阶梯式双三次平滑缩放
 * 避免高分辨率大图直接缩小时产生锯齿
 */
private fun scaleImageSmooth(
    src: BufferedImage,
    targetSize: Int
): BufferedImage {

    var current = BufferedImage(
        src.width,
        src.height,
        BufferedImage.TYPE_INT_ARGB
    ).apply {
        val g0 = createGraphics()
        g0.drawImage(src, 0, 0, null)
        g0.dispose()
    }

    var w = current.width
    var h = current.height

    while (w / 2 >= targetSize && h / 2 >= targetSize) {
        w /= 2
        h /= 2

        val step = BufferedImage(
            w,
            h,
            BufferedImage.TYPE_INT_ARGB
        )

        val g = step.createGraphics()

        g.setRenderingHint(
            RenderingHints.KEY_INTERPOLATION,
            RenderingHints.VALUE_INTERPOLATION_BICUBIC
        )

        g.setRenderingHint(
            RenderingHints.KEY_RENDERING,
            RenderingHints.VALUE_RENDER_QUALITY
        )

        g.setRenderingHint(
            RenderingHints.KEY_ANTIALIASING,
            RenderingHints.VALUE_ANTIALIAS_ON
        )

        g.setRenderingHint(
            RenderingHints.KEY_ALPHA_INTERPOLATION,
            RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY
        )

        g.drawImage(current, 0, 0, w, h, null)
        g.dispose()

        current = step
    }

    if (w == targetSize && h == targetSize) {
        return current
    }

    val dst = BufferedImage(
        targetSize,
        targetSize,
        BufferedImage.TYPE_INT_ARGB
    )

    val g2 = dst.createGraphics()

    g2.setRenderingHint(
        RenderingHints.KEY_INTERPOLATION,
        RenderingHints.VALUE_INTERPOLATION_BICUBIC
    )

    g2.setRenderingHint(
        RenderingHints.KEY_RENDERING,
        RenderingHints.VALUE_RENDER_QUALITY
    )

    g2.setRenderingHint(
        RenderingHints.KEY_ANTIALIASING,
        RenderingHints.VALUE_ANTIALIAS_ON
    )

    g2.setRenderingHint(
        RenderingHints.KEY_ALPHA_INTERPOLATION,
        RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY
    )

    g2.drawImage(current, 0, 0, targetSize, targetSize, null)
    g2.dispose()

    return dst
}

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
            .background(
                if (hovered) hoverColor else Color.Transparent
            )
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

@Composable
private fun MinimizeIcon(
    color: Color = Color(0xFF1E293B)
) {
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

@Composable
private fun CloseIcon(
    color: Color = Color(0xFF1E293B)
) {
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
            style = Stroke(
                width = 2.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        )
    }
}

fun main() = application {

    val contentWidth = 800.dp
    val contentHeight = 600.dp

    val windowState = rememberWindowState(
        width = contentWidth,
        height = contentHeight
    )

    val baseIconImage = remember {
        loadAppBufferedImage()
    }

    val taskbarIcons = remember(baseIconImage) {
        baseIconImage?.let { base ->
            listOf(16, 24, 32, 48, 64, 128, 256).map { size ->
                scaleImageSmooth(base, size)
            }
        }.orEmpty()
    }

    val taskbarWindowPainter = remember(baseIconImage) {
        baseIconImage?.let {
            BitmapPainter(
                image = scaleImageSmooth(it, 64).toComposeImageBitmap(),
                filterQuality = FilterQuality.High
            )
        }
    }

    Window(
        onCloseRequest = ::exitApplication,
        state = windowState,
        title = "ClashPlatform",
        icon = taskbarWindowPainter,
        undecorated = true,
        transparent = true
    ) {

        // =====================================================
        // 平台识别
        // =====================================================

        val desktopPlatform = remember {
            detectDesktopPlatform()
        }

        LaunchedEffect(desktopPlatform) {
            println("[Platform] 当前桌面平台：$desktopPlatform")
        }

        // =====================================================
        // 根据当前系统选择 Mihomo 控制器
        // Windows 和 macOS 使用独立实现
        // =====================================================

        val mihomoController = remember(desktopPlatform) {
            when (desktopPlatform) {

                DesktopPlatform.WINDOWS -> {
                    println("[Platform] 使用 Windows Mihomo Controller")

                    WindowsControllerAdapter(
                        WindowsMihomoController()
                    )
                }

                DesktopPlatform.MACOS -> {
                    println("[Platform] 使用 macOS Mihomo Controller")

                    MacOSControllerAdapter(
                        MacOSMihomoController()
                    )
                }

                DesktopPlatform.OTHER -> {
                    error(
                        "当前操作系统暂不支持：" +
                            System.getProperty("os.name")
                    )
                }
            }
        }

        val coroutineScope = rememberCoroutineScope()
        val windowShape = RoundedCornerShape(10.dp)

        var activeMode by remember {
            mutableStateOf("规则")
        }

        var activeProfileName by remember {
            mutableStateOf<String?>(null)
        }

        var proxyOrTrafficActive by remember {
            mutableStateOf(false)
        }

        // 供设置页与概览页共享的端点/端口配置与卡片运行参数

        var endpointConfig by remember {
            mutableStateOf(RuntimeEndpointConfig())
        }

        var cardsRuntimeInfo by remember {
            mutableStateOf(
                mihomoController.syncEffectiveAddressesFromConfig()
            )
        }

        val proxiesClient = remember(cardsRuntimeInfo) {
            MihomoProxiesClient(
                baseUrlProvider = {
                    cardsRuntimeInfo.externalCtrlListen
                }
            )
        }

        var speeds by remember {
            mutableStateOf(RealtimeTrafficSpeeds())
        }

        var incomingDeltaStats by remember {
            mutableStateOf<PersistentTrafficStats?>(null)
        }

        var activeConnectionsList by remember {
            mutableStateOf<List<ActiveConnectionInfo>>(emptyList())
        }

        var externalRefsList by remember {
            mutableStateOf<List<ExternalReferenceInfo>>(emptyList())
        }

        var liveConnectionsCount by remember {
            mutableStateOf(0L)
        }

        DisposableEffect(window, taskbarIcons) {
            window.minimumSize = Dimension(300, 400)

            if (taskbarIcons.isNotEmpty()) {
                window.iconImages = taskbarIcons.toMutableList()
            }

            onDispose { }
        }

        DisposableEffect(Unit) {
            onDispose {
                coroutineScope.launch {
                    mihomoController.setSystemProxy(false)
                    mihomoController.stopCore()
                }
            }
        }

        LaunchedEffect(proxyOrTrafficActive, activeMode) {

            if (!proxyOrTrafficActive) {
                speeds = RealtimeTrafficSpeeds()
                activeConnectionsList = emptyList()

                externalRefsList =
                    mihomoController.scanExternalReferences()

                liveConnectionsCount = 0L

                return@LaunchedEffect
            }

            while (true) {
                val sample =
                    mihomoController.sampleRealTraffic(activeMode)

                speeds = sample.speeds
                incomingDeltaStats = sample.deltaStats
                activeConnectionsList = sample.activeConnectionsList
                externalRefsList = sample.externalRefsList
                liveConnectionsCount = sample.activeConnections

                delay(1000L)
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .clip(windowShape),
            shape = windowShape,
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(
                1.dp,
                Color(0xFFCBD5E1)
            ),
            shadowElevation = 0.dp
        ) {

            Column(
                modifier = Modifier.fillMaxSize()
            ) {

                WindowDraggableArea {

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .background(Color(0xFFF1F5F9))
                            .padding(
                                start = 12.dp,
                                end = 8.dp
                            )
                    ) {

                        val isCompactTitle = maxWidth < 360.dp

                        val sideReserve = if (isCompactTitle) {
                            84.dp
                        } else {
                            112.dp
                        }

                        Text(
                            text = "ClashPlatform",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = if (isCompactTitle) {
                                    13.sp
                                } else {
                                    14.sp
                                }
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

                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {

                            TitleBarButton(
                                onClick = {
                                    windowState.isMinimized = true
                                },
                                buttonSize = 36
                            ) { hovered ->

                                MinimizeIcon(
                                    color = if (hovered) {
                                        Color(0xFF0F172A)
                                    } else {
                                        Color(0xFF1E293B)
                                    }
                                )
                            }

                            TitleBarButton(
                                onClick = {
                                    exitApplication()
                                },
                                buttonSize = 40,
                                hoverColor = Color(0xFFEF4444)
                            ) { hovered ->

                                CloseIcon(
                                    color = if (hovered) {
                                        Color.White
                                    } else {
                                        Color(0xFF1E293B)
                                    }
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = Color(0xFFE2E8F0)
                )

                Box(
                    modifier = Modifier.weight(1f)
                ) {

                    App(
                        onSystemProxyToggle = { targetEnabled, onDone ->

                            coroutineScope.launch {

                                if (targetEnabled) {

                                    val r1 = mihomoController.startCore()

                                    if (r1.isFailure) {
                                        proxyOrTrafficActive =
                                            mihomoController.isRunning()

                                        onDone(
                                            false,
                                            r1.exceptionOrNull()?.message
                                                ?: "Mihomo 启动失败",
                                            null
                                        )

                                        return@launch
                                    }

                                    cardsRuntimeInfo =
                                        mihomoController.syncEffectiveAddressesFromConfig()

                                    val listenAddr =
                                        cardsRuntimeInfo.systemProxyListen

                                    val r2 = mihomoController.setSystemProxy(
                                        true,
                                        listenAddr
                                    )

                                    if (r2.isFailure) {
                                        mihomoController.stopCore()
                                        proxyOrTrafficActive = false

                                        onDone(
                                            false,
                                            r2.exceptionOrNull()?.message,
                                            null
                                        )

                                        return@launch
                                    }

                                    proxyOrTrafficActive = true

                                    onDone(
                                        true,
                                        null,
                                        r2.getOrNull() ?: listenAddr
                                    )

                                } else {

                                    mihomoController.setSystemProxy(false)
                                    mihomoController.stopCore()

                                    proxyOrTrafficActive = false

                                    onDone(
                                        true,
                                        null,
                                        null
                                    )
                                }
                            }
                        },

                        onModeChange = { mode, onDone ->

                            coroutineScope.launch {

                                val res =
                                    mihomoController.setMode(mode)

                                activeMode = mode

                                onDone(
                                    res.isSuccess,
                                    res.exceptionOrNull()?.message
                                        ?: "已切换到 $mode 模式"
                                )
                            }
                        },

                        onTunToggle = { enabled, onDone ->

                            coroutineScope.launch {

                                val res =
                                    mihomoController.setTunEnabled(enabled)

                                cardsRuntimeInfo =
                                    mihomoController.syncEffectiveAddressesFromConfig()

                                if (enabled && mihomoController.isRunning()) {
                                    proxyOrTrafficActive = true
                                }

                                onDone(
                                    res.isSuccess,
                                    res.getOrNull()
                                        ?: res.exceptionOrNull()?.message
                                )
                            }
                        },

                        onDnsToggle = { enabled, onDone ->

                            coroutineScope.launch {

                                val res =
                                    mihomoController.setDnsEnabled(enabled)

                                cardsRuntimeInfo =
                                    mihomoController.syncEffectiveAddressesFromConfig()

                                onDone(
                                    res.isSuccess,
                                    res.getOrNull()
                                        ?: res.exceptionOrNull()?.message
                                )
                            }
                        },

                        onHttpSocksToggle = { enabled, onDone ->

                            coroutineScope.launch {

                                val res =
                                    mihomoController.setHttpSocksEnabled(enabled)

                                cardsRuntimeInfo =
                                    mihomoController.syncEffectiveAddressesFromConfig()

                                if (enabled && mihomoController.isRunning()) {
                                    proxyOrTrafficActive = true
                                }

                                onDone(
                                    res.isSuccess,
                                    res.getOrNull()
                                        ?: res.exceptionOrNull()?.message
                                )
                            }
                        },

                        onExternalCtrlToggle = { enabled, onDone ->

                            coroutineScope.launch {

                                val res =
                                    mihomoController.setExternalCtrlEnabled(
                                        enabled,
                                        openWebUi = false
                                    )

                                cardsRuntimeInfo =
                                    mihomoController.syncEffectiveAddressesFromConfig()

                                if (enabled && mihomoController.isRunning()) {
                                    proxyOrTrafficActive = true
                                }

                                onDone(
                                    res.isSuccess,
                                    res.getOrNull()
                                        ?: res.exceptionOrNull()?.message
                                )
                            }
                        },

                        onManageExternalRefs = {
                            coroutineScope.launch {
                                externalRefsList =
                                    mihomoController.scanExternalReferences()

                                println(
                                    "[Overview] External references refreshed"
                                )
                            }

                            println(
                                "[Overview] Manage external references clicked"
                            )
                        },

                        onClearStats = {
                            incomingDeltaStats = null

                            println(
                                "[Overview] Persistent traffic stats cleared"
                            )
                        },

                        speeds = speeds,
                        incomingDeltaStats = incomingDeltaStats,
                        activeConnectionsList = activeConnectionsList,
                        externalRefsList = externalRefsList,
                        liveConnectionsCount = liveConnectionsCount,
                        cardsRuntimeInfo = cardsRuntimeInfo,
                        endpointConfig = endpointConfig,

                        onSaveEndpointConfig = { updatedConfig ->

                            coroutineScope.launch {

                                val res =
                                    mihomoController.updateEndpointConfig(
                                        updatedConfig
                                    )

                                if (res.isSuccess) {
                                    endpointConfig = updatedConfig
                                    cardsRuntimeInfo = res.getOrThrow()
                                }
                            }
                        },

                        activeMode = activeMode,
                        activeProfileName = activeProfileName,

                        onActiveProfileChanged = { profileName, _ ->

                            activeProfileName = profileName

                            cardsRuntimeInfo =
                                mihomoController.syncEffectiveAddressesFromConfig()

                            coroutineScope.launch {
                                externalRefsList =
                                    mihomoController.scanExternalReferences()
                            }
                        },

                        onFetchProxiesGroups = {

                            val apiResult =
                                proxiesClient.fetchGroups()

                            val apiGroups =
                                apiResult.getOrNull().orEmpty()

                            if (apiGroups.isNotEmpty()) {
                                Result.success(apiGroups)
                            } else {
                                val yamlGroups =
                                    parseProxyGroupsFromYamlFile()

                                if (yamlGroups.isNotEmpty()) {
                                    Result.success(yamlGroups)
                                } else {
                                    apiResult
                                }
                            }
                        },

                        onSelectProxyNode = { groupName, nodeName ->
                            proxiesClient.selectProxy(
                                groupName,
                                nodeName
                            )
                        },

                        onTestProxyGroupDelay = { _, nodeNames ->
                            proxiesClient.testGroupDelays(nodeNames)
                        }
                    )
                }
            }
        }
    }
}
