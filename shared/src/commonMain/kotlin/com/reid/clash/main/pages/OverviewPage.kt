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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isUnspecified
import androidx.compose.ui.unit.sp
import java.awt.Desktop
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URI
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.Properties
import javax.imageio.ImageIO
import kotlin.math.roundToInt

/**
 * 暗黑模式配色常量（對齊參考圖）：
 * - 背景：#141519
 * - 統計卡片：#1E2028，速率卡片：#1A1C23（深藍描邊 #0B3A6E）
 * - 狀態卡、模式卡與功能開關卡：#005CB8，選中模式/膠囊按鈕：#A6C4F0（文字 #0F2744）
 * - 提示條：#C8D3E3（文字 #3B4656）
 * - 警告三角符號：暗黑模式下為白色（#FFFFFF），內部感嘆號用深藍底色挖空
 */
private object DarkPaletteRef {
    val BgCanvas = Color(0xFF141519)
    val CardSurface = Color(0xFF1E2028)
    val CardSurfaceAlt = Color(0xFF1A1C23)
    val BlueCardSurface = Color(0xFF005CB8)
    val HintSurface = Color(0xFFC8D3E3)
    val HintText = Color(0xFF3B4656)
    val LinkBlue = Color(0xFF5FA8FF)
    val PillButtonBg = Color(0xFFA6C4F0)
    val PillButtonText = Color(0xFF0F2744)
    val TextPrimary = Color(0xFFF3F5F8)
    val TextSecondary = Color(0xFFB8C0CC)
    val BorderMuted = Color(0xFF2B2F3B)
    val BorderBlue = Color(0xFF0B3A6E)
    val WarningWhite = Color(0xFFFFFFFF)
}

/**
 * 根據當前 MaterialTheme 自動選擇淺色/深色调色板。
 * 只調整顏色，不改變頁面佈局與互動。
 */
@Composable
private fun overviewColor(light: Color, dark: Color): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) dark else light
}

/**
 * 語言設定模式：AUTO 預設跟隨系統顯示語言；後續可在設定頁切換指定語言
 */
enum class AppLanguageMode(val code: String) {
    AUTO("auto"),
    ZH_CN("zh-CN"),
    ZH_TW("zh-TW"),
    EN("en"),
    JA("ja"),
    KO("ko");

    fun resolveLocale(): Locale {
        return when (this) {
            AUTO -> Locale.getDefault()
            ZH_CN -> Locale.forLanguageTag("zh-CN")
            ZH_TW -> Locale.forLanguageTag("zh-TW")
            EN -> Locale.ENGLISH
            JA -> Locale.JAPANESE
            KO -> Locale.KOREAN
        }
    }
}

private enum class ResolvedUiLang {
    ZH_CN,
    ZH_TW,
    EN,
    JA,
    KO
}

private fun detectUiLang(mode: AppLanguageMode): ResolvedUiLang {
    val locale = mode.resolveLocale()
    val lang = locale.language.lowercase()
    val country = locale.country.uppercase()
    val script = locale.script.uppercase()
    return when {
        lang == "zh" && (country == "TW" || country == "HK" || country == "MO" || script == "HANT") -> ResolvedUiLang.ZH_TW
        lang == "zh" -> ResolvedUiLang.ZH_CN
        lang == "ja" -> ResolvedUiLang.JA
        lang == "ko" -> ResolvedUiLang.KO
        else -> ResolvedUiLang.EN
    }
}

private fun resolveUnifiedFontFamily(lang: ResolvedUiLang): FontFamily = FontFamily.SansSerif

private data class OverviewStrings(
    val appTitle: String,
    val statusRunning: String,
    val statusIdle: String,
    val usingProfile: (String) -> String,
    val listenersEnabled: String,
    val noListenersEnabled: String,
    val activateAnyListenerHint: String,
    val directUpload: String,
    val directDownload: String,
    val proxyUpload: String,
    val proxyDownload: String,
    val statConnected: String,
    val statForwarded: String,
    val statDirectUpload: String,
    val statDirectDownload: String,
    val statProxyUpload: String,
    val statProxyDownload: String,
    val manageExternalRefs: String,
    val clearStats: String,
    val modeDirect: String,
    val modeGlobal: String,
    val modeRule: String,
    val modeScript: String,
    val switchSystemProxy: String,
    val switchTun: String,
    val switchDns: String,
    val switchHttpSocks: String,
    val switchExternalCtrl: String,
    val labelListenAt: String,
    val labelAddress: String,
    val labelAutoRoute: String,
    val labelDnsHijack: String,
    val labelBoost: String,
    val labelAuth: String,
    val labelSecret: String,
    val enabled: String,
    val disabled: String,
    val openControlPanel: String,
    val dialogTitle: String,
    val dialogProvidersHeader: (Int) -> String,
    val dialogNoProviders: String,
    val dialogConnectionsHeader: (Int) -> String,
    val dialogDisconnectAll: String,
    val dialogNoConnectionsRunning: String,
    val dialogNoConnectionsIdle: String,
    val dialogChainPrefix: String,
    val dialogClose: String
)

private fun stringsFor(lang: ResolvedUiLang): OverviewStrings {
    return when (lang) {
        ResolvedUiLang.ZH_TW -> OverviewStrings(
            appTitle = "Clash",
            statusRunning = "執行中",
            statusIdle = "閒置",
            usingProfile = { name -> "正在使用 $name" },
            listenersEnabled = "監聽器已啟用。",
            noListenersEnabled = "沒有監聽器被啟用。",
            activateAnyListenerHint = "啟用任何監聽器以轉發流量。",
            directUpload = "↑ 直連",
            directDownload = "↓ 直連",
            proxyUpload = "↑ 代理",
            proxyDownload = "↓ 代理",
            statConnected = "已連線",
            statForwarded = "已轉發",
            statDirectUpload = "直連上傳",
            statDirectDownload = "直連下載",
            statProxyUpload = "代理上傳",
            statProxyDownload = "代理下載",
            manageExternalRefs = "管理外部引用",
            clearStats = "清除統計資訊",
            modeDirect = "直連",
            modeGlobal = "全域",
            modeRule = "規則",
            modeScript = "腳本",
            switchSystemProxy = "系統代理",
            switchTun = "TUN",
            switchDns = "DNS 伺服器",
            switchHttpSocks = "HTTP 與 Socks5",
            switchExternalCtrl = "外部控制",
            labelListenAt = "監聽在",
            labelAddress = "位址",
            labelAutoRoute = "自動路由",
            labelDnsHijack = "DNS 劫持",
            labelBoost = "增強",
            labelAuth = "驗證",
            labelSecret = "密鑰",
            enabled = "已啟用",
            disabled = "已停用",
            openControlPanel = "開啟控制面板",
            dialogTitle = "外部引用與連線詳情",
            dialogProvidersHeader = { count -> "外部資源引用（Rule / Proxy Providers：$count）" },
            dialogNoProviders = "目前設定未掛載外部規則集或節點訂閱引用",
            dialogConnectionsHeader = { count -> "目前活躍連線（$count）" },
            dialogDisconnectAll = "中斷全部",
            dialogNoConnectionsRunning = "暫無活躍連線",
            dialogNoConnectionsIdle = "核心未啟動，暫無連線紀錄",
            dialogChainPrefix = "鏈路：",
            dialogClose = "關閉"
        )

        ResolvedUiLang.EN -> OverviewStrings(
            appTitle = "Clash",
            statusRunning = "Running",
            statusIdle = "Idle",
            usingProfile = { name -> "Using $name" },
            listenersEnabled = "Listeners enabled.",
            noListenersEnabled = "No listeners enabled.",
            activateAnyListenerHint = "Enable any listener to forward traffic.",
            directUpload = "↑ Direct",
            directDownload = "↓ Direct",
            proxyUpload = "↑ Proxy",
            proxyDownload = "↓ Proxy",
            statConnected = "Connected",
            statForwarded = "Forwarded",
            statDirectUpload = "Direct Upload",
            statDirectDownload = "Direct Download",
            statProxyUpload = "Proxy Upload",
            statProxyDownload = "Proxy Download",
            manageExternalRefs = "External References",
            clearStats = "Clear Statistics",
            modeDirect = "Direct",
            modeGlobal = "Global",
            modeRule = "Rule",
            modeScript = "Script",
            switchSystemProxy = "System Proxy",
            switchTun = "TUN",
            switchDns = "DNS Server",
            switchHttpSocks = "HTTP & Socks5",
            switchExternalCtrl = "External Control",
            labelListenAt = "Listening at",
            labelAddress = "Address",
            labelAutoRoute = "Auto Route",
            labelDnsHijack = "DNS Hijack",
            labelBoost = "Boost",
            labelAuth = "Auth",
            labelSecret = "Secret",
            enabled = "Enabled",
            disabled = "Disabled",
            openControlPanel = "Open Dashboard",
            dialogTitle = "References & Connections",
            dialogProvidersHeader = { count -> "External Providers ($count)" },
            dialogNoProviders = "No external rule or proxy providers configured.",
            dialogConnectionsHeader = { count -> "Active Connections ($count)" },
            dialogDisconnectAll = "Close All",
            dialogNoConnectionsRunning = "No active connections.",
            dialogNoConnectionsIdle = "Core stopped; no active connections.",
            dialogChainPrefix = "Chain: ",
            dialogClose = "Close"
        )

        ResolvedUiLang.JA -> OverviewStrings(
            appTitle = "Clash",
            statusRunning = "稼働中",
            statusIdle = "待機中",
            usingProfile = { name -> "$name を使用中" },
            listenersEnabled = "リスナーが有効です。",
            noListenersEnabled = "有効なリスナーがありません。",
            activateAnyListenerHint = "トラフィックを転送するにはリスナーを有効にしてください。",
            directUpload = "↑ 直接",
            directDownload = "↓ 直接",
            proxyUpload = "↑ プロキシ",
            proxyDownload = "↓ プロキシ",
            statConnected = "接続済み",
            statForwarded = "転送済み",
            statDirectUpload = "直接アップロード",
            statDirectDownload = "直接ダウンロード",
            statProxyUpload = "プロキシアップロード",
            statProxyDownload = "プロキシダウンロード",
            manageExternalRefs = "外部参照の管理",
            clearStats = "統計をクリア",
            modeDirect = "直接",
            modeGlobal = "グローバル",
            modeRule = "ルール",
            modeScript = "スクリプト",
            switchSystemProxy = "システムプロキシ",
            switchTun = "TUN",
            switchDns = "DNS サーバー",
            switchHttpSocks = "HTTP & Socks5",
            switchExternalCtrl = "外部コントロール",
            labelListenAt = "待受",
            labelAddress = "アドレス",
            labelAutoRoute = "自動ルート",
            labelDnsHijack = "DNS ハイジャック",
            labelBoost = "ブースト",
            labelAuth = "認証",
            labelSecret = "シークレット",
            enabled = "有効",
            disabled = "無効",
            openControlPanel = "パネルを開く",
            dialogTitle = "外部参照と接続詳細",
            dialogProvidersHeader = { count -> "外部プロバイダー（$count）" },
            dialogNoProviders = "外部ルールまたはプロキシプロバイダーは設定されていません。",
            dialogConnectionsHeader = { count -> "アクティブな接続（$count）" },
            dialogDisconnectAll = "すべて切断",
            dialogNoConnectionsRunning = "アクティブな接続はありません。",
            dialogNoConnectionsIdle = "コア停止中：接続記録はありません。",
            dialogChainPrefix = "経路：",
            dialogClose = "閉じる"
        )

        ResolvedUiLang.KO -> OverviewStrings(
            appTitle = "Clash",
            statusRunning = "실행 중",
            statusIdle = "대기 중",
            usingProfile = { name -> "$name 사용 중" },
            listenersEnabled = "리스너가 활성화되었습니다.",
            noListenersEnabled = "활성화된 리스너가 없습니다.",
            activateAnyListenerHint = "트래픽을 전달하려면 리스너를 활성화하세요.",
            directUpload = "↑ 직접",
            directDownload = "↓ 직접",
            proxyUpload = "↑ 프록시",
            proxyDownload = "↓ 프록시",
            statConnected = "연결됨",
            statForwarded = "전달됨",
            statDirectUpload = "직접 업로드",
            statDirectDownload = "직접 다운로드",
            statProxyUpload = "프록시 업로드",
            statProxyDownload = "프록시 다운로드",
            manageExternalRefs = "외부 참조 관리",
            clearStats = "통계 초기화",
            modeDirect = "직접",
            modeGlobal = "전역",
            modeRule = "규칙",
            modeScript = "스크립트",
            switchSystemProxy = "시스템 프록시",
            switchTun = "TUN",
            switchDns = "DNS 서버",
            switchHttpSocks = "HTTP 및 Socks5",
            switchExternalCtrl = "외부 제어",
            labelListenAt = "수신",
            labelAddress = "주소",
            labelAutoRoute = "자동 라우팅",
            labelDnsHijack = "DNS 하이재킹",
            labelBoost = "부스트",
            labelAuth = "인증",
            labelSecret = "시크릿",
            enabled = "활성",
            disabled = "비활성",
            openControlPanel = "제어판 열기",
            dialogTitle = "외부 참조 및 연결 상세",
            dialogProvidersHeader = { count -> "외부 공급자 ($count)" },
            dialogNoProviders = "연결된 외부 규칙 또는 프록시 공급자가 없습니다.",
            dialogConnectionsHeader = { count -> "활성 연결 ($count)" },
            dialogDisconnectAll = "모두 연결 끊기",
            dialogNoConnectionsRunning = "활성 연결이 없습니다.",
            dialogNoConnectionsIdle = "코어가 중지되어 연결 기록이 없습니다.",
            dialogChainPrefix = "경로: ",
            dialogClose = "닫기"
        )

        ResolvedUiLang.ZH_CN -> OverviewStrings(
            appTitle = "Clash",
            statusRunning = "运行中",
            statusIdle = "空闲",
            usingProfile = { name -> "正在使用 $name" },
            listenersEnabled = "监听器已启用。",
            noListenersEnabled = "没有监听器被启用。",
            activateAnyListenerHint = "激活任何监听器以转发流量。",
            directUpload = "↑ 直连",
            directDownload = "↓ 直连",
            proxyUpload = "↑ 代理",
            proxyDownload = "↓ 代理",
            statConnected = "已连接",
            statForwarded = "已转发",
            statDirectUpload = "直连上传",
            statDirectDownload = "直连下载",
            statProxyUpload = "代理上传",
            statProxyDownload = "代理下载",
            manageExternalRefs = "管理外部引用",
            clearStats = "清除统计信息",
            modeDirect = "直连",
            modeGlobal = "全局",
            modeRule = "规则",
            modeScript = "脚本",
            switchSystemProxy = "系统代理",
            switchTun = "TUN",
            switchDns = "DNS 服务器",
            switchHttpSocks = "HTTP 与 Socks5",
            switchExternalCtrl = "外部控制",
            labelListenAt = "监听在",
            labelAddress = "地址",
            labelAutoRoute = "自动路由",
            labelDnsHijack = "DNS 劫持",
            labelBoost = "增强",
            labelAuth = "认证",
            labelSecret = "密钥",
            enabled = "已启用",
            disabled = "已禁用",
            openControlPanel = "打开控制面板",
            dialogTitle = "外部引用与连接详情",
            dialogProvidersHeader = { count -> "外部资源引用（Rule / Proxy Providers：$count）" },
            dialogNoProviders = "当前配置未挂载外部规则集或节点订阅引用",
            dialogConnectionsHeader = { count -> "当前活跃连接（$count）" },
            dialogDisconnectAll = "断开全部",
            dialogNoConnectionsRunning = "暂无活跃连接",
            dialogNoConnectionsIdle = "内核未启动，暂无连接记录",
            dialogChainPrefix = "链路：",
            dialogClose = "关闭"
        )
    }
}

@Composable
private fun StableText(
    text: String,
    style: TextStyle,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
    overflow: TextOverflow = TextOverflow.Clip,
    modifier: Modifier = Modifier
) {
    val resolvedStyle = style.copy(
        fontWeight = fontWeight ?: style.fontWeight,
        lineHeight = if (style.lineHeight.isUnspecified) {
            (style.fontSize.value * 1.25f).sp
        } else {
            style.lineHeight
        }
    )
    Text(
        text = text,
        style = resolvedStyle,
        color = color,
        maxLines = maxLines,
        softWrap = softWrap,
        overflow = overflow,
        modifier = modifier
    )
}

private fun formatYamlDisplayName(raw: String): String {
    val baseName = File(raw).name.trim()
    return if (baseName.endsWith(".yaml", ignoreCase = true) || baseName.endsWith(".yml", ignoreCase = true)) {
        baseName
    } else {
        "$baseName.yaml"
    }
}

private fun resolveEffectiveProfileName(
    explicitName: String?,
    isKernelRunning: Boolean
): String? {
    val cleanedExplicit = explicitName?.trim()?.takeIf { it.isNotEmpty() }
    if (cleanedExplicit != null) {
        return formatYamlDisplayName(cleanedExplicit)
    }
    return if (isKernelRunning) "config" else null
}

/**
 * 提供給【設置頁】與【概覽頁】統一讀寫與修改的地址、端口與外部控制配置接口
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
    val httpSocksPort: Int? = null,
    val httpSocksAuthEnabled: Boolean = false,
    val externalCtrlHost: String = "127.0.0.1",
    val externalCtrlPort: Int? = null,
    val externalCtrlAddress: String? = null,
    val externalCtrlSecret: String? = null,
    val externalWebUiUrl: String? = null
)

/**
 * 概覽頁右側 5 張功能卡片的實時運行參數展示模型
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
 * 結合 RuntimeEndpointConfig 與 FullAppSettings 生成實時概覽卡片信息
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
 * 當前活躍連接明細（域名/目標地址、進程名、代理鏈路與流量）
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
 * 外部引用條目（rule-providers / proxy-providers / Geo 數據庫等）
 */
data class ExternalReferenceInfo(
    val name: String,
    val type: String = "Provider",
    val detail: String = ""
)

/**
 * 永久累計流量與轉發連接統計狀態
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
    return upper.contains("DIRECT") || chainSummary.contains("直连") || chainSummary.contains("直連")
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
    languageMode: AppLanguageMode = AppLanguageMode.AUTO,
    endpointConfig: RuntimeEndpointConfig? = null,
    fullSettings: FullAppSettings? = null,
    cardsRuntimeInfo: OverviewCardsRuntimeInfo = OverviewCardsRuntimeInfo()
) {
    val uiLang = remember(languageMode) { detectUiLang(languageMode) }
    val strings = remember(uiLang) { stringsFor(uiLang) }
    val fontFamily = remember(uiLang) { resolveUnifiedFontFamily(uiLang) }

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

    val effectiveProfileName = remember(activeProfileName, isKernelRunning) {
        resolveEffectiveProfileName(activeProfileName, isKernelRunning)
    }

    val liveConnectedCount: Long = when {
        !isKernelRunning && activeConnectionsList.isEmpty() && liveConnectionsCount == 0L -> 0L
        activeConnectionsList.isNotEmpty() -> activeConnectionsList.size.toLong()
        liveConnectionsCount > 0L -> liveConnectionsCount
        else -> 0L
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

    val modePairs = remember(strings) {
        listOf(
            "直连" to strings.modeDirect,
            "全局" to strings.modeGlobal,
            "规则" to strings.modeRule,
            "脚本" to strings.modeScript
        )
    }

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

    val baseTypography = MaterialTheme.typography
    val unifiedTypography = remember(baseTypography, fontFamily) {
        baseTypography.copy(
            displayLarge = baseTypography.displayLarge.copy(fontFamily = fontFamily),
            displayMedium = baseTypography.displayMedium.copy(fontFamily = fontFamily),
            displaySmall = baseTypography.displaySmall.copy(fontFamily = fontFamily),
            headlineLarge = baseTypography.headlineLarge.copy(fontFamily = fontFamily),
            headlineMedium = baseTypography.headlineMedium.copy(fontFamily = fontFamily),
            headlineSmall = baseTypography.headlineSmall.copy(fontFamily = fontFamily),
            titleLarge = baseTypography.titleLarge.copy(fontFamily = fontFamily),
            titleMedium = baseTypography.titleMedium.copy(fontFamily = fontFamily),
            titleSmall = baseTypography.titleSmall.copy(fontFamily = fontFamily),
            bodyLarge = baseTypography.bodyLarge.copy(fontFamily = fontFamily),
            bodyMedium = baseTypography.bodyMedium.copy(fontFamily = fontFamily),
            bodySmall = baseTypography.bodySmall.copy(fontFamily = fontFamily),
            labelLarge = baseTypography.labelLarge.copy(fontFamily = fontFamily),
            labelMedium = baseTypography.labelMedium.copy(fontFamily = fontFamily),
            labelSmall = baseTypography.labelSmall.copy(fontFamily = fontFamily)
        )
    }

    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        typography = unifiedTypography
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    overviewColor(
                        Color(0xFFF8FAFC),
                        DarkPaletteRef.BgCanvas
                    )
                )
        ) {
            val isTwoColumn = maxWidth >= 600.dp

            Column(
                modifier = Modifier
                    .then(
                        if (maxWidth > 900.dp) {
                            Modifier.width(820.dp)
                        } else {
                            Modifier.fillMaxWidth()
                        }
                    )
                    .align(Alignment.TopCenter)
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 10.dp,
                        end = 28.dp,
                        top = 12.dp,
                        bottom = 12.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isTwoColumn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        LeftOverviewColumn(
                            strings = strings,
                            logoBitmap = resolvedLogoBitmap,
                            isKernelRunning = isKernelRunning,
                            speeds = computedSpeeds,
                            liveConnectedCount = liveConnectedCount,
                            totalStats = totalStats,
                            activeProfileName = effectiveProfileName,
                            onManageExternalRefs = handleManageRefsClick,
                            onClearStats = handleClearStats,
                            modifier = Modifier.weight(1f)
                        )

                        RightOverviewColumn(
                            strings = strings,
                            modePairs = modePairs,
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
                        strings = strings,
                        logoBitmap = resolvedLogoBitmap,
                        isKernelRunning = isKernelRunning,
                        speeds = computedSpeeds,
                        liveConnectedCount = liveConnectedCount,
                        totalStats = totalStats,
                        activeProfileName = effectiveProfileName,
                        onManageExternalRefs = handleManageRefsClick,
                        onClearStats = handleClearStats,
                        modifier = Modifier.fillMaxWidth()
                    )

                    RightOverviewColumn(
                        strings = strings,
                        modePairs = modePairs,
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
                containerColor = overviewColor(Color(0xFFF8FAFC), DarkPaletteRef.CardSurface),
                title = {
                    StableText(
                        text = strings.dialogTitle,
                        color = overviewColor(Color(0xFF26364A), DarkPaletteRef.TextPrimary),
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
                            StableText(
                                text = strings.dialogProvidersHeader(externalRefsList.size),
                                color = overviewColor(Color(0xFF28558D), DarkPaletteRef.LinkBlue),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (externalRefsList.isEmpty()) {
                                StableText(
                                    text = strings.dialogNoProviders,
                                    color = overviewColor(Color(0xFF26364A), DarkPaletteRef.TextSecondary),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else {
                                externalRefsList.forEach { ref ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = overviewColor(Color(0xFFD8E5FA), DarkPaletteRef.CardSurfaceAlt),
                                        border = BorderStroke(
                                            1.dp,
                                            overviewColor(Color.Transparent, DarkPaletteRef.BorderMuted)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                            StableText(
                                                text = "${ref.name} [${ref.type}]",
                                                color = overviewColor(Color(0xFF26364A), DarkPaletteRef.TextPrimary),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (ref.detail.isNotBlank()) {
                                                StableText(
                                                    text = ref.detail,
                                                    color = overviewColor(
                                                        Color(0xFF26364A),
                                                        DarkPaletteRef.TextSecondary
                                                    ),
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
                                StableText(
                                    text = strings.dialogConnectionsHeader(activeConnectionsList.size),
                                    color = overviewColor(Color(0xFF28558D), DarkPaletteRef.LinkBlue),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (activeConnectionsList.isNotEmpty() && onCloseAllConnections != null) {
                                    TextButton(
                                        onClick = onCloseAllConnections,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        StableText(
                                            text = strings.dialogDisconnectAll,
                                            color = overviewColor(Color(0xFF28558D), DarkPaletteRef.LinkBlue),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            if (activeConnectionsList.isEmpty()) {
                                StableText(
                                    text = if (isKernelRunning) strings.dialogNoConnectionsRunning else strings.dialogNoConnectionsIdle,
                                    color = overviewColor(Color(0xFF26364A), DarkPaletteRef.TextSecondary),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else {
                                activeConnectionsList.forEach { conn ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = overviewColor(Color(0xFFEEF1FA), DarkPaletteRef.CardSurfaceAlt),
                                        border = BorderStroke(
                                            1.dp,
                                            overviewColor(Color.Transparent, DarkPaletteRef.BorderMuted)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                            val appLabel =
                                                if (conn.processName.isNotBlank()) " · ${conn.processName}" else ""
                                            StableText(
                                                text = "${conn.hostOrTarget}$appLabel",
                                                color = overviewColor(Color(0xFF26364A), DarkPaletteRef.TextPrimary),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val chainText =
                                                if (conn.chainSummary.isNotBlank()) "${strings.dialogChainPrefix}${conn.chainSummary} | " else ""
                                            StableText(
                                                text = "${chainText}↑ ${formatByteSize(conn.uploadBytes)}  ↓ ${
                                                    formatByteSize(
                                                        conn.downloadBytes
                                                    )
                                                }",
                                                color = overviewColor(Color(0xFF26364A), DarkPaletteRef.TextSecondary),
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
                        StableText(
                            text = strings.dialogClose,
                            color = overviewColor(Color(0xFF28558D), DarkPaletteRef.LinkBlue),
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun LeftOverviewColumn(
    strings: OverviewStrings,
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
                    tint = overviewColor(Color(0xFF28558D), DarkPaletteRef.TextPrimary),
                    modifier = Modifier.size(34.dp)
                )
            }

            StableText(
                text = strings.appTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = overviewColor(Color(0xFF28558D), DarkPaletteRef.TextPrimary),
                fontWeight = FontWeight.Normal
            )
        }

        // 狀態卡片：暗黑模式下統一為深藍底色，圖示在暗黑模式下為白色
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = overviewColor(Color(0xFFD8E5FA), DarkPaletteRef.BlueCardSurface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (isKernelRunning) {
                    CheckCircleIcon(
                        tint = overviewColor(Color(0xFF26364A), Color.White),
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    WarningTriangleIcon(
                        tint = overviewColor(Color(0xFF0D213F), DarkPaletteRef.WarningWhite),
                        cutoutColor = overviewColor(Color.White, DarkPaletteRef.BlueCardSurface),
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column {
                    StableText(
                        text = if (isKernelRunning) strings.statusRunning else strings.statusIdle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = overviewColor(Color(0xFF26364A), Color.White)
                    )
                    Spacer(Modifier.height(2.dp))
                    val displayYamlName = activeProfileName?.let(::formatYamlDisplayName)
                    StableText(
                        text = if (isKernelRunning) {
                            if (!displayYamlName.isNullOrBlank()) {
                                strings.usingProfile(displayYamlName)
                            } else {
                                strings.listenersEnabled
                            }
                        } else {
                            strings.noListenersEnabled
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = overviewColor(
                            Color(0xFF26364A).copy(alpha = 0.75f),
                            Color.White.copy(alpha = 0.85f)
                        )
                    )
                }
            }
        }

        if (!isKernelRunning) {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = overviewColor(Color(0xFF566171), DarkPaletteRef.HintSurface),
                modifier = Modifier.fillMaxWidth()
            ) {
                StableText(
                    text = strings.activateAnyListenerHint,
                    color = overviewColor(Color.White, DarkPaletteRef.HintText),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // 實時速率卡片：深色模式下帶深藍描邊與深炭底
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = overviewColor(Color.White, DarkPaletteRef.CardSurfaceAlt),
            border = BorderStroke(1.dp, overviewColor(Color(0xFFE1E8F2), DarkPaletteRef.BorderBlue)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth()) {
                    TrafficItem(strings.directUpload, speeds.directUploadSpeed, Modifier.weight(1f))
                    TrafficItem(strings.directDownload, speeds.directDownloadSpeed, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth()) {
                    TrafficItem(strings.proxyUpload, speeds.proxyUploadSpeed, Modifier.weight(1f))
                    TrafficItem(strings.proxyDownload, speeds.proxyDownloadSpeed, Modifier.weight(1f))
                }
            }
        }

        // 統計卡片與操作按鈕
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = overviewColor(Color(0xFFEEF1FA), DarkPaletteRef.CardSurface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                StatLine(strings.statConnected, liveConnectedCount.toString())
                StatLine(strings.statForwarded, totalStats.forwardedCount.toString())
                StatLine(strings.statDirectUpload, formatByteSize(totalStats.directUploadBytes))
                StatLine(strings.statDirectDownload, formatByteSize(totalStats.directDownloadBytes))
                StatLine(strings.statProxyUpload, formatByteSize(totalStats.proxyUploadBytes))
                StatLine(strings.statProxyDownload, formatByteSize(totalStats.proxyDownloadBytes))

                Spacer(Modifier.height(6.dp))

                Button(
                    onClick = onManageExternalRefs,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = overviewColor(Color(0xFF28558D), DarkPaletteRef.PillButtonBg),
                        contentColor = overviewColor(Color.White, DarkPaletteRef.PillButtonText)
                    )
                ) {
                    StableText(strings.manageExternalRefs, style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = onClearStats,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = overviewColor(Color(0xFF28558D), DarkPaletteRef.PillButtonBg),
                        contentColor = overviewColor(Color.White, DarkPaletteRef.PillButtonText)
                    )
                ) {
                    StableText(strings.clearStats, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun RightOverviewColumn(
    strings: OverviewStrings,
    modePairs: List<Pair<String, String>>,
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

        // 模式切换栏
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = overviewColor(
                Color(0xFFD8E5FA),
                DarkPaletteRef.BlueCardSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                modePairs.forEach { (modeKey, modeLabel) ->
                    val active = selectedMode == modeKey

                    Surface(
                        onClick = { onSelectMode(modeKey) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) {
                            overviewColor(
                                Color(0xFF28558D),
                                DarkPaletteRef.PillButtonBg
                            )
                        } else {
                            Color.Transparent
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .padding(horizontal = 2.dp)
                        ) {
                            StableText(
                                text = modeLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 16.sp
                                ),
                                color = if (active) {
                                    overviewColor(
                                        Color.White,
                                        DarkPaletteRef.PillButtonText
                                    )
                                } else {
                                    overviewColor(
                                        Color(0xFF26364A),
                                        Color.White
                                    )
                                },
                                fontWeight = if (active) {
                                    FontWeight.SemiBold
                                } else {
                                    FontWeight.Normal
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        OverviewSwitchCard(
            title = strings.switchSystemProxy,
            checked = systemProxy,
            onCheckedChange = onSystemProxyChange,
            enabled = !proxyLoading,
            detailPairs = if (systemProxy) {
                listOf(
                    strings.labelListenAt to
                            (systemProxyListenAddress ?: cardsRuntimeInfo.systemProxyListen)
                )
            } else {
                emptyList()
            }
        )

        OverviewSwitchCard(
            title = strings.switchTun,
            checked = tunEnabled,
            onCheckedChange = onTunChange,
            enabled = !tunLoading,
            detailPairs = if (tunEnabled) {
                listOf(
                    strings.labelAddress to cardsRuntimeInfo.tunAddress,
                    strings.labelAutoRoute to if (cardsRuntimeInfo.tunAutoRoute) strings.enabled else strings.disabled,
                    strings.labelDnsHijack to if (cardsRuntimeInfo.tunDnsHijack) strings.enabled else strings.disabled,
                    strings.labelBoost to if (cardsRuntimeInfo.tunStrictRoute) strings.enabled else strings.disabled
                )
            } else {
                emptyList()
            }
        )

        OverviewSwitchCard(
            title = strings.switchDns,
            checked = dnsEnabled,
            onCheckedChange = onDnsChange,
            enabled = !dnsLoading,
            detailPairs = if (dnsEnabled) {
                listOf(
                    strings.labelListenAt to cardsRuntimeInfo.dnsListen,
                    "IPv6" to if (cardsRuntimeInfo.dnsIpv6) strings.enabled else strings.disabled,
                    "FakeIP" to if (cardsRuntimeInfo.dnsFakeIp) strings.enabled else strings.disabled,
                    "Hosts" to if (cardsRuntimeInfo.dnsHosts) strings.enabled else strings.disabled
                )
            } else {
                emptyList()
            }
        )

        OverviewSwitchCard(
            title = strings.switchHttpSocks,
            checked = httpSocksEnabled,
            onCheckedChange = onHttpSocksChange,
            enabled = !httpSocksLoading,
            detailPairs = if (httpSocksEnabled) {
                listOf(
                    strings.labelListenAt to cardsRuntimeInfo.httpSocksListen,
                    strings.labelAuth to if (cardsRuntimeInfo.httpSocksAuthEnabled) strings.enabled else strings.disabled
                )
            } else {
                emptyList()
            }
        )

        val resolvedWebUiTarget =
            cardsRuntimeInfo.externalWebUiUrl?.takeIf { it.isNotBlank() }
                ?: "http://${cardsRuntimeInfo.externalCtrlListen}/ui"

        OverviewSwitchCard(
            title = strings.switchExternalCtrl,
            checked = externalCtrlEnabled,
            onCheckedChange = onExternalCtrlChange,
            enabled = !externalCtrlLoading,
            detailPairs = if (externalCtrlEnabled) {
                listOf(
                    strings.labelListenAt to cardsRuntimeInfo.externalCtrlListen,
                    strings.labelSecret to if (cardsRuntimeInfo.externalCtrlSecretEnabled) strings.enabled else strings.disabled
                )
            } else {
                emptyList()
            },
            actionLabel = if (externalCtrlEnabled) strings.openControlPanel else null,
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
    cutoutColor: Color,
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
            color = cutoutColor,
            start = Offset(size.width * 0.50f, size.height * 0.38f),
            end = Offset(size.width * 0.50f, size.height * 0.63f),
            strokeWidth = barWidth,
            cap = StrokeCap.Butt
        )

        drawCircle(
            color = cutoutColor,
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
        StableText(
            text = label,
            color = overviewColor(Color(0xFF28558D), DarkPaletteRef.LinkBlue),
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(Modifier.height(2.dp))

        StableText(
            text = value,
            color = overviewColor(Color(0xFF26364A), DarkPaletteRef.TextPrimary),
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
        StableText(
            text = label,
            color = overviewColor(Color(0xFF28558D), DarkPaletteRef.LinkBlue),
            style = MaterialTheme.typography.bodyMedium
        )

        StableText(
            text = value,
            color = overviewColor(Color(0xFF26364A), DarkPaletteRef.TextPrimary),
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
        color = overviewColor(Color(0xFFD8E5FA), DarkPaletteRef.BlueCardSurface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 30.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StableText(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = overviewColor(Color(0xFF26364A), Color.White)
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
                                StableText(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = overviewColor(Color(0xFF28558D), Color.White.copy(alpha = 0.8f))
                                )
                                StableText(
                                    text = value,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = overviewColor(Color(0xFF26364A), Color.White)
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
                            containerColor = overviewColor(Color(0xFF28558D), DarkPaletteRef.PillButtonBg),
                            contentColor = overviewColor(Color.White, DarkPaletteRef.PillButtonText)
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        StableText(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}