package com.reid.clash.main.pages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Properties
import javax.imageio.ImageIO
import kotlin.math.roundToInt

/**
 * 永久累计流量与连接统计状态（仅在手动点击“清除统计信息”或卸载重装清除数据目录时归零）
 */
data class PersistentTrafficStats(
    val connectedCount: Long = 0L,
    val forwardedCount: Long = 0L,
    val directUploadBytes: Long = 0L,
    val directDownloadBytes: Long = 0L,
    val proxyUploadBytes: Long = 0L,
    val proxyDownloadBytes: Long = 0L
) {
    fun plusDelta(
        deltaConnected: Long = 0L,
        deltaForwarded: Long = 0L,
        deltaDirectUpload: Long = 0L,
        deltaDirectDownload: Long = 0L,
        deltaProxyUpload: Long = 0L,
        deltaProxyDownload: Long = 0L
    ): PersistentTrafficStats = copy(
        connectedCount = (connectedCount + deltaConnected).coerceAtLeast(0L),
        forwardedCount = (forwardedCount + deltaForwarded).coerceAtLeast(0L),
        directUploadBytes = (directUploadBytes + deltaDirectUpload).coerceAtLeast(0L),
        directDownloadBytes = (directDownloadBytes + deltaDirectDownload).coerceAtLeast(0L),
        proxyUploadBytes = (proxyUploadBytes + deltaProxyUpload).coerceAtLeast(0L),
        proxyDownloadBytes = (proxyDownloadBytes + deltaProxyDownload).coerceAtLeast(0L)
    )
}

data class RealtimeTrafficSpeeds(
    val directUploadSpeed: String = "0 Bytes/s",
    val directDownloadSpeed: String = "0 Bytes/s",
    val proxyUploadSpeed: String = "0 Bytes/s",
    val proxyDownloadSpeed: String = "0 Bytes/s"
)

private object PersistentStatsStore {
    private val statsFile: File by lazy {
        val localAppData = System.getenv("LOCALAPPDATA")
        val baseDir = if (!localAppData.isNullOrBlank()) {
            File(localAppData, "ClashPlatform")
        } else {
            File(System.getProperty("user.home"), ".clash-platform")
        }
        if (!baseDir.exists()) {
            baseDir.mkdirs()
        }
        File(baseDir, "persistent_traffic_stats.properties")
    }

    fun load(): PersistentTrafficStats {
        if (!statsFile.exists() || !statsFile.isFile) {
            return PersistentTrafficStats()
        }
        return try {
            val props = Properties()
            statsFile.inputStream().use { props.load(it) }
            PersistentTrafficStats(
                connectedCount = props.getProperty("connectedCount", "0").toLongOrNull() ?: 0L,
                forwardedCount = props.getProperty("forwardedCount", "0").toLongOrNull() ?: 0L,
                directUploadBytes = props.getProperty("directUploadBytes", "0").toLongOrNull() ?: 0L,
                directDownloadBytes = props.getProperty("directDownloadBytes", "0").toLongOrNull() ?: 0L,
                proxyUploadBytes = props.getProperty("proxyUploadBytes", "0").toLongOrNull() ?: 0L,
                proxyDownloadBytes = props.getProperty("proxyDownloadBytes", "0").toLongOrNull() ?: 0L
            )
        } catch (_: Exception) {
            PersistentTrafficStats()
        }
    }

    fun save(stats: PersistentTrafficStats) {
        try {
            val props = Properties().apply {
                setProperty("connectedCount", stats.connectedCount.toString())
                setProperty("forwardedCount", stats.forwardedCount.toString())
                setProperty("directUploadBytes", stats.directUploadBytes.toString())
                setProperty("directDownloadBytes", stats.directDownloadBytes.toString())
                setProperty("proxyUploadBytes", stats.proxyUploadBytes.toString())
                setProperty("proxyDownloadBytes", stats.proxyDownloadBytes.toString())
            }
            statsFile.outputStream().use { props.store(it, "Persistent ClashPlatform Traffic Stats") }
        } catch (_: Exception) {
        }
    }

    fun clear(): PersistentTrafficStats {
        val empty = PersistentTrafficStats()
        save(empty)
        return empty
    }
}

private fun formatByteSize(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    if (safe < 1024L) return "$safe Bytes"
    val kib = safe / 1024.0
    if (kib < 1024.0) return String.format("%.2f KiB", kib)
    val mib = kib / 1024.0
    if (mib < 1024.0) return String.format("%.2f MiB", mib)
    val gib = mib / 1024.0
    return String.format("%.2f GiB", gib)
}

@Composable
fun OverviewPage(
    onSystemProxyToggle: ((targetEnabled: Boolean, onDone: (success: Boolean, message: String?, listenAddress: String?) -> Unit) -> Unit)? = null,
    onModeChange: ((mode: String, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)? = null,
    onTunToggle: ((enabled: Boolean, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)? = null,
    onDnsToggle: ((enabled: Boolean, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)? = null,
    onHttpSocksToggle: ((enabled: Boolean, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)? = null,
    onExternalCtrlToggle: ((enabled: Boolean, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)? = null,
    onManageExternalRefs: (() -> Unit)? = null,
    onClearStats: (() -> Unit)? = null,
    speeds: RealtimeTrafficSpeeds = RealtimeTrafficSpeeds(),
    /**
     * 外部推送的“本次新增增量”（非首次加载时累加进永久统计并自动持久化）
     */
    incomingDeltaStats: PersistentTrafficStats? = null,
    activeProfileName: String? = null
) {
    var selectedMode by remember { mutableStateOf("规则") }
    var systemProxy by remember { mutableStateOf(false) }
    var systemProxyListenAddress by remember { mutableStateOf<String?>(null) }
    var tunEnabled by remember { mutableStateOf(false) }
    var dnsEnabled by remember { mutableStateOf(false) }
    var httpSocksEnabled by remember { mutableStateOf(false) }
    var externalCtrlEnabled by remember { mutableStateOf(false) }

    var modeLoading by remember { mutableStateOf(false) }
    var proxyLoading by remember { mutableStateOf(false) }
    var tunLoading by remember { mutableStateOf(false) }
    var dnsLoading by remember { mutableStateOf(false) }
    var httpSocksLoading by remember { mutableStateOf(false) }
    var externalCtrlLoading by remember { mutableStateOf(false) }

    var statusTip by remember { mutableStateOf<String?>(null) }

    // 永久累计统计：启动时直接从本地持久化文件读取，除非点击“清除统计信息”否则永不清零
    var totalStats by remember { mutableStateOf(PersistentStatsStore.load()) }

    LaunchedEffect(incomingDeltaStats) {
        val delta = incomingDeltaStats ?: return@LaunchedEffect
        val updated = totalStats.plusDelta(
            deltaConnected = delta.connectedCount,
            deltaForwarded = delta.forwardedCount,
            deltaDirectUpload = delta.directUploadBytes,
            deltaDirectDownload = delta.directDownloadBytes,
            deltaProxyUpload = delta.proxyUploadBytes,
            deltaProxyDownload = delta.proxyDownloadBytes
        )
        totalStats = updated
        PersistentStatsStore.save(updated)
    }

    val density = LocalDensity.current
    val logoTargetPx = with(density) { (34.dp.toPx() * 2f).roundToInt().coerceAtLeast(68) }
    val questionTargetPx = with(density) { (22.dp.toPx() * 2f).roundToInt().coerceAtLeast(44) }

    val resolvedLogoBitmap = remember(logoTargetPx) {
        loadPreferredPngOrIco(
            baseNames = listOf("clash-multiplatform", "clash_multiplatform", "clash", "app", "icon", "logo"),
            targetPx = logoTargetPx
        )
    }

    val resolvedQuestionBitmap = remember(questionTargetPx) {
        loadPreferredPngOrIco(
            baseNames = listOf("question", "help", "info"),
            targetPx = questionTargetPx
        )
    }

    val modes = listOf("直连", "全局", "规则", "脚本")

    val handleModeSelect: (String) -> Unit = { targetMode ->
        if (!modeLoading && targetMode != selectedMode) {
            if (onModeChange == null) {
                selectedMode = targetMode
            } else {
                modeLoading = true
                onModeChange(targetMode) { success, msg ->
                    if (success) {
                        selectedMode = targetMode
                    }
                    modeLoading = false
                    if (!msg.isNullOrBlank()) {
                        statusTip = msg
                    }
                }
            }
        }
    }

    val handleSystemProxyChange: (Boolean) -> Unit = { targetEnabled ->
        if (!proxyLoading) {
            if (onSystemProxyToggle == null) {
                statusTip = "系统代理功能尚未连接"
            } else {
                proxyLoading = true
                statusTip = if (targetEnabled) {
                    "正在启动 Mihomo..."
                } else {
                    "正在关闭系统代理..."
                }

                onSystemProxyToggle(targetEnabled) { success, msg, listenAddr ->
                    if (success) {
                        systemProxy = targetEnabled
                        systemProxyListenAddress = if (targetEnabled) listenAddr else null
                    }
                    proxyLoading = false
                    statusTip = msg ?: if (success) {
                        if (targetEnabled) {
                            "Mihomo 已启动，系统代理已开启"
                        } else {
                            "系统代理已关闭"
                        }
                    } else {
                        "操作失败"
                    }
                }
            }
        }
    }

    val handleTunChange: (Boolean) -> Unit = { targetEnabled ->
        if (!tunLoading) {
            if (onTunToggle == null) {
                tunEnabled = targetEnabled
            } else {
                tunLoading = true
                onTunToggle(targetEnabled) { success, msg ->
                    if (success) tunEnabled = targetEnabled
                    tunLoading = false
                    if (!msg.isNullOrBlank()) statusTip = msg
                }
            }
        }
    }

    val handleDnsChange: (Boolean) -> Unit = { targetEnabled ->
        if (!dnsLoading) {
            if (onDnsToggle == null) {
                dnsEnabled = targetEnabled
            } else {
                dnsLoading = true
                onDnsToggle(targetEnabled) { success, msg ->
                    if (success) dnsEnabled = targetEnabled
                    dnsLoading = false
                    if (!msg.isNullOrBlank()) statusTip = msg
                }
            }
        }
    }

    val handleHttpSocksChange: (Boolean) -> Unit = { targetEnabled ->
        if (!httpSocksLoading) {
            if (onHttpSocksToggle == null) {
                httpSocksEnabled = targetEnabled
            } else {
                httpSocksLoading = true
                onHttpSocksToggle(targetEnabled) { success, msg ->
                    if (success) httpSocksEnabled = targetEnabled
                    httpSocksLoading = false
                    if (!msg.isNullOrBlank()) statusTip = msg
                }
            }
        }
    }

    val handleExternalCtrlChange: (Boolean) -> Unit = { targetEnabled ->
        if (!externalCtrlLoading) {
            if (onExternalCtrlToggle == null) {
                externalCtrlEnabled = targetEnabled
            } else {
                externalCtrlLoading = true
                onExternalCtrlToggle(targetEnabled) { success, msg ->
                    if (success) externalCtrlEnabled = targetEnabled
                    externalCtrlLoading = false
                    if (!msg.isNullOrBlank()) statusTip = msg
                }
            }
        }
    }

    val handleClearStats: () -> Unit = {
        totalStats = PersistentStatsStore.clear()
        onClearStats?.invoke()
        statusTip = "已清除累计统计信息"
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
    ) {
        val isTwoColumn = maxWidth >= 700.dp

        Column(
            modifier = Modifier
                .then(
                    if (maxWidth > 840.dp) Modifier.width(820.dp)
                    else Modifier.fillMaxWidth()
                )
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isTwoColumn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    LeftOverviewColumn(
                        logoBitmap = resolvedLogoBitmap,
                        questionBitmap = resolvedQuestionBitmap,
                        speeds = speeds,
                        totalStats = totalStats,
                        activeProfileName = activeProfileName,
                        onManageExternalRefs = onManageExternalRefs,
                        onClearStats = handleClearStats,
                        modifier = Modifier.weight(1f)
                    )

                    RightOverviewColumn(
                        modes = modes,
                        selectedMode = selectedMode,
                        modeLoading = modeLoading,
                        onSelectMode = handleModeSelect,
                        systemProxy = systemProxy,
                        systemProxyListenAddress = systemProxyListenAddress,
                        onSystemProxyChange = handleSystemProxyChange,
                        proxyLoading = proxyLoading,
                        tunEnabled = tunEnabled,
                        tunLoading = tunLoading,
                        onTunChange = handleTunChange,
                        dnsEnabled = dnsEnabled,
                        dnsLoading = dnsLoading,
                        onDnsChange = handleDnsChange,
                        httpSocksEnabled = httpSocksEnabled,
                        httpSocksLoading = httpSocksLoading,
                        onHttpSocksChange = handleHttpSocksChange,
                        externalCtrlEnabled = externalCtrlEnabled,
                        externalCtrlLoading = externalCtrlLoading,
                        onExternalCtrlChange = handleExternalCtrlChange,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                LeftOverviewColumn(
                    logoBitmap = resolvedLogoBitmap,
                    questionBitmap = resolvedQuestionBitmap,
                    speeds = speeds,
                    totalStats = totalStats,
                    activeProfileName = activeProfileName,
                    onManageExternalRefs = onManageExternalRefs,
                    onClearStats = handleClearStats,
                    modifier = Modifier.fillMaxWidth()
                )

                RightOverviewColumn(
                    modes = modes,
                    selectedMode = selectedMode,
                    modeLoading = modeLoading,
                    onSelectMode = handleModeSelect,
                    systemProxy = systemProxy,
                    systemProxyListenAddress = systemProxyListenAddress,
                    onSystemProxyChange = handleSystemProxyChange,
                    proxyLoading = proxyLoading,
                    tunEnabled = tunEnabled,
                    tunLoading = tunLoading,
                    onTunChange = handleTunChange,
                    dnsEnabled = dnsEnabled,
                    dnsLoading = dnsLoading,
                    onDnsChange = handleDnsChange,
                    httpSocksEnabled = httpSocksEnabled,
                    httpSocksLoading = httpSocksLoading,
                    onHttpSocksChange = handleHttpSocksChange,
                    externalCtrlEnabled = externalCtrlEnabled,
                    externalCtrlLoading = externalCtrlLoading,
                    onExternalCtrlChange = handleExternalCtrlChange,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            statusTip?.let { message ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (proxyLoading) {
                        Color(0xFFD8E5FA)
                    } else {
                        Color(0xFFEEF1FA)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = message,
                        color = Color(0xFF26364A),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(
                            horizontal = 14.dp,
                            vertical = 10.dp
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun LeftOverviewColumn(
    logoBitmap: ImageBitmap?,
    questionBitmap: ImageBitmap?,
    speeds: RealtimeTrafficSpeeds,
    totalStats: PersistentTrafficStats,
    activeProfileName: String?,
    onManageExternalRefs: (() -> Unit)?,
    onClearStats: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (logoBitmap != null) {
                Image(
                    bitmap = logoBitmap,
                    contentDescription = "Clash Logo",
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.High,
                    modifier = Modifier.size(34.dp)
                )
            } else {
                FallbackBrandMark(
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }

            Text(
                text = "Clash",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Normal
            )
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFD8E5FA),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (questionBitmap != null) {
                    Image(
                        bitmap = questionBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    QuestionCircleIcon(
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column {
                    Text(
                        text = if (!activeProfileName.isNullOrBlank()) "运行中" else "无配置文件",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (!activeProfileName.isNullOrBlank()) {
                            "正在使用 $activeProfileName。"
                        } else {
                            "没有激活的配置文件。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                    )
                }
            }
        }

        if (activeProfileName.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = Color(0xFF566171),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "激活一个配置文件以转发流量。",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.White,
            border = BorderStroke(1.dp, Color(0xFFE1E8F2)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth()) {
                    TrafficItem("↑ 直连", speeds.directUploadSpeed, Modifier.weight(1f))
                    TrafficItem("↓ 直连", speeds.directDownloadSpeed, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth()) {
                    TrafficItem("↑ 代理", speeds.proxyUploadSpeed, Modifier.weight(1f))
                    TrafficItem("↓ 代理", speeds.proxyDownloadSpeed, Modifier.weight(1f))
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFEEF1FA),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                StatLine("已连接", totalStats.connectedCount.toString())
                StatLine("已转发", totalStats.forwardedCount.toString())
                StatLine("直连上传", formatByteSize(totalStats.directUploadBytes))
                StatLine("直连下载", formatByteSize(totalStats.directDownloadBytes))
                StatLine("代理上传", formatByteSize(totalStats.proxyUploadBytes))
                StatLine("代理下载", formatByteSize(totalStats.proxyDownloadBytes))

                Spacer(Modifier.height(6.dp))

                Button(
                    onClick = { onManageExternalRefs?.invoke() },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("管理外部引用")
                }

                Button(
                    onClick = onClearStats,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("清除统计信息")
                }
            }
        }
    }
}

@Composable
private fun RightOverviewColumn(
    modes: List<String>,
    selectedMode: String,
    modeLoading: Boolean,
    onSelectMode: (String) -> Unit,
    systemProxy: Boolean,
    systemProxyListenAddress: String?,
    onSystemProxyChange: (Boolean) -> Unit,
    proxyLoading: Boolean,
    tunEnabled: Boolean,
    tunLoading: Boolean,
    onTunChange: (Boolean) -> Unit,
    dnsEnabled: Boolean,
    dnsLoading: Boolean,
    onDnsChange: (Boolean) -> Unit,
    httpSocksEnabled: Boolean,
    httpSocksLoading: Boolean,
    onHttpSocksChange: (Boolean) -> Unit,
    externalCtrlEnabled: Boolean,
    externalCtrlLoading: Boolean,
    onExternalCtrlChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFD8E5FA),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .padding(6.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                modes.forEach { mode ->
                    val active = selectedMode == mode

                    Surface(
                        onClick = { onSelectMode(mode) },
                        enabled = !modeLoading,
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) {
                            Color(0xFF28558D)
                        } else {
                            Color.Transparent
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = mode,
                                color = if (active) {
                                    Color.White
                                } else {
                                    Color(0xFF26364A)
                                },
                                fontWeight = if (active) {
                                    FontWeight.SemiBold
                                } else {
                                    FontWeight.Normal
                                }
                            )
                        }
                    }
                }
            }
        }

        OverviewSwitchCard(
            title = "系统代理",
            checked = systemProxy,
            onCheckedChange = onSystemProxyChange,
            enabled = !proxyLoading,
            listenAddress = if (systemProxy) systemProxyListenAddress else null
        )

        OverviewSwitchCard(
            title = "TUN",
            checked = tunEnabled,
            onCheckedChange = onTunChange,
            enabled = !tunLoading
        )
        OverviewSwitchCard(
            title = "DNS 服务器",
            checked = dnsEnabled,
            onCheckedChange = onDnsChange,
            enabled = !dnsLoading
        )
        OverviewSwitchCard(
            title = "HTTP 与 Socks5",
            checked = httpSocksEnabled,
            onCheckedChange = onHttpSocksChange,
            enabled = !httpSocksLoading
        )
        OverviewSwitchCard(
            title = "外部控制",
            checked = externalCtrlEnabled,
            onCheckedChange = onExternalCtrlChange,
            enabled = !externalCtrlLoading
        )
    }
}

private fun scaleImageStepwise(src: BufferedImage, targetSize: Int): BufferedImage {
    var current = BufferedImage(src.width, src.height, BufferedImage.TYPE_INT_ARGB).apply {
        val g0 = createGraphics()
        g0.drawImage(src, 0, 0, null)
        g0.dispose()
    }
    var w = current.width
    var h = current.height

    while (w / 2 >= targetSize && h / 2 >= targetSize) {
        w /= 2
        h /= 2
        val step = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = step.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY)
        g.drawImage(current, 0, 0, w, h, null)
        g.dispose()
        current = step
    }

    if (w == targetSize && h == targetSize) {
        return current
    }

    val dst = BufferedImage(targetSize, targetSize, BufferedImage.TYPE_INT_ARGB)
    val g2 = dst.createGraphics()
    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
    g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g2.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY)
    g2.drawImage(current, 0, 0, targetSize, targetSize, null)
    g2.dispose()
    return dst
}

private fun loadPreferredPngOrIco(
    baseNames: List<String>,
    targetPx: Int
): ImageBitmap? {
    val searchRoots = listOf(
        File("shared/src/commonMain/composeResources/drawable"),
        File("../shared/src/commonMain/composeResources/drawable"),
        File("../../shared/src/commonMain/composeResources/drawable"),
        File("composeApp/src/commonMain/composeResources/drawable"),
        File("desktopApp/src/main/resources"),
        File("."),
        File(".."),
        File("../..")
    )

    val expandedNames = baseNames.flatMap { name ->
        listOf(
            name.replace('-', '_'),
            name.replace('_', '-'),
            name
        )
    }.distinct()

    for (root in searchRoots) {
        if (!root.exists() || !root.isDirectory) continue

        for (name in expandedNames) {
            val pngFile = File(root, "$name.png")
            if (!pngFile.exists() || !pngFile.isFile) continue

            val image = try {
                ImageIO.read(pngFile)
            } catch (_: Exception) {
                null
            } ?: continue

            return scaleImageStepwise(image, targetPx).toComposeImageBitmap()
        }
    }

    for (root in searchRoots) {
        if (!root.exists() || !root.isDirectory) continue

        for (name in expandedNames) {
            val icoFile = File(root, "$name.ico")
            if (!icoFile.exists() || !icoFile.isFile) continue

            val image = try {
                decodeIcoEntry(icoFile.readBytes())
            } catch (_: Exception) {
                null
            } ?: continue

            return scaleImageStepwise(image, targetPx).toComposeImageBitmap()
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

@Composable
private fun FallbackBrandMark(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawCircle(color = tint.copy(alpha = 0.16f))
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.24f,
            center = Offset(size.width * 0.5f, size.height * 0.5f)
        )
    }
}

@Composable
private fun QuestionCircleIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawCircle(
            color = tint,
            style = Stroke(width = size.minDimension * 0.09f)
        )

        drawArc(
            color = tint,
            startAngle = -150f,
            sweepAngle = 225f,
            useCenter = false,
            topLeft = Offset(size.width * 0.34f, size.height * 0.25f),
            size = Size(size.width * 0.32f, size.height * 0.30f),
            style = Stroke(width = size.minDimension * 0.09f)
        )

        drawLine(
            color = tint,
            start = Offset(size.width * 0.5f, size.height * 0.55f),
            end = Offset(size.width * 0.5f, size.height * 0.64f),
            strokeWidth = size.minDimension * 0.09f
        )

        drawCircle(
            color = tint,
            radius = size.minDimension * 0.055f,
            center = Offset(size.width * 0.5f, size.height * 0.76f)
        )
    }
}

@Composable
private fun TrafficItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(Modifier.height(2.dp))

        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyMedium
        )

        Text(
            value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun OverviewSwitchCard(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    listenAddress: String? = null
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFD8E5FA),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFF26364A)
                )

                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    enabled = enabled
                )
            }

            if (checked && !listenAddress.isNullOrBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "监听在",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = listenAddress,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF26364A)
                    )
                }
            }
        }
    }
}