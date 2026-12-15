package com.reid.clash.main.pages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.awt.Desktop
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URI
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Properties
import javax.imageio.ImageIO
import kotlin.math.roundToInt

/**
 * 提供给【设置页】与【概览页】统一读写与修改的地址、端口与外部控制配置接口
 */
data class RuntimeEndpointConfig(
    val systemProxyAddress: String? = null,
    val tunAddress: String = "198.18.0.1/16",
    val tunAutoRoute: Boolean = true,
    val tunDnsHijack: Boolean = true,
    val tunStrictRoute: Boolean = true,
    val dnsListenAddress: String? = null,
    val dnsIpv6: Boolean = false,
    val dnsFakeIp: Boolean = true,
    val dnsHosts: Boolean = false,
    val httpSocksHost: String = "127.0.0.1",
    val httpSocksPort: Int? = null, // null 表示使用 config.yaml 中的 mixed-port（默认 7890）
    val httpSocksAuthEnabled: Boolean = false,
    val externalCtrlHost: String = "127.0.0.1",
    val externalCtrlPort: Int? = null, // null 表示使用 config.yaml 中的 external-controller（默认 9090）
    val externalCtrlAddress: String? = null,
    val externalCtrlSecret: String? = null,
    val externalWebUiUrl: String? = null // 自定义外部网页控制地址（如 http://127.0.0.1:9090/ui 或 metacubexd）
)

/**
 * 概览页右侧 5 张功能卡片的实时运行参数展示模型
 */
data class OverviewCardsRuntimeInfo(
    val systemProxyListen: String = "127.0.0.1:7890",
    val tunAddress: String = "198.18.0.1/16",
    val tunAutoRoute: Boolean = true,
    val tunDnsHijack: Boolean = true,
    val tunStrictRoute: Boolean = true,
    val dnsListen: String = "127.0.0.1:1053",
    val dnsIpv6: Boolean = false,
    val dnsFakeIp: Boolean = true,
    val dnsHosts: Boolean = false,
    val httpSocksListen: String = "127.0.0.1:7890",
    val httpSocksAuthEnabled: Boolean = false,
    val externalCtrlListen: String = "127.0.0.1:9090",
    val externalCtrlSecretEnabled: Boolean = false,
    val externalWebUiUrl: String? = null
)

/**
 * 结合 RuntimeEndpointConfig 与 FullAppSettings 生成实时概览卡片信息
 */
fun buildOverviewCardsRuntimeInfo(
    endpoint: RuntimeEndpointConfig,
    fullSettings: FullAppSettings? = null
): OverviewCardsRuntimeInfo {
    val resolvedHttpSocksListen = "${endpoint.httpSocksHost}:${endpoint.httpSocksPort ?: 7890}"
    val resolvedExternalCtrlListen = endpoint.externalCtrlAddress?.takeIf { it.isNotBlank() }
        ?: "${endpoint.externalCtrlHost}:${endpoint.externalCtrlPort ?: 9090}"
    val resolvedSysProxy = endpoint.systemProxyAddress?.takeIf { it.isNotBlank() }
        ?: resolvedHttpSocksListen
    val resolvedAuth = endpoint.httpSocksAuthEnabled || (fullSettings?.proxyUsers?.isNotEmpty() == true)
    val resolvedBoost = endpoint.tunStrictRoute || (fullSettings?.tunBoost == true)

    return OverviewCardsRuntimeInfo(
        systemProxyListen = resolvedSysProxy,
        tunAddress = endpoint.tunAddress,
        tunAutoRoute = endpoint.tunAutoRoute,
        tunDnsHijack = endpoint.tunDnsHijack,
        tunStrictRoute = resolvedBoost,
        dnsListen = endpoint.dnsListenAddress?.takeIf { it.isNotBlank() } ?: "127.0.0.1:1053",
        dnsIpv6 = endpoint.dnsIpv6,
        dnsFakeIp = endpoint.dnsFakeIp,
        dnsHosts = endpoint.dnsHosts,
        httpSocksListen = resolvedHttpSocksListen,
        httpSocksAuthEnabled = resolvedAuth,
        externalCtrlListen = resolvedExternalCtrlListen,
        externalCtrlSecretEnabled = !endpoint.externalCtrlSecret.isNullOrBlank(),
        externalWebUiUrl = endpoint.externalWebUiUrl
    )
}

/**
 * 当前活跃连接明细（域名/目标地址、进程名、代理链路与流量）
 */
data class ActiveConnectionInfo(
    val id: String,
    val hostOrTarget: String,
    val processName: String = "",
    val chainSummary: String = "",
    val uploadBytes: Long = 0L,
    val downloadBytes: Long = 0L
)

/**
 * 外部引用条目（rule-providers / proxy-providers / Geo 数据库等）
 */
data class ExternalReferenceInfo(
    val name: String,
    val type: String = "Provider",
    val detail: String = ""
)

/**
 * 永久累计流量与转发连接统计状态（仅在手动点击“清除统计信息”或卸载重装清除数据目录时归零）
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
        deltaForwarded: Long = 0L,
        deltaDirectUpload: Long = 0L,
        deltaDirectDownload: Long = 0L,
        deltaProxyUpload: Long = 0L,
        deltaProxyDownload: Long = 0L
    ): PersistentTrafficStats = copy(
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
                connectedCount = 0L,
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

private fun formatSpeedSize(bytesPerSec: Long): String {
    return "${formatByteSize(bytesPerSec)}/s"
}

private fun isDirectChain(chainSummary: String): Boolean {
    val upper = chainSummary.uppercase()
    return upper.contains("DIRECT") || chainSummary.contains("直连")
}

private fun openExternalWebUi(url: String) {
    try {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            Desktop.getDesktop().browse(URI(url))
        }
    } catch (_: Exception) {
    }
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
    onCloseAllConnections: (() -> Unit)? = null,
    onOpenExternalWebUi: ((url: String) -> Unit)? = null,
    onClearStats: (() -> Unit)? = null,
    speeds: RealtimeTrafficSpeeds = RealtimeTrafficSpeeds(),
    incomingDeltaStats: PersistentTrafficStats? = null,
    activeConnectionsList: List<ActiveConnectionInfo> = emptyList(),
    externalRefsList: List<ExternalReferenceInfo> = emptyList(),
    activeProfileName: String? = null,
    liveConnectionsCount: Long = 0L,
    // 支持直接传入与 SettingsPage 共享的 endpointConfig / fullSettings，也兼容直接传 cardsRuntimeInfo
    endpointConfig: RuntimeEndpointConfig? = null,
    fullSettings: FullAppSettings? = null,
    cardsRuntimeInfo: OverviewCardsRuntimeInfo = OverviewCardsRuntimeInfo()
) {
    // 合并来自 SettingsPage 的实时配置与直接传入的 cardsRuntimeInfo
    val effectiveCardsInfo = remember(endpointConfig, fullSettings, cardsRuntimeInfo) {
        if (endpointConfig != null) {
            buildOverviewCardsRuntimeInfo(endpointConfig, fullSettings)
        } else {
            cardsRuntimeInfo
        }
    }

    var selectedMode by rememberSaveable { mutableStateOf("规则") }
    var systemProxy by rememberSaveable { mutableStateOf(false) }
    var systemProxyOverrideAddr by rememberSaveable { mutableStateOf<String?>(null) }
    var tunEnabled by rememberSaveable { mutableStateOf(false) }
    var dnsEnabled by rememberSaveable { mutableStateOf(false) }
    var httpSocksEnabled by rememberSaveable { mutableStateOf(false) }
    var externalCtrlEnabled by rememberSaveable { mutableStateOf(false) }

    var proxyLoading by rememberSaveable { mutableStateOf(false) }
    var tunLoading by rememberSaveable { mutableStateOf(false) }
    var dnsLoading by rememberSaveable { mutableStateOf(false) }
    var httpSocksLoading by rememberSaveable { mutableStateOf(false) }
    var externalCtrlLoading by rememberSaveable { mutableStateOf(false) }
    var showExternalRefsDialog by rememberSaveable { mutableStateOf(false) }

    // 当 SettingsPage 修改了系统代理监听地址时，自动同步刷新展示地址
    LaunchedEffect(effectiveCardsInfo.systemProxyListen) {
        if (systemProxy && endpointConfig != null) {
            systemProxyOverrideAddr = effectiveCardsInfo.systemProxyListen
        }
    }

    var totalStats by remember { mutableStateOf(PersistentStatsStore.load()) }

    val connBytesSnapshot = remember { mutableStateMapOf<String, Pair<Long, Long>>() }
    var lastSampleTimeMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var computedSpeeds by remember { mutableStateOf(speeds) }

    val isKernelRunning = systemProxy || tunEnabled || dnsEnabled || httpSocksEnabled || externalCtrlEnabled
    val liveConnectedCount: Long = when {
        !isKernelRunning && activeConnectionsList.isEmpty() && liveConnectionsCount == 0L -> 0L
        activeConnectionsList.isNotEmpty() -> activeConnectionsList.size.toLong()
        else -> liveConnectionsCount.coerceAtLeast(0L)
    }

    LaunchedEffect(speeds) {
        if (
            speeds.directUploadSpeed != "0 Bytes/s" ||
            speeds.directDownloadSpeed != "0 Bytes/s" ||
            speeds.proxyUploadSpeed != "0 Bytes/s" ||
            speeds.proxyDownloadSpeed != "0 Bytes/s"
        ) {
            computedSpeeds = speeds
        }
    }

    LaunchedEffect(incomingDeltaStats) {
        val delta = incomingDeltaStats ?: return@LaunchedEffect
        val updated = totalStats.plusDelta(
            deltaForwarded = delta.forwardedCount,
            deltaDirectUpload = delta.directUploadBytes,
            deltaDirectDownload = delta.directDownloadBytes,
            deltaProxyUpload = delta.proxyUploadBytes,
            deltaProxyDownload = delta.proxyDownloadBytes
        )
        totalStats = updated
        PersistentStatsStore.save(updated)
    }

    LaunchedEffect(activeConnectionsList) {
        val now = System.currentTimeMillis()
        val elapsedSec = ((now - lastSampleTimeMs).coerceAtLeast(250L)) / 1000.0
        lastSampleTimeMs = now

        if (activeConnectionsList.isEmpty()) {
            connBytesSnapshot.clear()
            computedSpeeds = RealtimeTrafficSpeeds()
            return@LaunchedEffect
        }

        var dDirectUp = 0L
        var dDirectDown = 0L
        var dProxyUp = 0L
        var dProxyDown = 0L
        var newConnCount = 0L

        val activeIds = HashSet<String>(activeConnectionsList.size)
        for (conn in activeConnectionsList) {
            activeIds.add(conn.id)
            val prev = connBytesSnapshot[conn.id]
            val deltaUp: Long
            val deltaDown: Long
            if (prev == null) {
                newConnCount += 1L
                deltaUp = conn.uploadBytes.coerceAtLeast(0L)
                deltaDown = conn.downloadBytes.coerceAtLeast(0L)
            } else {
                deltaUp = (conn.uploadBytes - prev.first).coerceAtLeast(0L)
                deltaDown = (conn.downloadBytes - prev.second).coerceAtLeast(0L)
            }
            connBytesSnapshot[conn.id] = conn.uploadBytes to conn.downloadBytes

            if (isDirectChain(conn.chainSummary)) {
                dDirectUp += deltaUp
                dDirectDown += deltaDown
            } else {
                dProxyUp += deltaUp
                dProxyDown += deltaDown
            }
        }

        val iterator = connBytesSnapshot.keys.iterator()
        while (iterator.hasNext()) {
            if (!activeIds.contains(iterator.next())) {
                iterator.remove()
            }
        }

        val hasExternalByteDelta = (incomingDeltaStats?.directUploadBytes ?: 0L) > 0L ||
                (incomingDeltaStats?.directDownloadBytes ?: 0L) > 0L ||
                (incomingDeltaStats?.proxyUploadBytes ?: 0L) > 0L ||
                (incomingDeltaStats?.proxyDownloadBytes ?: 0L) > 0L

        val hasExternalForwardedDelta = (incomingDeltaStats?.forwardedCount ?: 0L) > 0L

        val addForwarded = if (hasExternalForwardedDelta) 0L else newConnCount
        val addDirectUp = if (hasExternalByteDelta) 0L else dDirectUp
        val addDirectDown = if (hasExternalByteDelta) 0L else dDirectDown
        val addProxyUp = if (hasExternalByteDelta) 0L else dProxyUp
        val addProxyDown = if (hasExternalByteDelta) 0L else dProxyDown

        if (addForwarded > 0L || addDirectUp > 0L || addDirectDown > 0L || addProxyUp > 0L || addProxyDown > 0L) {
            val updated = totalStats.plusDelta(
                deltaForwarded = addForwarded,
                deltaDirectUpload = addDirectUp,
                deltaDirectDownload = addDirectDown,
                deltaProxyUpload = addProxyUp,
                deltaProxyDownload = addProxyDown
            )
            totalStats = updated
            PersistentStatsStore.save(updated)
        }

        val hasExternalSpeed = speeds.directUploadSpeed != "0 Bytes/s" ||
                speeds.directDownloadSpeed != "0 Bytes/s" ||
                speeds.proxyUploadSpeed != "0 Bytes/s" ||
                speeds.proxyDownloadSpeed != "0 Bytes/s"

        if (!hasExternalSpeed) {
            computedSpeeds = RealtimeTrafficSpeeds(
                directUploadSpeed = formatSpeedSize((dDirectUp / elapsedSec).toLong()),
                directDownloadSpeed = formatSpeedSize((dDirectDown / elapsedSec).toLong()),
                proxyUploadSpeed = formatSpeedSize((dProxyUp / elapsedSec).toLong()),
                proxyDownloadSpeed = formatSpeedSize((dProxyDown / elapsedSec).toLong())
            )
        }
    }

    val density = LocalDensity.current
    val logoTargetPx = with(density) { (34.dp.toPx() * 2f).roundToInt().coerceAtLeast(68) }

    val resolvedLogoBitmap = remember(logoTargetPx) {
        loadPreferredPngOrIco(
            baseNames = listOf("clash-multiplatform", "clash_multiplatform", "clash", "app", "icon", "logo"),
            targetPx = logoTargetPx
        )
    }

    val modes = listOf("直连", "全局", "规则", "脚本")

    val handleModeSelect: (String) -> Unit = { targetMode ->
        if (targetMode != selectedMode) {
            selectedMode = targetMode
            onModeChange?.invoke(targetMode) { _, _ -> }
        }
    }

    val handleSystemProxyChange: (Boolean) -> Unit = { targetEnabled ->
        if (!proxyLoading) {
            if (onSystemProxyToggle == null) {
                systemProxy = targetEnabled
                systemProxyOverrideAddr = if (targetEnabled) effectiveCardsInfo.systemProxyListen else null
                if (!targetEnabled) {
                    connBytesSnapshot.clear()
                    computedSpeeds = RealtimeTrafficSpeeds()
                }
            } else {
                proxyLoading = true
                onSystemProxyToggle(targetEnabled) { success, _, listenAddr ->
                    if (success) {
                        systemProxy = targetEnabled
                        systemProxyOverrideAddr = if (targetEnabled) {
                            listenAddr?.takeIf { it.isNotBlank() } ?: effectiveCardsInfo.systemProxyListen
                        } else {
                            null
                        }
                        if (!targetEnabled) {
                            connBytesSnapshot.clear()
                            computedSpeeds = RealtimeTrafficSpeeds()
                        }
                    }
                    proxyLoading = false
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
                onTunToggle(targetEnabled) { success, _ ->
                    if (success) tunEnabled = targetEnabled
                    tunLoading = false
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
                onDnsToggle(targetEnabled) { success, _ ->
                    if (success) dnsEnabled = targetEnabled
                    dnsLoading = false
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
                onHttpSocksToggle(targetEnabled) { success, _ ->
                    if (success) httpSocksEnabled = targetEnabled
                    httpSocksLoading = false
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
                onExternalCtrlToggle(targetEnabled) { success, _ ->
                    if (success) externalCtrlEnabled = targetEnabled
                    externalCtrlLoading = false
                }
            }
        }
    }

    val handleClearStats: () -> Unit = {
        totalStats = PersistentStatsStore.clear()
        onClearStats?.invoke()
    }

    val handleManageRefsClick: () -> Unit = {
        onManageExternalRefs?.invoke()
        showExternalRefsDialog = true
    }

    val handleOpenWebUi: (String) -> Unit = { url ->
        if (onOpenExternalWebUi != null) {
            onOpenExternalWebUi(url)
        } else {
            openExternalWebUi(url)
        }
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
                        isKernelRunning = isKernelRunning,
                        speeds = computedSpeeds,
                        liveConnectedCount = liveConnectedCount,
                        totalStats = totalStats,
                        activeProfileName = activeProfileName,
                        onManageExternalRefs = handleManageRefsClick,
                        onClearStats = handleClearStats,
                        modifier = Modifier.weight(1f)
                    )

                    RightOverviewColumn(
                        modes = modes,
                        selectedMode = selectedMode,
                        onSelectMode = handleModeSelect,
                        cardsRuntimeInfo = effectiveCardsInfo,
                        systemProxy = systemProxy,
                        systemProxyListenAddress = systemProxyOverrideAddr,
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
                        onOpenWebUi = handleOpenWebUi,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                LeftOverviewColumn(
                    logoBitmap = resolvedLogoBitmap,
                    isKernelRunning = isKernelRunning,
                    speeds = computedSpeeds,
                    liveConnectedCount = liveConnectedCount,
                    totalStats = totalStats,
                    activeProfileName = activeProfileName,
                    onManageExternalRefs = handleManageRefsClick,
                    onClearStats = handleClearStats,
                    modifier = Modifier.fillMaxWidth()
                )

                RightOverviewColumn(
                    modes = modes,
                    selectedMode = selectedMode,
                    onSelectMode = handleModeSelect,
                    cardsRuntimeInfo = effectiveCardsInfo,
                    systemProxy = systemProxy,
                    systemProxyListenAddress = systemProxyOverrideAddr,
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
                    onOpenWebUi = handleOpenWebUi,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showExternalRefsDialog) {
        AlertDialog(
            onDismissRequest = { showExternalRefsDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = Color(0xFFF8FAFC),
            title = {
                Text(
                    text = "外部引用与连接详情",
                    color = Color(0xFF26364A),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "外部资源引用（Rule / Proxy Providers：${externalRefsList.size}）",
                            color = Color(0xFF28558D),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (externalRefsList.isEmpty()) {
                            Text(
                                text = "当前配置未挂载外部规则集或节点订阅引用",
                                color = Color(0xFF26364A).copy(alpha = 0.72f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            externalRefsList.forEach { ref ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFD8E5FA),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text(
                                            text = "${ref.name} [${ref.type}]",
                                            color = Color(0xFF26364A),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (ref.detail.isNotBlank()) {
                                            Text(
                                                text = ref.detail,
                                                color = Color(0xFF26364A).copy(alpha = 0.78f),
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "当前活跃连接与域名/进程（${activeConnectionsList.size}）",
                                color = Color(0xFF28558D),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (activeConnectionsList.isNotEmpty() && onCloseAllConnections != null) {
                                TextButton(
                                    onClick = onCloseAllConnections,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "断开全部",
                                        color = Color(0xFF28558D),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        if (activeConnectionsList.isEmpty()) {
                            Text(
                                text = if (isKernelRunning) "暂无活跃连接" else "内核未启动，暂无连接记录",
                                color = Color(0xFF26364A).copy(alpha = 0.72f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            activeConnectionsList.forEach { conn ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFEEF1FA),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        val appLabel =
                                            if (conn.processName.isNotBlank()) " · ${conn.processName}" else ""
                                        Text(
                                            text = "${conn.hostOrTarget}$appLabel",
                                            color = Color(0xFF26364A),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val chainText =
                                            if (conn.chainSummary.isNotBlank()) "链路：${conn.chainSummary} | " else ""
                                        Text(
                                            text = "${chainText}↑ ${formatByteSize(conn.uploadBytes)}  ↓ ${
                                                formatByteSize(
                                                    conn.downloadBytes
                                                )
                                            }",
                                            color = Color(0xFF26364A).copy(alpha = 0.78f),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExternalRefsDialog = false }) {
                    Text("关闭", color = Color(0xFF28558D), fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun LeftOverviewColumn(
    logoBitmap: ImageBitmap?,
    isKernelRunning: Boolean,
    speeds: RealtimeTrafficSpeeds,
    liveConnectedCount: Long,
    totalStats: PersistentTrafficStats,
    activeProfileName: String?,
    onManageExternalRefs: () -> Unit,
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
                    tint = Color(0xFF28558D),
                    modifier = Modifier.size(34.dp)
                )
            }

            Text(
                text = "Clash",
                style = MaterialTheme.typography.headlineSmall,
                color = Color(0xFF28558D),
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
                if (isKernelRunning) {
                    CheckCircleIcon(
                        tint = Color(0xFF26364A),
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    WarningTriangleIcon(
                        tint = Color(0xFF0D213F),
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column {
                    Text(
                        text = if (isKernelRunning) "运行中" else "空闲",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF26364A)
                    )
                    Spacer(Modifier.height(2.dp))
                    val displayYamlName = activeProfileName?.let { name ->
                        if (name.endsWith(".yaml", ignoreCase = true) || name.endsWith(".yml", ignoreCase = true)) {
                            name
                        } else {
                            "$name.yaml"
                        }
                    }
                    Text(
                        text = if (isKernelRunning) {
                            if (!displayYamlName.isNullOrBlank()) {
                                "正在使用 $displayYamlName。"
                            } else {
                                "监听器已启用。"
                            }
                        } else {
                            "没有监听器被启用。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF26364A).copy(alpha = 0.75f)
                    )
                }
            }
        }

        if (!isKernelRunning) {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = Color(0xFF566171),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "激活任何监听器以转发流量。",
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
                StatLine("已连接", liveConnectedCount.toString())
                StatLine("已转发", totalStats.forwardedCount.toString())
                StatLine("直连上传", formatByteSize(totalStats.directUploadBytes))
                StatLine("直连下载", formatByteSize(totalStats.directDownloadBytes))
                StatLine("代理上传", formatByteSize(totalStats.proxyUploadBytes))
                StatLine("代理下载", formatByteSize(totalStats.proxyDownloadBytes))

                Spacer(Modifier.height(6.dp))

                Button(
                    onClick = onManageExternalRefs,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF28558D),
                        contentColor = Color.White
                    )
                ) {
                    Text("管理外部引用")
                }

                Button(
                    onClick = onClearStats,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF28558D),
                        contentColor = Color.White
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
    onSelectMode: (String) -> Unit,
    cardsRuntimeInfo: OverviewCardsRuntimeInfo,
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
    onOpenWebUi: (String) -> Unit,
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
            detailPairs = if (systemProxy) {
                listOf("监听在" to (systemProxyListenAddress ?: cardsRuntimeInfo.systemProxyListen))
            } else {
                emptyList()
            }
        )

        OverviewSwitchCard(
            title = "TUN",
            checked = tunEnabled,
            onCheckedChange = onTunChange,
            enabled = !tunLoading,
            detailPairs = if (tunEnabled) {
                listOf(
                    "地址" to cardsRuntimeInfo.tunAddress,
                    "自动路由" to if (cardsRuntimeInfo.tunAutoRoute) "已启用" else "已禁用",
                    "DNS 劫持" to if (cardsRuntimeInfo.tunDnsHijack) "已启用" else "已禁用",
                    "增强" to if (cardsRuntimeInfo.tunStrictRoute) "已启用" else "已禁用"
                )
            } else {
                emptyList()
            }
        )

        OverviewSwitchCard(
            title = "DNS 服务器",
            checked = dnsEnabled,
            onCheckedChange = onDnsChange,
            enabled = !dnsLoading,
            detailPairs = if (dnsEnabled) {
                listOf(
                    "监听在" to cardsRuntimeInfo.dnsListen,
                    "IPv6" to if (cardsRuntimeInfo.dnsIpv6) "已启用" else "已禁用",
                    "FakeIP" to if (cardsRuntimeInfo.dnsFakeIp) "已启用" else "已禁用",
                    "Hosts" to if (cardsRuntimeInfo.dnsHosts) "已启用" else "已禁用"
                )
            } else {
                emptyList()
            }
        )

        OverviewSwitchCard(
            title = "HTTP 与 Socks5",
            checked = httpSocksEnabled,
            onCheckedChange = onHttpSocksChange,
            enabled = !httpSocksLoading,
            detailPairs = if (httpSocksEnabled) {
                listOf(
                    "监听在" to cardsRuntimeInfo.httpSocksListen,
                    "认证" to if (cardsRuntimeInfo.httpSocksAuthEnabled) "已启用" else "已禁用"
                )
            } else {
                emptyList()
            }
        )

        val resolvedWebUiTarget = cardsRuntimeInfo.externalWebUiUrl?.takeIf { it.isNotBlank() }
            ?: "http://${cardsRuntimeInfo.externalCtrlListen}/ui"

        OverviewSwitchCard(
            title = "外部控制",
            checked = externalCtrlEnabled,
            onCheckedChange = onExternalCtrlChange,
            enabled = !externalCtrlLoading,
            detailPairs = if (externalCtrlEnabled) {
                listOf(
                    "监听在" to cardsRuntimeInfo.externalCtrlListen,
                    "密钥" to if (cardsRuntimeInfo.externalCtrlSecretEnabled) "已启用" else "已禁用"
                )
            } else {
                emptyList()
            },
            actionLabel = if (externalCtrlEnabled) "打开控制面板" else null,
            onActionClick = { onOpenWebUi(resolvedWebUiTarget) }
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
private fun CheckCircleIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawCircle(
            color = tint,
            style = Stroke(width = size.minDimension * 0.09f)
        )
        val path = Path().apply {
            moveTo(size.width * 0.30f, size.height * 0.52f)
            lineTo(size.width * 0.44f, size.height * 0.66f)
            lineTo(size.width * 0.72f, size.height * 0.36f)
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(
                width = size.minDimension * 0.09f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

@Composable
private fun WarningTriangleIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val trianglePath = Path().apply {
            moveTo(size.width * 0.50f, size.height * 0.10f)
            lineTo(size.width * 0.94f, size.height * 0.88f)
            lineTo(size.width * 0.06f, size.height * 0.88f)
            close()
        }
        drawPath(path = trianglePath, color = tint)

        val barWidth = size.width * 0.095f
        drawLine(
            color = Color.White,
            start = Offset(size.width * 0.50f, size.height * 0.38f),
            end = Offset(size.width * 0.50f, size.height * 0.63f),
            strokeWidth = barWidth,
            cap = StrokeCap.Butt
        )

        drawCircle(
            color = Color.White,
            radius = barWidth * 0.58f,
            center = Offset(size.width * 0.50f, size.height * 0.76f)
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
            color = Color(0xFF28558D),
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
            color = Color(0xFF28558D),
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
    detailPairs: List<Pair<String, String>> = emptyList(),
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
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

            if (checked && detailPairs.isNotEmpty()) {
                detailPairs.chunked(2).forEach { rowPairs ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowPairs.forEach { (label, value) ->
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF28558D)
                                )
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF26364A)
                                )
                            }
                        }
                        if (rowPairs.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            if (checked && !actionLabel.isNullOrBlank() && onActionClick != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onActionClick,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF28558D),
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}