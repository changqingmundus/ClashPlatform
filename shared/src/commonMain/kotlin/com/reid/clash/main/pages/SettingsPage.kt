package com.reid.clash.main.pages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import com.reid.clash.platform.PlatformBackHandler
import com.reid.clash.platform.PlatformLanguage

private val SettingsLightBg = Color(0xFFF8FAFC)
private val SettingsLightPrimaryBlue = Color(0xFF28558D)
private val SettingsLightAccentBlue = Color(0xFF1F5493)
private val SettingsLightSelectedContainer = Color(0xFFD8E5FA)
private val SettingsLightSubtleCardBg = Color(0xFFEEF1FA)
private val SettingsLightTitleText = Color(0xFF1E293B)
private val SettingsLightBodyText = Color(0xFF1E293B)
private val SettingsLightMutedText = Color(0xFF64748B)
private val SettingsLightBorderBlue = Color(0xFF28558D)

private object SettingsDarkPalette {
    val BgCanvas = Color(0xFF141519)
    val CardSurface = Color(0xFF1E2028)
    val CardSurfaceAlt = Color(0xFF1A1C23)
    val ActiveBlue = Color(0xFF005CB8)
    val SelectedContainer = Color(0xFF173657)
    val AccentSky = Color(0xFFA6C4F0)
    val AccentLink = Color(0xFF5FA8FF)
    val TextPrimary = Color(0xFFF3F5F8)
    val TextSecondary = Color(0xFFB8C0CC)
    val TextMuted = Color(0xFF94A3B8)
    val BorderMuted = Color(0xFF2B2F3B)
}

@Composable
private fun settingsColor(light: Color, dark: Color): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) dark else light
}

private enum class SettingsResolvedLang {
    ZH_CN,
    ZH_TW,
    EN,
    JA,
    KO
}

private fun detectSettingsLang(mode: AppLanguageMode): SettingsResolvedLang {
    return when (mode) {
        AppLanguageMode.ZH_CN -> SettingsResolvedLang.ZH_CN
        AppLanguageMode.ZH_TW -> SettingsResolvedLang.ZH_TW
        AppLanguageMode.EN -> SettingsResolvedLang.EN
        AppLanguageMode.JA -> SettingsResolvedLang.JA
        AppLanguageMode.KO -> SettingsResolvedLang.KO

        AppLanguageMode.AUTO -> {
            when (PlatformLanguage.getSystemLanguageTag()) {
                "zh-CN" -> SettingsResolvedLang.ZH_CN
                "zh-TW" -> SettingsResolvedLang.ZH_TW
                "ja" -> SettingsResolvedLang.JA
                "ko" -> SettingsResolvedLang.KO
                else -> SettingsResolvedLang.EN
            }
        }
    }
}

private data class SettingsStrings(
    val catPrivileged: String,
    val catApp: String,
    val catInbound: String,
    val catProfiles: String,
    val catNetwork: String,
    val catHelp: String,
    val privilegeBasicLabel: String,
    val privilegeRunAsLabel: String,
    val themeSystem: String,
    val themeSystemSub: String,
    val themeLight: String,
    val themeLightSub: String,
    val themeDark: String,
    val themeDarkSub: String,
    val basicCardTitle: String,
    val basicCardSub: String,
    val basicBullets: List<String>,
    val runAsCardTitle: String,
    val runAsCardSub: String,
    val runAsBullets: List<String>,
    val activeBadge: String,
    val manageBtn: String,
    val switchBtn: String,
    val runAsDialogTitle: String,
    val runAsDialogDesc: String,
    val installedLabel: String,
    val uninstallBtn: String,
    val installBtn: String,
    val closeBtn: String,
    val cancelBtn: String,
    val confirmBtn: String,
    val addBtn: String,
    val autoStartTitle: String,
    val autoStartOnSub: String,
    val autoStartOffSub: String,
    val uiSectionTitle: String,
    val uiModeTitle: String,
    val sysProxySection: String,
    val listenAddrTitle: String,
    val listenAtSub: (String) -> String,
    val excludesTitle: String,
    val excludesCountSub: (Int) -> String,
    val tunSection: String,
    val tunAddrTitle: String,
    val tunAddrSub: (String) -> String,
    val autoRouteTitle: String,
    val autoRouteSub: String,
    val dnsHijackTitle: String,
    val dnsHijackSub: String,
    val tunBoostTitle: String,
    val tunBoostSub: String,
    val dnsSection: String,
    val ipv6FilterTitle: String,
    val ipv6FilterSub: String,
    val useHostsTitle: String,
    val useHostsOnSub: String,
    val useHostsOffSub: String,
    val httpSocksSection: String,
    val authUsersTitle: String,
    val authUsersNoneSub: String,
    val authUsersCountSub: (Int) -> String,
    val extCtrlSection: String,
    val secretTitle: String,
    val secretNoneSub: String,
    val secretSetSub: (String) -> String,
    val updaterSection: String,
    val downloadWithProxyTitle: String,
    val downloadWithProxySub: String,
    val notifySuccessTitle: String,
    val notifySuccessSub: String,
    val notifyFailureTitle: String,
    val notifyFailureSub: String,
    val maxRetryTitle: String,
    val maxRetryZeroSub: String,
    val maxRetryCountSub: (Int) -> String,
    val outboundSection: String,
    val ipv6Title: String,
    val ipv6Sub: String,
    val resolverSection: String,
    val primaryNsTitle: String,
    val primaryNsNoneSub: String,
    val primaryNsCountSub: (Int) -> String,
    val fallbackNsTitle: String,
    val fallbackNsNoneSub: String,
    val fallbackNsCountSub: (Int) -> String,
    val bootstrapNsTitle: String,
    val bootstrapNsNoneSub: String,
    val bootstrapNsCountSub: (Int) -> String,
    val fallbackGeoIpTitle: String,
    val fallbackGeoIpOnSub: String,
    val fallbackGeoIpOffSub: String,
    val fallbackGeoIpCodeTitle: String,
    val fallbackGeoIpCodeSub: (String) -> String,
    val fallbackIpCidrTitle: String,
    val fallbackIpCidrNoneSub: String,
    val fallbackIpCidrCountSub: (Int) -> String,
    val fallbackHostsTitle: String,
    val fallbackHostsNoneSub: String,
    val fallbackHostsCountSub: (Int) -> String,
    val fakeIpSection: String,
    val enabledTitle: String,
    val fakeIpEnabledSub: String,
    val fakeIpRangeTitle: String,
    val fakeIpRangeSub: (String) -> String,
    val fakeIpFilterTitle: String,
    val fakeIpFilterSub: (Int) -> String,
    val hostsSection: String,
    val hostsMappingTitle: String,
    val hostsNoneSub: String,
    val hostsCountSub: (Int) -> String,
    val interfaceSection: String,
    val staticInterfaceTitle: String,
    val staticInterfaceDefaultSub: String,
    val staticInterfaceBoundSub: (String) -> String,
    val autoDetectInterfaceTitle: String,
    val autoDetectInterfaceSub: String,
    val toolsSection: String,
    val bugReportTitle: String,
    val bugReportSub: String,
    val dataDirTitle: String,
    val dataDirSub: String,
    val updatesSection: String,
    val checkUpdateTitle: String,
    val checkUpdateSub: (String) -> String,
    val communitySection: String,
    val repoTitle: String,
    val repoSub: (String) -> String,
    val issuesTitle: String,
    val issuesSub: String,
    val docsTitle: String,
    val docsSub: String,
    val createBugReportBtn: String,
    val createPlainBugReportBtn: String,
    val defaultEncryptedBugReportMsg: String,
    val defaultPlainBugReportMsg: String,
    val checkingUpdateMsg: String,
    val noUpdateDefaultNotes: String,
    val foundNewVersionMsg: (String, String) -> String,
    val currentVersionMsg: (String) -> String,
    val openReleasesBtn: String,
    val laterBtn: String
)

private fun settingsStringsFor(lang: SettingsResolvedLang): SettingsStrings {
    return when (lang) {
        SettingsResolvedLang.ZH_TW -> SettingsStrings(
            catPrivileged = "特權模式",
            catApp = "App",
            catInbound = "入站",
            catProfiles = "設定",
            catNetwork = "網路",
            catHelp = "說明",
            privilegeBasicLabel = "一般使用者模式",
            privilegeRunAsLabel = "在 RunAs 中執行。",
            themeSystem = "跟隨系統",
            themeSystemSub = "介面主題模式跟隨系統設定。",
            themeLight = "淺色",
            themeLightSub = "始終使用淺色介面主題。",
            themeDark = "深色",
            themeDarkSub = "始終使用深色介面主題。",
            basicCardTitle = "基礎模式 (Basic Mode)",
            basicCardSub = "以一般使用者權限執行。",
            basicBullets = listOf(
                "開箱即用，無需提權服務。",
                "支援自動設定系統代理。",
                "支援手動設定 HTTP / Socks5 / Redirect 代理。",
                "處理程序規則支援受限。"
            ),
            runAsCardTitle = "RunAs 模式",
            runAsCardSub = "在 RunAs 提權環境下執行。",
            runAsBullets = listOf(
                "需要安裝並啟用 RunAs 服務。",
                "支援自動設定 TUN 虛擬網卡與系統代理。",
                "支援手動設定 HTTP / Socks5 / Redirect 代理。",
                "完整支援處理程序比對與進階路由規則。"
            ),
            activeBadge = "目前使用中",
            manageBtn = "管理",
            switchBtn = "切換",
            runAsDialogTitle = "RunAs 模式",
            runAsDialogDesc = "RunAs 是內建的特權權限提升服務，用於接管 TUN 網卡與系統級網路路由。",
            installedLabel = "已安裝：",
            uninstallBtn = "解除安裝",
            installBtn = "安裝",
            closeBtn = "關閉",
            cancelBtn = "取消",
            confirmBtn = "確定",
            addBtn = "新增",
            autoStartTitle = "開機自啟",
            autoStartOnSub = "允許應用程式在系統啟動時自動執行。",
            autoStartOffSub = "禁止應用程式在系統啟動時自動執行。",
            uiSectionTitle = "介面 (UI)",
            uiModeTitle = "介面模式",
            sysProxySection = "系統代理 (System Proxy)",
            listenAddrTitle = "監聽位址",
            listenAtSub = { addr -> "監聽於 $addr。" },
            excludesTitle = "排除清單",
            excludesCountSub = { n -> "已排除 $n 個主機位址。" },
            tunSection = "TUN 虛擬網卡",
            tunAddrTitle = "裝置位址",
            tunAddrSub = { addr -> "將 $addr 設為 TUN 虛擬網卡網段。" },
            autoRouteTitle = "自動路由",
            autoRouteSub = "自動將 TUN 網卡作為預設閘道插入系統路由表。",
            dnsHijackTitle = "DNS 劫持",
            dnsHijackSub = "透過 TUN 裝置劫持所有 UDP/TCP DNS 查詢請求。",
            tunBoostTitle = "效能增強 (Boost)",
            tunBoostSub = "允許增強 TUN 模式的 TCP 吞吐效能。",
            dnsSection = "DNS 伺服器",
            ipv6FilterTitle = "IPv6 過濾",
            ipv6FilterSub = "過濾 DNS 回應中的 IPv6 位址。",
            useHostsTitle = "使用 Hosts",
            useHostsOnSub = "優先回應 Hosts 檔案中的網域名稱對應。",
            useHostsOffSub = "不回應 Hosts 檔案中的網域名稱對應。",
            httpSocksSection = "HTTP 和 Socks5",
            authUsersTitle = "認證使用者",
            authUsersNoneSub = "無需身分驗證即可連線。",
            authUsersCountSub = { n -> "已設定 $n 個認證帳號。" },
            extCtrlSection = "外部控制器 (External Controller)",
            secretTitle = "存取金鑰 (Secret)",
            secretNoneSub = "允許任意用戶端無金鑰存取。",
            secretSetSub = { masked -> "已啟用存取金鑰保護 ($masked)。" },
            updaterSection = "更新器 (Updater)",
            downloadWithProxyTitle = "使用代理下載",
            downloadWithProxySub = "更新訂閱設定檔時透過目前代理鏈路下載。",
            notifySuccessTitle = "更新成功時通知",
            notifySuccessSub = "設定檔更新完成後發送系統通知。",
            notifyFailureTitle = "更新失敗時通知",
            notifyFailureSub = "設定檔更新失敗時發送系統通知。",
            maxRetryTitle = "最大重試次數",
            maxRetryZeroSub = "更新失敗時不自動重試。",
            maxRetryCountSub = { n -> "設定更新失敗時自動重試 $n 次。" },
            outboundSection = "出站 (Outbound)",
            ipv6Title = "IPv6",
            ipv6Sub = "允許建立連線時使用 IPv4/IPv6 雙堆疊撥號。",
            resolverSection = "解析器 (Resolver)",
            primaryNsTitle = "主 DNS 伺服器 (Primary NameServers)",
            primaryNsNoneSub = "未設定主 DNS 伺服器。",
            primaryNsCountSub = { n -> "優先使用 $n 個主解析伺服器。" },
            fallbackNsTitle = "備用 DNS 伺服器 (Fallback NameServers)",
            fallbackNsNoneSub = "始終使用主解析伺服器。",
            fallbackNsCountSub = { n -> "已設定 $n 個備用解析伺服器。" },
            bootstrapNsTitle = "引導 DNS 伺服器 (Bootstrap NameServers)",
            bootstrapNsNoneSub = "未設定引導伺服器。",
            bootstrapNsCountSub = { n -> "使用 $n 個伺服器解析 DoT/DoH 網域。" },
            fallbackGeoIpTitle = "Fallback GeoIP",
            fallbackGeoIpOnSub = "啟用基於 GeoIP 比對的備用 DNS 回退。",
            fallbackGeoIpOffSub = "不使用 GeoIP 比對進行 DNS 回退。",
            fallbackGeoIpCodeTitle = "Fallback GeoIP 代碼",
            fallbackGeoIpCodeSub = { code -> "使用 GeoIP 國家/地區代碼 $code 作為回退判定。" },
            fallbackIpCidrTitle = "Fallback IPCIDR",
            fallbackIpCidrNoneSub = "不使用子網路 CIDR 比對進行回退。",
            fallbackIpCidrCountSub = { n -> "已設定 $n 個回退子網路規則。" },
            fallbackHostsTitle = "Fallback Hosts",
            fallbackHostsNoneSub = "不使用主機名稱比對進行回退。",
            fallbackHostsCountSub = { n -> "已設定 $n 條回退主機對應。" },
            fakeIpSection = "Fake IP",
            enabledTitle = "啟用 (Enabled)",
            fakeIpEnabledSub = "傳回 Fake-IP 以快速取得目標主機並降低 DNS 解析延遲。",
            fakeIpRangeTitle = "IP 範圍 (Range)",
            fakeIpRangeSub = { range -> "在 $range 網段內分配 Fake-IP 位址。" },
            fakeIpFilterTitle = "過濾清單 (Filter)",
            fakeIpFilterSub = { n -> "命中 $n 條規則時傳回真實 IP 位址。" },
            hostsSection = "Hosts",
            hostsMappingTitle = "Hosts 對應",
            hostsNoneSub = "尚無靜態網域名稱位址對應。",
            hostsCountSub = { n -> "已設定 $n 條靜態位址對應。" },
            interfaceSection = "網路介面 (Interface)",
            staticInterfaceTitle = "靜態繫結網卡 (Static Interface)",
            staticInterfaceDefaultSub = "使用預設出站網路介面。",
            staticInterfaceBoundSub = { name -> "已繫結出站網卡：$name。" },
            autoDetectInterfaceTitle = "自動偵測網卡 (Auto Detect Interface)",
            autoDetectInterfaceSub = "自動偵測預設網路介面以轉送流量。",
            toolsSection = "工具 (Tools)",
            bugReportTitle = "BugReport 診斷工具",
            bugReportSub = "開啟診斷報告工具，打包執行環境、去識別化設定與錯誤記錄。",
            dataDirTitle = "資料與設定目錄",
            dataDirSub = "開啟本機應用程式設定、訂閱檔案與持久化統計儲存目錄。",
            updatesSection = "版本與更新",
            checkUpdateTitle = "檢查更新",
            checkUpdateSub = { ver -> "目前版本 $ver / 點擊檢查最新發行版。" },
            communitySection = "專案與社群",
            repoTitle = "查看軟體 GitHub 儲存庫",
            repoSub = { url -> "造訪開源儲存庫首頁 ($url)，取得原始碼與版本發布說明。" },
            issuesTitle = "提交問題回饋 (Issues)",
            issuesSub = "前往 GitHub Issues 提交 Bug 回饋或功能建議。",
            docsTitle = "使用說明文件與規則指南",
            docsSub = "查看 Clash / Mihomo 設定語法、分流規則與 TUN 模式說明。",
            createBugReportBtn = "產生診斷報告 (Create BugReport)",
            createPlainBugReportBtn = "產生未加密報告 (without Encrypt)",
            defaultEncryptedBugReportMsg = "已產生加密診斷報告：BugReport_encrypted.zip",
            defaultPlainBugReportMsg = "已產生未加密診斷報告：BugReport_plain.zip",
            checkingUpdateMsg = "正在連線 GitHub Releases 檢查最新版本...",
            noUpdateDefaultNotes = "目前已是最新版本，暫無可用更新。",
            foundNewVersionMsg = { latest, cur -> "發現新版本：$latest（目前：$cur）" },
            currentVersionMsg = { cur -> "目前版本：$cur" },
            openReleasesBtn = "前往 GitHub 下載",
            laterBtn = "稍後再說"
        )

        SettingsResolvedLang.EN -> SettingsStrings(
            catPrivileged = "Privileged",
            catApp = "App",
            catInbound = "Inbounds",
            catProfiles = "Profiles",
            catNetwork = "Network",
            catHelp = "Help",
            privilegeBasicLabel = "Normal user mode",
            privilegeRunAsLabel = "Running in RunAs.",
            themeSystem = "System",
            themeSystemSub = "Follow system theme preference.",
            themeLight = "Light",
            themeLightSub = "Always use light theme.",
            themeDark = "Dark",
            themeDarkSub = "Always use dark theme.",
            basicCardTitle = "Basic Mode",
            basicCardSub = "Running as normal user.",
            basicBullets = listOf(
                "Out of the box without privilege service.",
                "Auto configure System Proxy.",
                "Manual configure HTTP / Socks5 / Redirect proxy.",
                "Limited process rules support."
            ),
            runAsCardTitle = "RunAs Mode",
            runAsCardSub = "Running in RunAs.",
            runAsBullets = listOf(
                "RunAs service required.",
                "Auto configure TUN and System Proxy.",
                "Manual configure HTTP / Socks5 / Redirect proxy.",
                "Full process rules and routing support."
            ),
            activeBadge = "Active",
            manageBtn = "Manage",
            switchBtn = "Switch",
            runAsDialogTitle = "RunAs Mode",
            runAsDialogDesc = "RunAs is the built-in privilege helper service for TUN and system routing.",
            installedLabel = "Installed: ",
            uninstallBtn = "Uninstall",
            installBtn = "Install",
            closeBtn = "Close",
            cancelBtn = "Cancel",
            confirmBtn = "OK",
            addBtn = "Add",
            autoStartTitle = "Auto Start",
            autoStartOnSub = "Launch automatically on system startup.",
            autoStartOffSub = "Do not launch automatically on startup.",
            uiSectionTitle = "UI",
            uiModeTitle = "Theme Mode",
            sysProxySection = "System Proxy",
            listenAddrTitle = "Listen Address",
            listenAtSub = { addr -> "Listening on $addr." },
            excludesTitle = "Excludes",
            excludesCountSub = { n -> "$n excluded host entries." },
            tunSection = "TUN",
            tunAddrTitle = "Device Address",
            tunAddrSub = { addr -> "Use $addr for TUN virtual interface." },
            autoRouteTitle = "Auto Route",
            autoRouteSub = "Automatically route traffic through TUN.",
            dnsHijackTitle = "DNS Hijack",
            dnsHijackSub = "Hijack UDP/TCP DNS queries via TUN.",
            tunBoostTitle = "Boost",
            tunBoostSub = "Enhance TCP throughput in TUN mode.",
            dnsSection = "DNS Server",
            ipv6FilterTitle = "IPv6 Filter",
            ipv6FilterSub = "Filter IPv6 records in DNS responses.",
            useHostsTitle = "Use Hosts",
            useHostsOnSub = "Resolve hostnames from Hosts mappings first.",
            useHostsOffSub = "Ignore Hosts mappings.",
            httpSocksSection = "HTTP and Socks5",
            authUsersTitle = "Users",
            authUsersNoneSub = "No authentication required.",
            authUsersCountSub = { n -> "$n authenticated user(s) configured." },
            extCtrlSection = "External Controller",
            secretTitle = "Secret",
            secretNoneSub = "Allow unauthenticated controller access.",
            secretSetSub = { masked -> "Protected with secret ($masked)." },
            updaterSection = "Updater",
            downloadWithProxyTitle = "Download With Proxy",
            downloadWithProxySub = "Download profile updates through proxy.",
            notifySuccessTitle = "Notify On Success",
            notifySuccessSub = "Show notification when profile update succeeds.",
            notifyFailureTitle = "Notify On Failure",
            notifyFailureSub = "Show notification when profile update fails.",
            maxRetryTitle = "Max Retry Count",
            maxRetryZeroSub = "Do not retry automatically on failure.",
            maxRetryCountSub = { n -> "Retry up to $n time(s) on failure." },
            outboundSection = "Outbound",
            ipv6Title = "IPv6",
            ipv6Sub = "Enable IPv4/IPv6 dual-stack dialing.",
            resolverSection = "Resolver",
            primaryNsTitle = "Primary NameServers",
            primaryNsNoneSub = "No primary DNS servers configured.",
            primaryNsCountSub = { n -> "Prefer $n primary DNS server(s)." },
            fallbackNsTitle = "Fallback NameServers",
            fallbackNsNoneSub = "Always use primary DNS servers.",
            fallbackNsCountSub = { n -> "$n fallback DNS server(s) configured." },
            bootstrapNsTitle = "Bootstrap NameServers",
            bootstrapNsNoneSub = "No bootstrap DNS servers configured.",
            bootstrapNsCountSub = { n -> "Use $n server(s) to resolve DoT/DoH hosts." },
            fallbackGeoIpTitle = "Fallback GeoIP",
            fallbackGeoIpOnSub = "Use GeoIP matching for fallback DNS.",
            fallbackGeoIpOffSub = "Do not use GeoIP for DNS fallback.",
            fallbackGeoIpCodeTitle = "Fallback GeoIP Code",
            fallbackGeoIpCodeSub = { code -> "Use GeoIP country code $code for fallback." },
            fallbackIpCidrTitle = "Fallback IPCIDR",
            fallbackIpCidrNoneSub = "No subnet CIDR fallback rules.",
            fallbackIpCidrCountSub = { n -> "$n fallback IPCIDR rule(s) configured." },
            fallbackHostsTitle = "Fallback Hosts",
            fallbackHostsNoneSub = "No fallback host overrides.",
            fallbackHostsCountSub = { n -> "$n fallback host mapping(s) configured." },
            fakeIpSection = "Fake IP",
            enabledTitle = "Enabled",
            fakeIpEnabledSub = "Return Fake-IP to reduce DNS lookup latency.",
            fakeIpRangeTitle = "Range",
            fakeIpRangeSub = { range -> "Allocate Fake-IP addresses in $range." },
            fakeIpFilterTitle = "Filter",
            fakeIpFilterSub = { n -> "Return real IP when matching $n rule(s)." },
            hostsSection = "Hosts",
            hostsMappingTitle = "Hosts Mappings",
            hostsNoneSub = "No static host mappings.",
            hostsCountSub = { n -> "$n static host mapping(s) configured." },
            interfaceSection = "Interface",
            staticInterfaceTitle = "Static Interface",
            staticInterfaceDefaultSub = "Use default outbound network interface.",
            staticInterfaceBoundSub = { name -> "Bound to interface: $name." },
            autoDetectInterfaceTitle = "Auto Detect Interface",
            autoDetectInterfaceSub = "Auto detect default outbound interface.",
            toolsSection = "Tools",
            bugReportTitle = "BugReport",
            bugReportSub = "Package environment info, sanitized config, and logs.",
            dataDirTitle = "Data Directory",
            dataDirSub = "Open local configuration, profiles, and stats folder.",
            updatesSection = "Updates",
            checkUpdateTitle = "Check for Updates",
            checkUpdateSub = { ver -> "Current $ver / Check latest release." },
            communitySection = "Project & Community",
            repoTitle = "GitHub Repository",
            repoSub = { url -> "Open repository ($url) for source and releases." },
            issuesTitle = "Report Issues",
            issuesSub = "Submit bug reports or feature requests on GitHub.",
            docsTitle = "Documentation",
            docsSub = "Read Clash / Mihomo configuration and routing docs.",
            createBugReportBtn = "Create BugReport",
            createPlainBugReportBtn = "Create without Encrypt",
            defaultEncryptedBugReportMsg = "Created encrypted report: BugReport_encrypted.zip",
            defaultPlainBugReportMsg = "Created plain report: BugReport_plain.zip",
            checkingUpdateMsg = "Checking GitHub Releases for latest version...",
            noUpdateDefaultNotes = "You are running the latest version.",
            foundNewVersionMsg = { latest, cur -> "New version available: $latest (Current: $cur)" },
            currentVersionMsg = { cur -> "Current version: $cur" },
            openReleasesBtn = "Open GitHub Releases",
            laterBtn = "Later"
        )

        SettingsResolvedLang.JA -> SettingsStrings(
            catPrivileged = "特権モード",
            catApp = "アプリ",
            catInbound = "インバウンド",
            catProfiles = "プロファイル",
            catNetwork = "ネットワーク",
            catHelp = "ヘルプ",
            privilegeBasicLabel = "通常ユーザーモード",
            privilegeRunAsLabel = "RunAs で実行中。",
            themeSystem = "システムに従う",
            themeSystemSub = "システムのテーマ設定に従います。",
            themeLight = "ライト",
            themeLightSub = "常にライトテーマを使用します。",
            themeDark = "ダーク",
            themeDarkSub = "常にダークテーマを使用します。",
            basicCardTitle = "ベーシックモード (Basic Mode)",
            basicCardSub = "通常ユーザー権限で実行します。",
            basicBullets = listOf(
                "特権サービス不要ですぐに利用可能。",
                "システムプロキシを自動設定。",
                "HTTP / Socks5 / Redirect プロキシを手動設定可能。",
                "プロセスルールには制限があります。"
            ),
            runAsCardTitle = "RunAs モード",
            runAsCardSub = "RunAs 特権環境で実行します。",
            runAsBullets = listOf(
                "RunAs サービスのインストールと有効化が必要。",
                "TUN とシステムプロキシを自動設定。",
                "HTTP / Socks5 / Redirect プロキシを手動設定可能。",
                "プロセスルールと高度なルーティングに完全対応。"
            ),
            activeBadge = "使用中",
            manageBtn = "管理",
            switchBtn = "切替",
            runAsDialogTitle = "RunAs モード",
            runAsDialogDesc = "RunAs は TUN インターフェースとシステムルーティングを管理する特権サービスです。",
            installedLabel = "インストール済み：",
            uninstallBtn = "アンインストール",
            installBtn = "インストール",
            closeBtn = "閉じる",
            cancelBtn = "キャンセル",
            confirmBtn = "確定",
            addBtn = "追加",
            autoStartTitle = "自動起動",
            autoStartOnSub = "システム起動時に自動で実行します。",
            autoStartOffSub = "システム起動時に自動実行しません。",
            uiSectionTitle = "UI",
            uiModeTitle = "テーマモード",
            sysProxySection = "システムプロキシ",
            listenAddrTitle = "リッスンアドレス",
            listenAtSub = { addr -> "$addr で待機中。" },
            excludesTitle = "除外リスト",
            excludesCountSub = { n -> "$n 件のホストを除外中。" },
            tunSection = "TUN",
            tunAddrTitle = "デバイスアドレス",
            tunAddrSub = { addr -> "$addr を TUN 仮想インターフェースに使用。" },
            autoRouteTitle = "自動ルート",
            autoRouteSub = "TUN 経由でトラフィックを自動ルーティング。",
            dnsHijackTitle = "DNS ハイジャック",
            dnsHijackSub = "TUN 経由で UDP/TCP DNS クエリをハイジャック。",
            tunBoostTitle = "ブースト (Boost)",
            tunBoostSub = "TUN モードの TCP スループットを強化。",
            dnsSection = "DNS サーバー",
            ipv6FilterTitle = "IPv6 フィルター",
            ipv6FilterSub = "DNS 応答内の IPv6 レコードをフィルター。",
            useHostsTitle = "Hosts を使用",
            useHostsOnSub = "Hosts のマッピングを優先的に解決。",
            useHostsOffSub = "Hosts のマッピングを使用しない。",
            httpSocksSection = "HTTP / Socks5",
            authUsersTitle = "認証ユーザー",
            authUsersNoneSub = "認証なしで接続可能。",
            authUsersCountSub = { n -> "$n 件の認証ユーザーを設定済み。" },
            extCtrlSection = "外部コントローラー",
            secretTitle = "シークレット (Secret)",
            secretNoneSub = "シークレットなしでアクセスを許可。",
            secretSetSub = { masked -> "シークレット保護有効 ($masked)。" },
            updaterSection = "アップデーター",
            downloadWithProxyTitle = "プロキシ経由でダウンロード",
            downloadWithProxySub = "プロファイル更新時にプロキシを使用。",
            notifySuccessTitle = "成功時に通知",
            notifySuccessSub = "プロファイル更新完了時に通知を表示。",
            notifyFailureTitle = "失敗時に通知",
            notifyFailureSub = "プロファイル更新失敗時に通知を表示。",
            maxRetryTitle = "最大再試行回数",
            maxRetryZeroSub = "失敗時に自動再試行しません。",
            maxRetryCountSub = { n -> "失敗時に最大 $n 回再試行。" },
            outboundSection = "アウトバウンド",
            ipv6Title = "IPv6",
            ipv6Sub = "IPv4/IPv6 デュアルスタック接続を許可。",
            resolverSection = "リゾルバー",
            primaryNsTitle = "プライマリ DNS サーバー",
            primaryNsNoneSub = "プライマリ DNS が未設定です。",
            primaryNsCountSub = { n -> "$n 件のプライマリ DNS を優先使用。" },
            fallbackNsTitle = "フォールバック DNS サーバー",
            fallbackNsNoneSub = "常にプライマリ DNS を使用。",
            fallbackNsCountSub = { n -> "$n 件のフォールバック DNS を設定済み。" },
            bootstrapNsTitle = "ブートストラップ DNS サーバー",
            bootstrapNsNoneSub = "ブートストラップ DNS が未設定です。",
            bootstrapNsCountSub = { n -> "$n 件のサーバーで DoT/DoH ホストを解決。" },
            fallbackGeoIpTitle = "Fallback GeoIP",
            fallbackGeoIpOnSub = "GeoIP 一致でフォールバック DNS を使用。",
            fallbackGeoIpOffSub = "DNS フォールバックに GeoIP を使用しない。",
            fallbackGeoIpCodeTitle = "Fallback GeoIP コード",
            fallbackGeoIpCodeSub = { code -> "フォールバック判定に国コード $code を使用。" },
            fallbackIpCidrTitle = "Fallback IPCIDR",
            fallbackIpCidrNoneSub = "サブネット CIDR フォールバック規則なし。",
            fallbackIpCidrCountSub = { n -> "$n 件のフォールバック IPCIDR 規則を設定済み。" },
            fallbackHostsTitle = "Fallback Hosts",
            fallbackHostsNoneSub = "フォールバックホスト指定なし。",
            fallbackHostsCountSub = { n -> "$n 件のフォールバックホストを設定済み。" },
            fakeIpSection = "Fake IP",
            enabledTitle = "有効化",
            fakeIpEnabledSub = "Fake-IP を返して DNS 解決の遅延を低減。",
            fakeIpRangeTitle = "IP 範囲 (Range)",
            fakeIpRangeSub = { range -> "$range の範囲で Fake-IP を割り当て。" },
            fakeIpFilterTitle = "フィルター (Filter)",
            fakeIpFilterSub = { n -> "$n 件のルールに一致した場合は実 IP を返却。" },
            hostsSection = "Hosts",
            hostsMappingTitle = "Hosts マッピング",
            hostsNoneSub = "静的ホストマッピングはありません。",
            hostsCountSub = { n -> "$n 件の静的ホストマッピングを設定済み。" },
            interfaceSection = "インターフェース",
            staticInterfaceTitle = "固定インターフェース",
            staticInterfaceDefaultSub = "既定のアウトバウンドインターフェースを使用。",
            staticInterfaceBoundSub = { name -> "バインド済みインターフェース：$name。" },
            autoDetectInterfaceTitle = "インターフェース自動検出",
            autoDetectInterfaceSub = "既定のアウトバウンドインターフェースを自動検出。",
            toolsSection = "ツール",
            bugReportTitle = "BugReport 診断ツール",
            bugReportSub = "環境情報、サニタイズ済み設定、ログをパッケージ化。",
            dataDirTitle = "データディレクトリ",
            dataDirSub = "ローカル設定、プロファイル、統計フォルダを開く。",
            updatesSection = "アップデート",
            checkUpdateTitle = "更新を確認",
            checkUpdateSub = { ver -> "現在のバージョン $ver / 最新版を確認。" },
            communitySection = "プロジェクトとコミュニティ",
            repoTitle = "GitHub リポジトリ",
            repoSub = { url -> "ソースとリリース情報を見る ($url)。" },
            issuesTitle = "問題を報告 (Issues)",
            issuesSub = "GitHub Issues でバグ報告や要望を送信。",
            docsTitle = "ドキュメント",
            docsSub = "Clash / Mihomo の設定とルーティング解説を見る。",
            createBugReportBtn = "診断レポートを作成 (Create BugReport)",
            createPlainBugReportBtn = "暗号化なしで作成 (without Encrypt)",
            defaultEncryptedBugReportMsg = "暗号化診断レポートを作成しました：BugReport_encrypted.zip",
            defaultPlainBugReportMsg = "非暗号化診断レポートを作成しました：BugReport_plain.zip",
            checkingUpdateMsg = "GitHub Releases で最新バージョンを確認中...",
            noUpdateDefaultNotes = "最新バージョンを使用中です。",
            foundNewVersionMsg = { latest, cur -> "新しいバージョン：$latest（現在：$cur）" },
            currentVersionMsg = { cur -> "現在のバージョン：$cur" },
            openReleasesBtn = "GitHub で開く",
            laterBtn = "後で"
        )

        SettingsResolvedLang.KO -> SettingsStrings(
            catPrivileged = "특권 모드",
            catApp = "앱",
            catInbound = "인바운드",
            catProfiles = "프로필",
            catNetwork = "네트워크",
            catHelp = "도움말",
            privilegeBasicLabel = "일반 사용자 모드",
            privilegeRunAsLabel = "RunAs로 실행 중.",
            themeSystem = "시스템 설정",
            themeSystemSub = "시스템 테마 설정을 따릅니다.",
            themeLight = "라이트",
            themeLightSub = "항상 라이트 테마를 사용합니다.",
            themeDark = "다크",
            themeDarkSub = "항상 다크 테마를 사용합니다.",
            basicCardTitle = "기본 모드 (Basic Mode)",
            basicCardSub = "일반 사용자 권한으로 실행합니다.",
            basicBullets = listOf(
                "특권 서비스 없이 바로 사용 가능.",
                "시스템 프록시 자동 구성 지원.",
                "HTTP / Socks5 / Redirect 프록시 수동 구성 지원.",
                "프로세스 규칙 지원이 제한됩니다."
            ),
            runAsCardTitle = "RunAs 모드",
            runAsCardSub = "RunAs 특권 환경에서 실행합니다.",
            runAsBullets = listOf(
                "RunAs 서비스 설치 및 활성화 필요.",
                "TUN 및 시스템 프록시 자동 구성 지원.",
                "HTTP / Socks5 / Redirect 프록시 수동 구성 지원.",
                "프로세스 규칙 및 고급 라우팅 전체 지원."
            ),
            activeBadge = "사용 중",
            manageBtn = "관리",
            switchBtn = "전환",
            runAsDialogTitle = "RunAs 모드",
            runAsDialogDesc = "RunAs는 TUN 인터페이스 및 시스템 라우팅을 제어하는 내장 특권 서비스입니다.",
            installedLabel = "설치됨: ",
            uninstallBtn = "제거",
            installBtn = "설치",
            closeBtn = "닫기",
            cancelBtn = "취소",
            confirmBtn = "확인",
            addBtn = "추가",
            autoStartTitle = "자동 시작",
            autoStartOnSub = "시스템 시작 시 자동으로 실행합니다.",
            autoStartOffSub = "시스템 시작 시 자동으로 실행하지 않습니다.",
            uiSectionTitle = "UI",
            uiModeTitle = "테마 모드",
            sysProxySection = "시스템 프록시",
            listenAddrTitle = "수신 주소",
            listenAtSub = { addr -> "$addr 에서 수신 대기 중." },
            excludesTitle = "제외 목록",
            excludesCountSub = { n -> "${n}개 호스트 제외됨." },
            tunSection = "TUN",
            tunAddrTitle = "장치 주소",
            tunAddrSub = { addr -> "TUN 가상 인터페이스에 $addr 사용." },
            autoRouteTitle = "자동 라우팅",
            autoRouteSub = "TUN을 통해 트래픽을 자동으로 라우팅합니다.",
            dnsHijackTitle = "DNS 하이재킹",
            dnsHijackSub = "TUN을 통해 UDP/TCP DNS 쿼리를 가로챕니다.",
            tunBoostTitle = "부스트 (Boost)",
            tunBoostSub = "TUN 모드 TCP 처리량을 향상합니다.",
            dnsSection = "DNS 서버",
            ipv6FilterTitle = "IPv6 필터",
            ipv6FilterSub = "DNS 응답의 IPv6 레코드를 필터링합니다.",
            useHostsTitle = "Hosts 사용",
            useHostsOnSub = "Hosts 매핑을 우선적으로 해석합니다.",
            useHostsOffSub = "Hosts 매핑을 사용하지 않습니다.",
            httpSocksSection = "HTTP 및 Socks5",
            authUsersTitle = "인증 사용자",
            authUsersNoneSub = "인증 없이 연결할 수 있습니다.",
            authUsersCountSub = { n -> "${n}명의 인증 사용자 구성됨." },
            extCtrlSection = "외부 컨트롤러",
            secretTitle = "시크릿 (Secret)",
            secretNoneSub = "시크릿 없이 컨트롤러 접근을 허용합니다.",
            secretSetSub = { masked -> "시크릿 보호 활성화됨 ($masked)." },
            updaterSection = "업데이터",
            downloadWithProxyTitle = "프록시로 다운로드",
            downloadWithProxySub = "프로필 업데이트 시 프록시를 통해 다운로드합니다.",
            notifySuccessTitle = "성공 시 알림",
            notifySuccessSub = "프로필 업데이트 성공 시 알림을 표시합니다.",
            notifyFailureTitle = "실패 시 알림",
            notifyFailureSub = "프로필 업데이트 실패 시 알림을 표시합니다.",
            maxRetryTitle = "최대 재시도 횟수",
            maxRetryZeroSub = "실패 시 자동으로 재시도하지 않습니다.",
            maxRetryCountSub = { n -> "실패 시 최대 ${n}회 재시도합니다." },
            outboundSection = "아웃바운드",
            ipv6Title = "IPv6",
            ipv6Sub = "IPv4/IPv6 듀얼 스택 연결을 허용합니다.",
            resolverSection = "리졸버",
            primaryNsTitle = "기본 DNS 서버",
            primaryNsNoneSub = "기본 DNS 서버가 구성되지 않았습니다.",
            primaryNsCountSub = { n -> "${n}개 기본 DNS 서버 우선 사용." },
            fallbackNsTitle = "대체 DNS 서버",
            fallbackNsNoneSub = "항상 기본 DNS 서버를 사용합니다.",
            fallbackNsCountSub = { n -> "${n}개 대체 DNS 서버 구성됨." },
            bootstrapNsTitle = "부트스트랩 DNS 서버",
            bootstrapNsNoneSub = "부트스트랩 DNS 서버가 구성되지 않았습니다.",
            bootstrapNsCountSub = { n -> "${n}개 서버로 DoT/DoH 호스트를 해석합니다." },
            fallbackGeoIpTitle = "Fallback GeoIP",
            fallbackGeoIpOnSub = "GeoIP 일치를 사용하여 대체 DNS로 전환합니다.",
            fallbackGeoIpOffSub = "DNS 대체에 GeoIP를 사용하지 않습니다.",
            fallbackGeoIpCodeTitle = "Fallback GeoIP 코드",
            fallbackGeoIpCodeSub = { code -> "대체 판정에 GeoIP 국가 코드 $code 사용." },
            fallbackIpCidrTitle = "Fallback IPCIDR",
            fallbackIpCidrNoneSub = "서브넷 CIDR 대체 규칙이 없습니다.",
            fallbackIpCidrCountSub = { n -> "${n}개 대체 IPCIDR 규칙 구성됨." },
            fallbackHostsTitle = "Fallback Hosts",
            fallbackHostsNoneSub = "대체 호스트 재정의가 없습니다.",
            fallbackHostsCountSub = { n -> "${n}개 대체 호스트 매핑 구성됨." },
            fakeIpSection = "Fake IP",
            enabledTitle = "활성화",
            fakeIpEnabledSub = "Fake-IP를 반환하여 DNS 조회 지연을 줄입니다.",
            fakeIpRangeTitle = "IP 범위 (Range)",
            fakeIpRangeSub = { range -> "$range 범위에서 Fake-IP 주소 할당." },
            fakeIpFilterTitle = "필터 (Filter)",
            fakeIpFilterSub = { n -> "${n}개 규칙과 일치하면 실제 IP 반환." },
            hostsSection = "Hosts",
            hostsMappingTitle = "Hosts 매핑",
            hostsNoneSub = "정적 호스트 매핑이 없습니다.",
            hostsCountSub = { n -> "${n}개 정적 호스트 매핑 구성됨." },
            interfaceSection = "인터페이스",
            staticInterfaceTitle = "고정 인터페이스",
            staticInterfaceDefaultSub = "기본 아웃바운드 네트워크 인터페이스를 사용합니다.",
            staticInterfaceBoundSub = { name -> "바인딩된 인터페이스: $name." },
            autoDetectInterfaceTitle = "인터페이스 자동 감지",
            autoDetectInterfaceSub = "기본 아웃바운드 인터페이스를 자동으로 감지합니다.",
            toolsSection = "도구",
            bugReportTitle = "BugReport 진단 도구",
            bugReportSub = "환경 정보, 민감 정보 제거된 설정 및 로그를 패키징합니다.",
            dataDirTitle = "데이터 디렉터리",
            dataDirSub = "로컬 설정, 프로필 및 통계 폴더를 엽니다.",
            updatesSection = "업데이트",
            checkUpdateTitle = "업데이트 확인",
            checkUpdateSub = { ver -> "현재 버전 $ver / 최신 릴리스 확인." },
            communitySection = "프로젝트 및 커뮤니티",
            repoTitle = "GitHub 저장소",
            repoSub = { url -> "소스 및 릴리스 정보 보기 ($url)." },
            issuesTitle = "이슈 보고 (Issues)",
            issuesSub = "GitHub Issues에 버그 및 기능 요청 제출.",
            docsTitle = "문서",
            docsSub = "Clash / Mihomo 구성 및 라우팅 문서 보기.",
            createBugReportBtn = "진단 보고서 생성 (Create BugReport)",
            createPlainBugReportBtn = "암호화 없이 생성 (without Encrypt)",
            defaultEncryptedBugReportMsg = "암호화된 진단 보고서 생성됨: BugReport_encrypted.zip",
            defaultPlainBugReportMsg = "암호화되지 않은 진단 보고서 생성됨: BugReport_plain.zip",
            checkingUpdateMsg = "GitHub Releases에서 최신 버전을 확인하는 중...",
            noUpdateDefaultNotes = "현재 최신 버전을 사용 중입니다.",
            foundNewVersionMsg = { latest, cur -> "새 버전 발견: $latest (현재: $cur)" },
            currentVersionMsg = { cur -> "현재 버전: $cur" },
            openReleasesBtn = "GitHub에서 열기",
            laterBtn = "나중에"
        )

        SettingsResolvedLang.ZH_CN -> SettingsStrings(
            catPrivileged = "特权模式",
            catApp = "App",
            catInbound = "入站",
            catProfiles = "配置",
            catNetwork = "网络",
            catHelp = "帮助",
            privilegeBasicLabel = "普通用户模式",
            privilegeRunAsLabel = "在 RunAs 中运行。",
            themeSystem = "跟随系统",
            themeSystemSub = "界面主题模式跟随系统设置。",
            themeLight = "浅色",
            themeLightSub = "始终使用浅色界面主题。",
            themeDark = "深色",
            themeDarkSub = "始终使用深色界面主题。",
            basicCardTitle = "基础模式 (Basic Mode)",
            basicCardSub = "以普通用户权限运行。",
            basicBullets = listOf(
                "开箱即用，无需提权服务。",
                "支持自动配置系统代理。",
                "支持手动配置 HTTP / Socks5 / Redirect 代理。",
                "进程规则支持受限。"
            ),
            runAsCardTitle = "RunAs 模式",
            runAsCardSub = "在 RunAs 提权环境下运行。",
            runAsBullets = listOf(
                "需要安装并启用 RunAs 服务。",
                "支持自动配置 TUN 虚拟网卡与系统代理。",
                "支持手动配置 HTTP / Socks5 / Redirect 代理。",
                "完整支持进程匹配与高级路由规则。"
            ),
            activeBadge = "当前使用中",
            manageBtn = "管理",
            switchBtn = "切换",
            runAsDialogTitle = "RunAs 模式",
            runAsDialogDesc = "RunAs 是内置的特权权限提升服务，用于接管 TUN 网卡与系统级网络路由。",
            installedLabel = "已安装：",
            uninstallBtn = "卸载",
            installBtn = "安装",
            closeBtn = "关闭",
            cancelBtn = "取消",
            confirmBtn = "确定",
            addBtn = "添加",
            autoStartTitle = "开机自启",
            autoStartOnSub = "允许应用在系统启动时自动运行。",
            autoStartOffSub = "禁止应用在系统启动时自动运行。",
            uiSectionTitle = "界面 (UI)",
            uiModeTitle = "界面模式",
            sysProxySection = "系统代理 (System Proxy)",
            listenAddrTitle = "监听地址",
            listenAtSub = { addr -> "监听于 $addr。" },
            excludesTitle = "排除列表",
            excludesCountSub = { n -> "已排除 $n 个主机地址。" },
            tunSection = "TUN 虚拟网卡",
            tunAddrTitle = "设备地址",
            tunAddrSub = { addr -> "将 $addr 设为 TUN 虚拟网卡网段。" },
            autoRouteTitle = "自动路由",
            autoRouteSub = "自动将 TUN 网卡作为默认网关插入系统路由表。",
            dnsHijackTitle = "DNS 劫持",
            dnsHijackSub = "通过 TUN 设备劫持所有 UDP/TCP DNS 查询请求。",
            tunBoostTitle = "性能增强 (Boost)",
            tunBoostSub = "允许增强 TUN 模式的 TCP 吞吐性能。",
            dnsSection = "DNS 服务器",
            ipv6FilterTitle = "IPv6 过滤",
            ipv6FilterSub = "过滤 DNS 响应中的 IPv6 地址。",
            useHostsTitle = "使用 Hosts",
            useHostsOnSub = "优先响应 Hosts 文件中的域名映射。",
            useHostsOffSub = "不响应 Hosts 文件中的域名映射。",
            httpSocksSection = "HTTP 和 Socks5",
            authUsersTitle = "认证用户",
            authUsersNoneSub = "无需身份验证即可连接。",
            authUsersCountSub = { n -> "已配置 $n 个认证账号。" },
            extCtrlSection = "外部控制器 (External Controller)",
            secretTitle = "访问密钥 (Secret)",
            secretNoneSub = "允许任意客户端无密钥访问。",
            secretSetSub = { masked -> "已启用访问密钥保护 ($masked)。" },
            updaterSection = "更新器 (Updater)",
            downloadWithProxyTitle = "使用代理下载",
            downloadWithProxySub = "更新订阅配置文件时通过当前代理链路下载。",
            notifySuccessTitle = "更新成功时通知",
            notifySuccessSub = "配置文件更新完成后发送系统通知。",
            notifyFailureTitle = "更新失败时通知",
            notifyFailureSub = "配置文件更新失败时发送系统通知。",
            maxRetryTitle = "最大重试次数",
            maxRetryZeroSub = "更新失败时不自动重试。",
            maxRetryCountSub = { n -> "配置更新失败时自动重试 $n 次。" },
            outboundSection = "出站 (Outbound)",
            ipv6Title = "IPv6",
            ipv6Sub = "允许建立连接时使用 IPv4/IPv6 双栈拨号。",
            resolverSection = "解析器 (Resolver)",
            primaryNsTitle = "主 DNS 服务器 (Primary NameServers)",
            primaryNsNoneSub = "未配置主 DNS 服务器。",
            primaryNsCountSub = { n -> "优先使用 $n 个主解析服务器。" },
            fallbackNsTitle = "备用 DNS 服务器 (Fallback NameServers)",
            fallbackNsNoneSub = "始终使用主解析服务器。",
            fallbackNsCountSub = { n -> "已配置 $n 个备用解析服务器。" },
            bootstrapNsTitle = "引导 DNS 服务器 (Bootstrap NameServers)",
            bootstrapNsNoneSub = "未配置引导服务器。",
            bootstrapNsCountSub = { n -> "使用 $n 个服务器解析 DoT/DoH 域名。" },
            fallbackGeoIpTitle = "Fallback GeoIP",
            fallbackGeoIpOnSub = "启用基于 GeoIP 匹配的备用 DNS 回退。",
            fallbackGeoIpOffSub = "不使用 GeoIP 匹配进行 DNS 回退。",
            fallbackGeoIpCodeTitle = "Fallback GeoIP 代码",
            fallbackGeoIpCodeSub = { code -> "使用 GeoIP 国家代码 $code 作为回退判定。" },
            fallbackIpCidrTitle = "Fallback IPCIDR",
            fallbackIpCidrNoneSub = "不使用子网 CIDR 匹配进行回退。",
            fallbackIpCidrCountSub = { n -> "已配置 $n 个回退子网规则。" },
            fallbackHostsTitle = "Fallback Hosts",
            fallbackHostsNoneSub = "不使用主机名匹配进行回退。",
            fallbackHostsCountSub = { n -> "已配置 $n 条回退主机映射。" },
            fakeIpSection = "Fake IP",
            enabledTitle = "启用 (Enabled)",
            fakeIpEnabledSub = "返回 Fake-IP 以快速获取目标主机并降低 DNS 解析延迟。",
            fakeIpRangeTitle = "IP 范围 (Range)",
            fakeIpRangeSub = { range -> "在 $range 网段内分配 Fake-IP 地址。" },
            fakeIpFilterTitle = "过滤列表 (Filter)",
            fakeIpFilterSub = { n -> "命中 $n 条规则时返回真实 IP 地址。" },
            hostsSection = "Hosts",
            hostsMappingTitle = "Hosts 映射",
            hostsNoneSub = "暂无静态域名地址映射。",
            hostsCountSub = { n -> "已配置 $n 条静态地址映射。" },
            interfaceSection = "网络接口 (Interface)",
            staticInterfaceTitle = "静态绑定网卡 (Static Interface)",
            staticInterfaceDefaultSub = "使用默认出站网络接口。",
            staticInterfaceBoundSub = { name -> "已绑定出站网卡：$name。" },
            autoDetectInterfaceTitle = "自动检测网卡 (Auto Detect Interface)",
            autoDetectInterfaceSub = "自动检测默认网络接口以转发流量。",
            toolsSection = "工具 (Tools)",
            bugReportTitle = "BugReport 诊断工具",
            bugReportSub = "打开诊断报告工具，打包运行环境、脱敏配置与错误日志。",
            dataDirTitle = "数据与配置目录",
            dataDirSub = "打开本地应用配置、订阅文件与持久化统计存储目录。",
            updatesSection = "版本与更新",
            checkUpdateTitle = "检查更新",
            checkUpdateSub = { ver -> "当前版本 $ver / 点击检查最新发行版。" },
            communitySection = "项目与社区",
            repoTitle = "查看软件 GitHub 仓库",
            repoSub = { url -> "访问开源仓库主页 ($url)，获取源码与版本发布说明。" },
            issuesTitle = "提交问题反馈 (Issues)",
            issuesSub = "前往 GitHub Issues 提交 Bug 反馈或功能建议。",
            docsTitle = "使用文档与规则指南",
            docsSub = "查看 Clash / Mihomo 配置语法、分流规则与 TUN 模式说明。",
            createBugReportBtn = "生成诊断报告 (Create BugReport)",
            createPlainBugReportBtn = "生成未加密报告 (without Encrypt)",
            defaultEncryptedBugReportMsg = "已生成加密诊断报告：BugReport_encrypted.zip",
            defaultPlainBugReportMsg = "已生成未加密诊断报告：BugReport_plain.zip",
            checkingUpdateMsg = "正在连接 GitHub Releases 检查最新版本...",
            noUpdateDefaultNotes = "当前已是最新版本，暂无可用更新。",
            foundNewVersionMsg = { latest, cur -> "发现新版本：$latest（当前：$cur）" },
            currentVersionMsg = { cur -> "当前版本：$cur" },
            openReleasesBtn = "前往 GitHub 下载",
            laterBtn = "稍后再说"
        )
    }
}

enum class PrivilegeRunMode(val label: String) {
    BASIC("普通用户模式"),
    RUN_AS("在 RunAs 中运行。")
}

enum class AppThemeMode(val displayName: String, val subtitle: String) {
    FOLLOW_SYSTEM("跟随系统", "界面主题模式跟随系统设置。"),
    LIGHT("浅色", "始终使用浅色界面主题。"),
    DARK("深色", "始终使用深色界面主题。")
}

data class ProxyAuthUser(
    val username: String,
    val password: String
)

data class FullAppSettings(
    val privilegeMode: PrivilegeRunMode = PrivilegeRunMode.RUN_AS,
    val runAsInstalled: Boolean = true,
    val autoStart: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.FOLLOW_SYSTEM,
    val languageMode: AppLanguageMode = AppLanguageMode.AUTO,
    val systemProxyExcludes: List<String> = listOf("localhost", "127.0.0.1/8"),
    val tunBoost: Boolean = true,
    val proxyUsers: List<ProxyAuthUser> = emptyList(),
    val profileDownloadWithProxy: Boolean = true,
    val profileNotifyOnSuccess: Boolean = true,
    val profileNotifyOnFailure: Boolean = true,
    val profileMaxRetryCount: Int = 3,
    val outboundIpv6: Boolean = true,
    val primaryNameServers: List<String> = listOf(
        "223.5.5.5",
        "119.29.29.29",
        "https://dns.alidns.com/dns-query",
        "https://doh.pub/dns-query"
    ),
    val fallbackNameServers: List<String> = emptyList(),
    val bootstrapNameServers: List<String> = listOf("223.5.5.5", "119.29.29.29"),
    val fallbackGeoIp: Boolean = false,
    val fallbackGeoIpCode: String = "cn",
    val fallbackIpCidr: List<String> = emptyList(),
    val fallbackHosts: List<String> = emptyList(),
    val fakeIpRange: String = "198.18.0.0/16",
    val fakeIpFilter: List<String> = listOf(
        "*.lan", "*.local", "localhost.ptlogin2.qq.com", "+.msftconnecttest.com",
        "+.msftncsi.com", "ntp.*.com", "*.ntp.org.cn", "time.*.com",
        "time.*.gov", "time.*.apple.com", "time1.*.com", "time2.*.com",
        "time3.*.com", "time4.*.com", "time5.*.com"
    ),
    val staticHosts: List<String> = emptyList(),
    val autoDetectInterface: Boolean = true,
    val staticInterfaceName: String = ""
)

fun RuntimeEndpointConfig.toOverviewCardsRuntimeInfo(): OverviewCardsRuntimeInfo {
    val resolvedHttpSocksListen = "$httpSocksHost:${httpSocksPort ?: 7890}"
    val resolvedExternalCtrlListen = externalCtrlAddress?.takeIf { it.isNotBlank() }
        ?: "$externalCtrlHost:${externalCtrlPort ?: 9090}"

    return OverviewCardsRuntimeInfo(
        systemProxyListen = systemProxyAddress?.takeIf { it.isNotBlank() } ?: "127.0.0.1:0",
        tunAddress = tunAddress,
        tunAutoRoute = tunAutoRoute,
        tunDnsHijack = tunDnsHijack,
        tunStrictRoute = tunStrictRoute,
        dnsListen = dnsListenAddress?.takeIf { it.isNotBlank() } ?: "127.0.0.1:1053",
        dnsIpv6 = dnsIpv6,
        dnsFakeIp = dnsFakeIp,
        dnsHosts = dnsHosts,
        httpSocksListen = resolvedHttpSocksListen,
        httpSocksAuthEnabled = httpSocksAuthEnabled,
        externalCtrlListen = resolvedExternalCtrlListen,
        externalCtrlSecretEnabled = !externalCtrlSecret.isNullOrBlank()
    )
}

private fun parseHostAndPort(raw: String, defaultHost: String, defaultPort: Int): Pair<String, Int> {
    val trimmed = raw.trim()
    val idx = trimmed.lastIndexOf(':')
    if (idx <= 0 || idx >= trimmed.length - 1) return defaultHost to defaultPort
    val host = trimmed.substring(0, idx).trim().ifEmpty { defaultHost }
    val port = trimmed.substring(idx + 1).trim().toIntOrNull() ?: defaultPort
    return host to port
}

private enum class SettingsCategory(
    val icon: ImageVector
) {
    PrivilegedMode(Icons.Outlined.Tag),
    App(Icons.Outlined.DashboardCustomize),
    Inbound(Icons.AutoMirrored.Outlined.Login),
    Profiles(Icons.Outlined.TableChart),
    Network(Icons.Outlined.Language),
    Help(Icons.Outlined.HelpOutline)
}

private fun SettingsCategory.localizedTitle(strings: SettingsStrings): String = when (this) {
    SettingsCategory.PrivilegedMode -> strings.catPrivileged
    SettingsCategory.App -> strings.catApp
    SettingsCategory.Inbound -> strings.catInbound
    SettingsCategory.Profiles -> strings.catProfiles
    SettingsCategory.Network -> strings.catNetwork
    SettingsCategory.Help -> strings.catHelp
}

@Composable
private fun SettingsSidebar(
    selectedCategory: SettingsCategory,
    strings: SettingsStrings,
    privilegeSubtitle: String,
    topPadding: Dp,
    onSelectCategory: (SettingsCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedBg = settingsColor(SettingsLightSelectedContainer, SettingsDarkPalette.ActiveBlue)
    val cardBg = settingsColor(Color.White, SettingsDarkPalette.CardSurface)
    val selectedText = settingsColor(Color(0xFF1E293B), Color.White)
    val unselectedText = settingsColor(SettingsLightPrimaryBlue, SettingsDarkPalette.TextPrimary)
    val selectedSubText = settingsColor(Color(0xFF334155), Color.White.copy(alpha = 0.85f))
    val unselectedSubText =
        settingsColor(SettingsLightPrimaryBlue.copy(alpha = 0.85f), SettingsDarkPalette.TextSecondary)
    val borderColor = settingsColor(SettingsLightPrimaryBlue.copy(alpha = 0.28f), SettingsDarkPalette.BorderMuted)

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(top = topPadding, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        SettingsCategory.entries.forEach { category ->
            val isSelected = selectedCategory == category
            val isPrivileged = category == SettingsCategory.PrivilegedMode
            val titleText = category.localizedTitle(strings)

            if (isPrivileged) {
                Surface(
                    onClick = { onSelectCategory(category) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) selectedBg else cardBg,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) selectedBg else borderColor
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 35.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = category.icon,
                            contentDescription = titleText,
                            tint = if (isSelected) selectedText else unselectedText,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = titleText,
                                color = if (isSelected) selectedText else unselectedText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = privilegeSubtitle,
                                color = if (isSelected) selectedSubText else unselectedSubText,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
            } else {
                Surface(
                    onClick = { onSelectCategory(category) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) selectedBg else Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 25.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = category.icon,
                            contentDescription = titleText,
                            tint = if (isSelected) selectedText else unselectedText,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = titleText,
                            color = if (isSelected) selectedText else unselectedText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 16.sp,
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsDetailContent(
    category: SettingsCategory,
    strings: SettingsStrings,
    topPadding: Dp,
    endpoint: RuntimeEndpointConfig,
    onUpdateEndpoint: (RuntimeEndpointConfig) -> Unit,
    settings: FullAppSettings,
    onUpdateSettings: (FullAppSettings) -> Unit,
    onPrivilegedModeSwitch: ((targetMode: PrivilegeRunMode, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)?,
    onRunAsManageAction: ((install: Boolean, onDone: (success: Boolean, installed: Boolean) -> Unit) -> Unit)?,
    onAutoStartChange: ((enabled: Boolean, onDone: (success: Boolean) -> Unit) -> Unit)?,
    onThemeModeChange: ((mode: AppThemeMode) -> Unit)?,
    onCreateBugReport: ((encrypt: Boolean, onDone: (success: Boolean, outputPathOrMsg: String) -> Unit) -> Unit)?,
    onCheckUpdate: ((onResult: (hasUpdate: Boolean, latestVersion: String, releaseNotes: String) -> Unit) -> Unit)?,
    onOpenDataDirectory: (() -> Unit)?,
    appVersion: String,
    githubRepoUrl: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = topPadding, end = 6.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        when (category) {
            SettingsCategory.PrivilegedMode -> {
                PrivilegedSettingsView(
                    strings = strings,
                    settings = settings,
                    onUpdateSettings = onUpdateSettings,
                    onPrivilegedModeSwitch = onPrivilegedModeSwitch,
                    onRunAsManageAction = onRunAsManageAction
                )
            }

            SettingsCategory.App -> {
                AppSettingsView(
                    strings = strings,
                    settings = settings,
                    onUpdateSettings = onUpdateSettings,
                    onAutoStartChange = onAutoStartChange,
                    onThemeModeChange = onThemeModeChange
                )
            }

            SettingsCategory.Inbound -> {
                InboundSettingsView(
                    strings = strings,
                    endpoint = endpoint,
                    onUpdateEndpoint = onUpdateEndpoint,
                    settings = settings,
                    onUpdateSettings = onUpdateSettings
                )
            }

            SettingsCategory.Profiles -> {
                ProfilesSettingsView(
                    strings = strings,
                    settings = settings,
                    onUpdateSettings = onUpdateSettings
                )
            }

            SettingsCategory.Network -> {
                NetworkSettingsView(
                    strings = strings,
                    endpoint = endpoint,
                    onUpdateEndpoint = onUpdateEndpoint,
                    settings = settings,
                    onUpdateSettings = onUpdateSettings
                )
            }

            SettingsCategory.Help -> {
                HelpSettingsView(
                    strings = strings,
                    appVersion = appVersion,
                    githubRepoUrl = githubRepoUrl,
                    onCreateBugReport = onCreateBugReport,
                    onCheckUpdate = onCheckUpdate,
                    onOpenDataDirectory = onOpenDataDirectory
                )
            }
        }
    }
}

@Composable
fun SettingsPage(
    endpointConfig: RuntimeEndpointConfig = RuntimeEndpointConfig(),
    onSaveEndpointConfig: ((RuntimeEndpointConfig) -> Unit)? = null,
    fullSettings: FullAppSettings = FullAppSettings(),
    onFullSettingsChange: ((FullAppSettings) -> Unit)? = null,
    languageMode: AppLanguageMode = AppLanguageMode.AUTO,
    onPrivilegedModeSwitch: ((PrivilegeRunMode, (Boolean, String?) -> Unit) -> Unit)? = null,
    onRunAsManageAction: ((Boolean, (Boolean, Boolean) -> Unit) -> Unit)? = null,
    onAutoStartChange: ((Boolean, (Boolean) -> Unit) -> Unit)? = null,
    onThemeModeChange: ((AppThemeMode) -> Unit)? = null,
    onCreateBugReport: ((Boolean, (Boolean, String) -> Unit) -> Unit)? = null,
    onCheckUpdate: (((Boolean, String, String) -> Unit) -> Unit)? = null,
    onOpenDataDirectory: (() -> Unit)? = null,
    appVersion: String = "v1.0.0",
    githubRepoUrl: String = "https://github.com/changqingmundus/ClashPlatform"
) {
    val resolvedLang = remember(languageMode) {
        detectSettingsLang(languageMode)
    }

    val strings = remember(resolvedLang) {
        settingsStringsFor(resolvedLang)
    }

    val statusBarTop =
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    var selectedCategory by rememberSaveable {
        mutableStateOf(SettingsCategory.PrivilegedMode)
    }

    var showMobileDetail by rememberSaveable {
        mutableStateOf(false)
    }

    PlatformBackHandler(enabled = showMobileDetail) {
        showMobileDetail = false
    }

    var currentEndpoint by remember(endpointConfig) {
        mutableStateOf(endpointConfig)
    }

    var currentSettings by remember(fullSettings) {
        mutableStateOf(fullSettings)
    }

    val updateEndpoint: (RuntimeEndpointConfig) -> Unit = { updated ->
        currentEndpoint = updated
        onSaveEndpointConfig?.invoke(updated)
    }

    val updateSettings: (FullAppSettings) -> Unit = { updated ->
        currentSettings = updated
        onFullSettingsChange?.invoke(updated)
    }

    val privilegeSubtitle = when (currentSettings.privilegeMode) {
        PrivilegeRunMode.BASIC -> strings.privilegeBasicLabel
        PrivilegeRunMode.RUN_AS -> strings.privilegeRunAsLabel
    }

    val canvasBg = settingsColor(
        SettingsLightBg,
        SettingsDarkPalette.BgCanvas
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBg)
    ) {
        val isWide = maxWidth >= 600.dp

        Box(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter)
        ) {
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    SettingsSidebar(
                        selectedCategory = selectedCategory,
                        strings = strings,
                        privilegeSubtitle = privilegeSubtitle,
                        topPadding = statusBarTop + 14.dp,
                        onSelectCategory = {
                            selectedCategory = it
                        },
                        modifier = Modifier
                            .width(300.dp)
                            .fillMaxHeight()
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        SettingsDetailContent(
                            category = selectedCategory,
                            strings = strings,
                            topPadding = statusBarTop + 14.dp,
                            endpoint = currentEndpoint,
                            onUpdateEndpoint = updateEndpoint,
                            settings = currentSettings,
                            onUpdateSettings = updateSettings,
                            onPrivilegedModeSwitch = onPrivilegedModeSwitch,
                            onRunAsManageAction = onRunAsManageAction,
                            onAutoStartChange = onAutoStartChange,
                            onThemeModeChange = onThemeModeChange,
                            onCreateBugReport = onCreateBugReport,
                            onCheckUpdate = onCheckUpdate,
                            onOpenDataDirectory = onOpenDataDirectory,
                            appVersion = appVersion,
                            githubRepoUrl = githubRepoUrl
                        )
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {

                    // 主页面始终保留在底层
                    SettingsSidebar(
                        selectedCategory = selectedCategory,
                        strings = strings,
                        privilegeSubtitle = privilegeSubtitle,
                        topPadding = statusBarTop + 12.dp,
                        onSelectCategory = {
                            selectedCategory = it
                            showMobileDetail = true
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp)
                    )

                    // 子页面从右侧覆盖进入
                    AnimatedVisibility(
                        visible = showMobileDetail,
                        enter = slideInHorizontally(
                            initialOffsetX = { it },
                            animationSpec = tween(260)
                        ) + fadeIn(
                            animationSpec = tween(180)
                        ),
                        exit = slideOutHorizontally(
                            targetOffsetX = { it },
                            animationSpec = tween(220)
                        ) + fadeOut(
                            animationSpec = tween(160)
                        ),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(canvasBg)
                                .padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = statusBarTop + 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        showMobileDetail = false
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                        contentDescription = "Back"
                                    )
                                }

                                Text(
                                    text = selectedCategory.localizedTitle(strings),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = settingsColor(
                                        SettingsLightPrimaryBlue,
                                        SettingsDarkPalette.TextPrimary
                                    )
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                SettingsDetailContent(
                                    category = selectedCategory,
                                    strings = strings,
                                    topPadding = 4.dp,
                                    endpoint = currentEndpoint,
                                    onUpdateEndpoint = updateEndpoint,
                                    settings = currentSettings,
                                    onUpdateSettings = updateSettings,
                                    onPrivilegedModeSwitch = onPrivilegedModeSwitch,
                                    onRunAsManageAction = onRunAsManageAction,
                                    onAutoStartChange = onAutoStartChange,
                                    onThemeModeChange = onThemeModeChange,
                                    onCreateBugReport = onCreateBugReport,
                                    onCheckUpdate = onCheckUpdate,
                                    onOpenDataDirectory = onOpenDataDirectory,
                                    appVersion = appVersion,
                                    githubRepoUrl = githubRepoUrl
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivilegedSettingsView(
    strings: SettingsStrings,
    settings: FullAppSettings,
    onUpdateSettings: (FullAppSettings) -> Unit,
    onPrivilegedModeSwitch: ((targetMode: PrivilegeRunMode, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)?,
    onRunAsManageAction: ((install: Boolean, onDone: (success: Boolean, installed: Boolean) -> Unit) -> Unit)?
) {
    var switching by remember { mutableStateOf(false) }
    var managing by remember { mutableStateOf(false) }
    var showManageDialog by remember { mutableStateOf(false) }

    val isBasicActive = settings.privilegeMode == PrivilegeRunMode.BASIC
    val isRunAsActive = settings.privilegeMode == PrivilegeRunMode.RUN_AS

    val handleSwitchMode: (PrivilegeRunMode) -> Unit = { target ->
        if (!switching && settings.privilegeMode != target) {
            if (onPrivilegedModeSwitch == null) {
                onUpdateSettings(settings.copy(privilegeMode = target))
            } else {
                switching = true
                onPrivilegedModeSwitch(target) { success, _ ->
                    if (success) {
                        onUpdateSettings(settings.copy(privilegeMode = target))
                    }
                    switching = false
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PrivilegedModeCard(
            strings = strings,
            title = strings.basicCardTitle,
            subtitle = strings.basicCardSub,
            bullets = strings.basicBullets,
            isCurrentActive = isBasicActive,
            switchEnabled = !isBasicActive && !switching,
            onSwitchClick = { handleSwitchMode(PrivilegeRunMode.BASIC) }
        )

        PrivilegedModeCard(
            strings = strings,
            title = strings.runAsCardTitle,
            subtitle = strings.runAsCardSub,
            bullets = strings.runAsBullets,
            isCurrentActive = isRunAsActive,
            switchEnabled = !isRunAsActive && settings.runAsInstalled && !switching,
            showManageButton = true,
            onManageClick = { showManageDialog = true },
            onSwitchClick = { handleSwitchMode(PrivilegeRunMode.RUN_AS) }
        )
    }

    if (showManageDialog) {
        val dialogBg = settingsColor(SettingsLightSubtleCardBg, SettingsDarkPalette.CardSurface)
        val accentColor = settingsColor(SettingsLightPrimaryBlue, SettingsDarkPalette.AccentLink)
        val textPrimary = settingsColor(SettingsLightTitleText, SettingsDarkPalette.TextPrimary)
        val textMuted = settingsColor(SettingsLightMutedText, SettingsDarkPalette.TextMuted)

        AlertDialog(
            onDismissRequest = { if (!managing) showManageDialog = false },
            shape = RoundedCornerShape(18.dp),
            containerColor = dialogBg,
            title = {
                Text(
                    text = strings.runAsDialogTitle,
                    color = accentColor,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.runAsDialogDesc,
                        color = textPrimary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = strings.installedLabel,
                            color = textPrimary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = if (settings.runAsInstalled) "true" else "false",
                            color = accentColor,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !managing,
                    onClick = {
                        val targetInstall = !settings.runAsInstalled
                        if (onRunAsManageAction == null) {
                            val nextMode = if (!targetInstall && settings.privilegeMode == PrivilegeRunMode.RUN_AS) {
                                PrivilegeRunMode.BASIC
                            } else {
                                settings.privilegeMode
                            }
                            onUpdateSettings(
                                settings.copy(
                                    runAsInstalled = targetInstall,
                                    privilegeMode = nextMode
                                )
                            )
                            showManageDialog = false
                        } else {
                            managing = true
                            onRunAsManageAction(targetInstall) { success, installed ->
                                if (success) {
                                    val nextMode =
                                        if (!installed && settings.privilegeMode == PrivilegeRunMode.RUN_AS) {
                                            PrivilegeRunMode.BASIC
                                        } else {
                                            settings.privilegeMode
                                        }
                                    onUpdateSettings(
                                        settings.copy(
                                            runAsInstalled = installed,
                                            privilegeMode = nextMode
                                        )
                                    )
                                }
                                managing = false
                                showManageDialog = false
                            }
                        }
                    }
                ) {
                    Text(
                        text = if (settings.runAsInstalled) strings.uninstallBtn else strings.installBtn,
                        color = accentColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !managing,
                    onClick = { showManageDialog = false }
                ) {
                    Text(strings.closeBtn, color = textMuted)
                }
            }
        )
    }
}

@Composable
private fun PrivilegedModeCard(
    strings: SettingsStrings,
    title: String,
    subtitle: String,
    bullets: List<String>,
    isCurrentActive: Boolean,
    switchEnabled: Boolean,
    showManageButton: Boolean = false,
    onManageClick: (() -> Unit)? = null,
    onSwitchClick: () -> Unit
) {
    val cardBg = settingsColor(Color.White, SettingsDarkPalette.CardSurface)
    val borderColor = settingsColor(SettingsLightBorderBlue, SettingsDarkPalette.BorderMuted)
    val titleColor = settingsColor(SettingsLightPrimaryBlue, SettingsDarkPalette.TextPrimary)
    val subtitleColor = settingsColor(SettingsLightTitleText, SettingsDarkPalette.TextSecondary)
    val bulletColor = settingsColor(SettingsLightBodyText, SettingsDarkPalette.TextSecondary)
    val badgeBg = settingsColor(SettingsLightSelectedContainer, SettingsDarkPalette.SelectedContainer)
    val badgeText = settingsColor(SettingsLightPrimaryBlue, SettingsDarkPalette.AccentSky)
    val btnContainer = settingsColor(SettingsLightAccentBlue, SettingsDarkPalette.ActiveBlue)
    val btnDisabledContainer = settingsColor(Color(0xFFE2E8F0), Color(0xFF262933))
    val btnDisabledContent = settingsColor(Color(0xFF94A3B8), Color(0xFF6B7280))

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = titleColor,
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isCurrentActive) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeBg
                    ) {
                        Text(
                            text = strings.activeBadge,
                            color = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Text(
                text = subtitle,
                color = subtitleColor,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 14.sp
            )

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                bullets.forEach { line ->
                    Text(
                        text = "- $line",
                        color = bulletColor,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showManageButton && onManageClick != null) {
                    TextButton(
                        onClick = onManageClick,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = strings.manageBtn,
                            color = settingsColor(SettingsLightPrimaryBlue, SettingsDarkPalette.AccentLink),
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                Button(
                    onClick = onSwitchClick,
                    enabled = switchEnabled,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = btnContainer,
                        contentColor = Color.White,
                        disabledContainerColor = btnDisabledContainer,
                        disabledContentColor = btnDisabledContent
                    ),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 6.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text(
                        text = strings.switchBtn,
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun AppSettingsView(
    strings: SettingsStrings,
    settings: FullAppSettings,
    onUpdateSettings: (FullAppSettings) -> Unit,
    onAutoStartChange: ((enabled: Boolean, onDone: (success: Boolean) -> Unit) -> Unit)?,
    onThemeModeChange: ((mode: AppThemeMode) -> Unit)?
) {
    var autoStartLoading by remember { mutableStateOf(false) }
    var themeMenuExpanded by remember { mutableStateOf(false) }

    val themeOptions = remember(strings) {
        listOf(
            Triple(AppThemeMode.FOLLOW_SYSTEM, strings.themeSystem, strings.themeSystemSub),
            Triple(AppThemeMode.LIGHT, strings.themeLight, strings.themeLightSub),
            Triple(AppThemeMode.DARK, strings.themeDark, strings.themeDarkSub)
        )
    }

    val currentThemeEntry = themeOptions.firstOrNull { it.first == settings.themeMode }
        ?: themeOptions.first()

    val menuBg = settingsColor(SettingsLightSubtleCardBg, SettingsDarkPalette.CardSurface)
    val selectedMenuBg = settingsColor(SettingsLightAccentBlue, SettingsDarkPalette.ActiveBlue)
    val textPrimary = settingsColor(SettingsLightTitleText, SettingsDarkPalette.TextPrimary)

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        SettingsSectionGroup(title = strings.catApp) {
            SettingToggleItem(
                title = strings.autoStartTitle,
                subtitle = if (settings.autoStart) strings.autoStartOnSub else strings.autoStartOffSub,
                checked = settings.autoStart,
                enabled = !autoStartLoading,
                onCheckedChange = { target ->
                    if (onAutoStartChange == null) {
                        onUpdateSettings(settings.copy(autoStart = target))
                    } else {
                        autoStartLoading = true
                        onAutoStartChange(target) { success ->
                            if (success) {
                                onUpdateSettings(settings.copy(autoStart = target))
                            }
                            autoStartLoading = false
                        }
                    }
                }
            )
        }

        SettingsSectionGroup(title = strings.uiSectionTitle) {
            Box {
                SettingActionItem(
                    title = strings.uiModeTitle,
                    subtitle = currentThemeEntry.third,
                    trailingBadge = currentThemeEntry.second,
                    onClick = { themeMenuExpanded = true }
                )

                DropdownMenu(
                    expanded = themeMenuExpanded,
                    onDismissRequest = { themeMenuExpanded = false },
                    shape = RoundedCornerShape(12.dp),
                    containerColor = menuBg
                ) {
                    themeOptions.forEach { (mode, label, _) ->
                        val selected = settings.themeMode == mode
                        DropdownMenuItem(
                            modifier = Modifier
                                .width(190.dp)
                                .background(if (selected) selectedMenuBg else Color.Transparent),
                            text = {
                                Text(
                                    text = label,
                                    color = if (selected) Color.White else textPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                                )
                            },
                            onClick = {
                                themeMenuExpanded = false
                                onUpdateSettings(settings.copy(themeMode = mode))
                                onThemeModeChange?.invoke(mode)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InboundSettingsView(
    strings: SettingsStrings,
    endpoint: RuntimeEndpointConfig,
    onUpdateEndpoint: (RuntimeEndpointConfig) -> Unit,
    settings: FullAppSettings,
    onUpdateSettings: (FullAppSettings) -> Unit
) {
    var editingDialogType by remember { mutableStateOf<InboundDialogType?>(null) }

    val displaySystemProxy = endpoint.systemProxyAddress?.takeIf { it.isNotBlank() } ?: "127.0.0.1:0"
    val displayDnsListen = endpoint.dnsListenAddress?.takeIf { it.isNotBlank() } ?: "127.0.0.1:1053"
    val displayHttpSocks = "${endpoint.httpSocksHost}:${endpoint.httpSocksPort ?: 7890}"
    val displayExternalCtrl = endpoint.externalCtrlAddress?.takeIf { it.isNotBlank() }
        ?: "${endpoint.externalCtrlHost}:${endpoint.externalCtrlPort ?: 9090}"

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        SettingsSectionGroup(title = strings.sysProxySection) {
            SettingActionItem(
                title = strings.listenAddrTitle,
                subtitle = strings.listenAtSub(displaySystemProxy),
                onClick = { editingDialogType = InboundDialogType.SYSTEM_PROXY_LISTEN }
            )
            SettingActionItem(
                title = strings.excludesTitle,
                subtitle = strings.excludesCountSub(settings.systemProxyExcludes.size),
                onClick = { editingDialogType = InboundDialogType.SYSTEM_PROXY_EXCLUDES }
            )
        }

        SettingsSectionGroup(title = strings.tunSection) {
            SettingActionItem(
                title = strings.tunAddrTitle,
                subtitle = strings.tunAddrSub(endpoint.tunAddress),
                onClick = { editingDialogType = InboundDialogType.TUN_DEVICE_ADDRESS }
            )
            SettingToggleItem(
                title = strings.autoRouteTitle,
                subtitle = strings.autoRouteSub,
                checked = endpoint.tunAutoRoute,
                onCheckedChange = { onUpdateEndpoint(endpoint.copy(tunAutoRoute = it)) }
            )
            SettingToggleItem(
                title = strings.dnsHijackTitle,
                subtitle = strings.dnsHijackSub,
                checked = endpoint.tunDnsHijack,
                onCheckedChange = { onUpdateEndpoint(endpoint.copy(tunDnsHijack = it)) }
            )
            SettingToggleItem(
                title = strings.tunBoostTitle,
                subtitle = strings.tunBoostSub,
                checked = settings.tunBoost,
                onCheckedChange = {
                    onUpdateSettings(settings.copy(tunBoost = it))
                    onUpdateEndpoint(endpoint.copy(tunStrictRoute = it))
                }
            )
        }

        SettingsSectionGroup(title = strings.dnsSection) {
            SettingActionItem(
                title = strings.listenAddrTitle,
                subtitle = strings.listenAtSub(displayDnsListen),
                onClick = { editingDialogType = InboundDialogType.DNS_LISTEN }
            )
            SettingToggleItem(
                title = strings.ipv6FilterTitle,
                subtitle = strings.ipv6FilterSub,
                checked = endpoint.dnsIpv6,
                onCheckedChange = { onUpdateEndpoint(endpoint.copy(dnsIpv6 = it)) }
            )
            SettingToggleItem(
                title = strings.useHostsTitle,
                subtitle = if (endpoint.dnsHosts) strings.useHostsOnSub else strings.useHostsOffSub,
                checked = endpoint.dnsHosts,
                onCheckedChange = { onUpdateEndpoint(endpoint.copy(dnsHosts = it)) }
            )
        }

        SettingsSectionGroup(title = strings.httpSocksSection) {
            SettingActionItem(
                title = strings.listenAddrTitle,
                subtitle = strings.listenAtSub(displayHttpSocks),
                onClick = { editingDialogType = InboundDialogType.HTTP_SOCKS_LISTEN }
            )
            SettingActionItem(
                title = strings.authUsersTitle,
                subtitle = if (settings.proxyUsers.isEmpty()) {
                    strings.authUsersNoneSub
                } else {
                    strings.authUsersCountSub(settings.proxyUsers.size)
                },
                onClick = { editingDialogType = InboundDialogType.HTTP_SOCKS_USERS }
            )
        }

        SettingsSectionGroup(title = strings.extCtrlSection) {
            SettingActionItem(
                title = strings.listenAddrTitle,
                subtitle = strings.listenAtSub(displayExternalCtrl),
                onClick = { editingDialogType = InboundDialogType.EXTERNAL_CTRL_LISTEN }
            )
            SettingActionItem(
                title = strings.secretTitle,
                subtitle = if (endpoint.externalCtrlSecret.isNullOrBlank()) {
                    strings.secretNoneSub
                } else {
                    val masked = "*".repeat(endpoint.externalCtrlSecret.length.coerceAtMost(8))
                    strings.secretSetSub(masked)
                },
                onClick = { editingDialogType = InboundDialogType.EXTERNAL_CTRL_SECRET }
            )
        }
    }

    when (editingDialogType) {
        InboundDialogType.SYSTEM_PROXY_LISTEN -> {
            SingleTextEditorDialog(
                strings = strings,
                title = "${strings.sysProxySection} / ${strings.listenAddrTitle}",
                label = strings.listenAddrTitle,
                initialValue = displaySystemProxy,
                placeholder = "127.0.0.1:7890",
                onDismiss = { editingDialogType = null },
                onConfirm = { value ->
                    if (value.isNotBlank()) {
                        onUpdateEndpoint(endpoint.copy(systemProxyAddress = value.trim()))
                    }
                    editingDialogType = null
                }
            )
        }

        InboundDialogType.SYSTEM_PROXY_EXCLUDES -> {
            StringListEditorDialog(
                strings = strings,
                title = strings.excludesTitle,
                itemPlaceholder = "*.local",
                initialItems = settings.systemProxyExcludes,
                onDismiss = { editingDialogType = null },
                onConfirm = { newList ->
                    onUpdateSettings(settings.copy(systemProxyExcludes = newList))
                    editingDialogType = null
                }
            )
        }

        InboundDialogType.TUN_DEVICE_ADDRESS -> {
            SingleTextEditorDialog(
                strings = strings,
                title = strings.tunAddrTitle,
                label = strings.tunAddrTitle,
                initialValue = endpoint.tunAddress,
                placeholder = "198.18.0.1/16",
                onDismiss = { editingDialogType = null },
                onConfirm = { value ->
                    if (value.isNotBlank()) {
                        onUpdateEndpoint(endpoint.copy(tunAddress = value.trim()))
                    }
                    editingDialogType = null
                }
            )
        }

        InboundDialogType.DNS_LISTEN -> {
            SingleTextEditorDialog(
                strings = strings,
                title = "${strings.dnsSection} / ${strings.listenAddrTitle}",
                label = strings.listenAddrTitle,
                initialValue = displayDnsListen,
                placeholder = "127.0.0.1:1053",
                onDismiss = { editingDialogType = null },
                onConfirm = { value ->
                    if (value.isNotBlank()) {
                        onUpdateEndpoint(endpoint.copy(dnsListenAddress = value.trim()))
                    }
                    editingDialogType = null
                }
            )
        }

        InboundDialogType.HTTP_SOCKS_LISTEN -> {
            SingleTextEditorDialog(
                strings = strings,
                title = "${strings.httpSocksSection} / ${strings.listenAddrTitle}",
                label = strings.listenAddrTitle,
                initialValue = displayHttpSocks,
                placeholder = "127.0.0.1:7890",
                onDismiss = { editingDialogType = null },
                onConfirm = { value ->
                    if (value.isNotBlank()) {
                        val (h, p) = parseHostAndPort(value, "127.0.0.1", 7890)
                        onUpdateEndpoint(endpoint.copy(httpSocksHost = h, httpSocksPort = p))
                    }
                    editingDialogType = null
                }
            )
        }

        InboundDialogType.HTTP_SOCKS_USERS -> {
            ProxyUsersEditorDialog(
                strings = strings,
                initialUsers = settings.proxyUsers,
                onDismiss = { editingDialogType = null },
                onConfirm = { newUsers ->
                    onUpdateSettings(settings.copy(proxyUsers = newUsers))
                    onUpdateEndpoint(endpoint.copy(httpSocksAuthEnabled = newUsers.isNotEmpty()))
                    editingDialogType = null
                }
            )
        }

        InboundDialogType.EXTERNAL_CTRL_LISTEN -> {
            SingleTextEditorDialog(
                strings = strings,
                title = "${strings.extCtrlSection} / ${strings.listenAddrTitle}",
                label = strings.listenAddrTitle,
                initialValue = displayExternalCtrl,
                placeholder = "127.0.0.1:9090",
                onDismiss = { editingDialogType = null },
                onConfirm = { value ->
                    if (value.isNotBlank()) {
                        val trimmed = value.trim()
                        val (h, p) = parseHostAndPort(trimmed, "127.0.0.1", 9090)
                        onUpdateEndpoint(
                            endpoint.copy(
                                externalCtrlHost = h,
                                externalCtrlPort = p,
                                externalCtrlAddress = trimmed
                            )
                        )
                    }
                    editingDialogType = null
                }
            )
        }

        InboundDialogType.EXTERNAL_CTRL_SECRET -> {
            SingleTextEditorDialog(
                strings = strings,
                title = strings.secretTitle,
                label = strings.secretTitle,
                initialValue = endpoint.externalCtrlSecret.orEmpty(),
                placeholder = "Secret",
                allowEmpty = true,
                onDismiss = { editingDialogType = null },
                onConfirm = { value ->
                    val secretVal = value.trim().ifEmpty { null }
                    onUpdateEndpoint(endpoint.copy(externalCtrlSecret = secretVal))
                    editingDialogType = null
                }
            )
        }

        null -> Unit
    }
}

private enum class InboundDialogType {
    SYSTEM_PROXY_LISTEN,
    SYSTEM_PROXY_EXCLUDES,
    TUN_DEVICE_ADDRESS,
    DNS_LISTEN,
    HTTP_SOCKS_LISTEN,
    HTTP_SOCKS_USERS,
    EXTERNAL_CTRL_LISTEN,
    EXTERNAL_CTRL_SECRET
}

@Composable
private fun ProfilesSettingsView(
    strings: SettingsStrings,
    settings: FullAppSettings,
    onUpdateSettings: (FullAppSettings) -> Unit
) {
    var showRetryDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        SettingsSectionGroup(title = strings.updaterSection) {
            SettingToggleItem(
                title = strings.downloadWithProxyTitle,
                subtitle = strings.downloadWithProxySub,
                checked = settings.profileDownloadWithProxy,
                onCheckedChange = { onUpdateSettings(settings.copy(profileDownloadWithProxy = it)) }
            )
            SettingToggleItem(
                title = strings.notifySuccessTitle,
                subtitle = strings.notifySuccessSub,
                checked = settings.profileNotifyOnSuccess,
                onCheckedChange = { onUpdateSettings(settings.copy(profileNotifyOnSuccess = it)) }
            )
            SettingToggleItem(
                title = strings.notifyFailureTitle,
                subtitle = strings.notifyFailureSub,
                checked = settings.profileNotifyOnFailure,
                onCheckedChange = { onUpdateSettings(settings.copy(profileNotifyOnFailure = it)) }
            )
            SettingActionItem(
                title = strings.maxRetryTitle,
                subtitle = if (settings.profileMaxRetryCount <= 0) {
                    strings.maxRetryZeroSub
                } else {
                    strings.maxRetryCountSub(settings.profileMaxRetryCount)
                },
                onClick = { showRetryDialog = true }
            )
        }
    }

    if (showRetryDialog) {
        SingleTextEditorDialog(
            strings = strings,
            title = strings.maxRetryTitle,
            label = strings.maxRetryTitle,
            initialValue = settings.profileMaxRetryCount.toString(),
            placeholder = "3",
            onDismiss = { showRetryDialog = false },
            onConfirm = { value ->
                val count = value.trim().toIntOrNull()?.coerceIn(0, 10)
                if (count != null) {
                    onUpdateSettings(settings.copy(profileMaxRetryCount = count))
                }
                showRetryDialog = false
            }
        )
    }
}

@Composable
private fun NetworkSettingsView(
    strings: SettingsStrings,
    endpoint: RuntimeEndpointConfig,
    onUpdateEndpoint: (RuntimeEndpointConfig) -> Unit,
    settings: FullAppSettings,
    onUpdateSettings: (FullAppSettings) -> Unit
) {
    var activeDialog by remember { mutableStateOf<NetworkDialogType?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        SettingsSectionGroup(title = strings.outboundSection) {
            SettingToggleItem(
                title = strings.ipv6Title,
                subtitle = strings.ipv6Sub,
                checked = settings.outboundIpv6,
                onCheckedChange = { onUpdateSettings(settings.copy(outboundIpv6 = it)) }
            )
        }

        SettingsSectionGroup(title = strings.resolverSection) {
            SettingActionItem(
                title = strings.primaryNsTitle,
                subtitle = if (settings.primaryNameServers.isEmpty()) {
                    strings.primaryNsNoneSub
                } else {
                    strings.primaryNsCountSub(settings.primaryNameServers.size)
                },
                onClick = { activeDialog = NetworkDialogType.PRIMARY_NS }
            )
            SettingActionItem(
                title = strings.fallbackNsTitle,
                subtitle = if (settings.fallbackNameServers.isEmpty()) {
                    strings.fallbackNsNoneSub
                } else {
                    strings.fallbackNsCountSub(settings.fallbackNameServers.size)
                },
                onClick = { activeDialog = NetworkDialogType.FALLBACK_NS }
            )
            SettingActionItem(
                title = strings.bootstrapNsTitle,
                subtitle = if (settings.bootstrapNameServers.isEmpty()) {
                    strings.bootstrapNsNoneSub
                } else {
                    strings.bootstrapNsCountSub(settings.bootstrapNameServers.size)
                },
                onClick = { activeDialog = NetworkDialogType.BOOTSTRAP_NS }
            )
            SettingToggleItem(
                title = strings.fallbackGeoIpTitle,
                subtitle = if (settings.fallbackGeoIp) {
                    strings.fallbackGeoIpOnSub
                } else {
                    strings.fallbackGeoIpOffSub
                },
                checked = settings.fallbackGeoIp,
                onCheckedChange = { onUpdateSettings(settings.copy(fallbackGeoIp = it)) }
            )
            SettingActionItem(
                title = strings.fallbackGeoIpCodeTitle,
                subtitle = strings.fallbackGeoIpCodeSub(settings.fallbackGeoIpCode),
                enabled = settings.fallbackGeoIp,
                onClick = { activeDialog = NetworkDialogType.FALLBACK_GEOIP_CODE }
            )
            SettingActionItem(
                title = strings.fallbackIpCidrTitle,
                subtitle = if (settings.fallbackIpCidr.isEmpty()) {
                    strings.fallbackIpCidrNoneSub
                } else {
                    strings.fallbackIpCidrCountSub(settings.fallbackIpCidr.size)
                },
                onClick = { activeDialog = NetworkDialogType.FALLBACK_IPCIDR }
            )
            SettingActionItem(
                title = strings.fallbackHostsTitle,
                subtitle = if (settings.fallbackHosts.isEmpty()) {
                    strings.fallbackHostsNoneSub
                } else {
                    strings.fallbackHostsCountSub(settings.fallbackHosts.size)
                },
                onClick = { activeDialog = NetworkDialogType.FALLBACK_HOSTS }
            )
        }

        SettingsSectionGroup(title = strings.fakeIpSection) {
            SettingToggleItem(
                title = strings.enabledTitle,
                subtitle = strings.fakeIpEnabledSub,
                checked = endpoint.dnsFakeIp,
                onCheckedChange = { onUpdateEndpoint(endpoint.copy(dnsFakeIp = it)) }
            )
            SettingActionItem(
                title = strings.fakeIpRangeTitle,
                subtitle = strings.fakeIpRangeSub(settings.fakeIpRange),
                onClick = { activeDialog = NetworkDialogType.FAKE_IP_RANGE }
            )
            SettingActionItem(
                title = strings.fakeIpFilterTitle,
                subtitle = strings.fakeIpFilterSub(settings.fakeIpFilter.size),
                onClick = { activeDialog = NetworkDialogType.FAKE_IP_FILTER }
            )
        }

        SettingsSectionGroup(title = strings.hostsSection) {
            SettingActionItem(
                title = strings.hostsMappingTitle,
                subtitle = if (settings.staticHosts.isEmpty()) {
                    strings.hostsNoneSub
                } else {
                    strings.hostsCountSub(settings.staticHosts.size)
                },
                onClick = { activeDialog = NetworkDialogType.STATIC_HOSTS }
            )
        }

        SettingsSectionGroup(title = strings.interfaceSection) {
            SettingActionItem(
                title = strings.staticInterfaceTitle,
                subtitle = if (settings.autoDetectInterface || settings.staticInterfaceName.isBlank()) {
                    strings.staticInterfaceDefaultSub
                } else {
                    strings.staticInterfaceBoundSub(settings.staticInterfaceName)
                },
                enabled = !settings.autoDetectInterface,
                onClick = { activeDialog = NetworkDialogType.STATIC_INTERFACE }
            )
            SettingToggleItem(
                title = strings.autoDetectInterfaceTitle,
                subtitle = strings.autoDetectInterfaceSub,
                checked = settings.autoDetectInterface,
                onCheckedChange = { onUpdateSettings(settings.copy(autoDetectInterface = it)) }
            )
        }
    }

    when (activeDialog) {
        NetworkDialogType.PRIMARY_NS -> {
            StringListEditorDialog(
                strings = strings,
                title = strings.primaryNsTitle,
                itemPlaceholder = "223.5.5.5",
                initialItems = settings.primaryNameServers,
                onDismiss = { activeDialog = null },
                onConfirm = { newList ->
                    onUpdateSettings(settings.copy(primaryNameServers = newList))
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.FALLBACK_NS -> {
            StringListEditorDialog(
                strings = strings,
                title = strings.fallbackNsTitle,
                itemPlaceholder = "https://1.1.1.1/dns-query",
                initialItems = settings.fallbackNameServers,
                onDismiss = { activeDialog = null },
                onConfirm = { newList ->
                    onUpdateSettings(settings.copy(fallbackNameServers = newList))
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.BOOTSTRAP_NS -> {
            StringListEditorDialog(
                strings = strings,
                title = strings.bootstrapNsTitle,
                itemPlaceholder = "223.5.5.5",
                initialItems = settings.bootstrapNameServers,
                onDismiss = { activeDialog = null },
                onConfirm = { newList ->
                    onUpdateSettings(settings.copy(bootstrapNameServers = newList))
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.FALLBACK_GEOIP_CODE -> {
            SingleTextEditorDialog(
                strings = strings,
                title = strings.fallbackGeoIpCodeTitle,
                label = strings.fallbackGeoIpCodeTitle,
                initialValue = settings.fallbackGeoIpCode,
                placeholder = "cn",
                onDismiss = { activeDialog = null },
                onConfirm = { code ->
                    if (code.isNotBlank()) {
                        onUpdateSettings(settings.copy(fallbackGeoIpCode = code.trim().lowercase()))
                    }
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.FALLBACK_IPCIDR -> {
            StringListEditorDialog(
                strings = strings,
                title = strings.fallbackIpCidrTitle,
                itemPlaceholder = "240.0.0.0/4",
                initialItems = settings.fallbackIpCidr,
                onDismiss = { activeDialog = null },
                onConfirm = { newList ->
                    onUpdateSettings(settings.copy(fallbackIpCidr = newList))
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.FALLBACK_HOSTS -> {
            StringListEditorDialog(
                strings = strings,
                title = strings.fallbackHostsTitle,
                itemPlaceholder = "*.example.com=1.2.3.4",
                initialItems = settings.fallbackHosts,
                onDismiss = { activeDialog = null },
                onConfirm = { newList ->
                    onUpdateSettings(settings.copy(fallbackHosts = newList))
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.FAKE_IP_RANGE -> {
            SingleTextEditorDialog(
                strings = strings,
                title = strings.fakeIpRangeTitle,
                label = strings.fakeIpRangeTitle,
                initialValue = settings.fakeIpRange,
                placeholder = "198.18.0.0/16",
                onDismiss = { activeDialog = null },
                onConfirm = { range ->
                    if (range.isNotBlank()) {
                        onUpdateSettings(settings.copy(fakeIpRange = range.trim()))
                    }
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.FAKE_IP_FILTER -> {
            StringListEditorDialog(
                strings = strings,
                title = strings.fakeIpFilterTitle,
                itemPlaceholder = "*.lan",
                initialItems = settings.fakeIpFilter,
                onDismiss = { activeDialog = null },
                onConfirm = { newList ->
                    onUpdateSettings(settings.copy(fakeIpFilter = newList))
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.STATIC_HOSTS -> {
            StringListEditorDialog(
                strings = strings,
                title = strings.hostsMappingTitle,
                itemPlaceholder = "nas.local=192.168.1.10",
                initialItems = settings.staticHosts,
                onDismiss = { activeDialog = null },
                onConfirm = { newList ->
                    onUpdateSettings(settings.copy(staticHosts = newList))
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.STATIC_INTERFACE -> {
            SingleTextEditorDialog(
                strings = strings,
                title = strings.staticInterfaceTitle,
                label = strings.staticInterfaceTitle,
                initialValue = settings.staticInterfaceName,
                placeholder = "eth0",
                allowEmpty = true,
                onDismiss = { activeDialog = null },
                onConfirm = { iface ->
                    onUpdateSettings(settings.copy(staticInterfaceName = iface.trim()))
                    activeDialog = null
                }
            )
        }

        null -> Unit
    }
}

private enum class NetworkDialogType {
    PRIMARY_NS,
    FALLBACK_NS,
    BOOTSTRAP_NS,
    FALLBACK_GEOIP_CODE,
    FALLBACK_IPCIDR,
    FALLBACK_HOSTS,
    FAKE_IP_RANGE,
    FAKE_IP_FILTER,
    STATIC_HOSTS,
    STATIC_INTERFACE
}

@Composable
private fun HelpSettingsView(
    strings: SettingsStrings,
    appVersion: String,
    githubRepoUrl: String,
    onCreateBugReport: ((encrypt: Boolean, onDone: (success: Boolean, outputPathOrMsg: String) -> Unit) -> Unit)?,
    onCheckUpdate: ((onResult: (hasUpdate: Boolean, latestVersion: String, releaseNotes: String) -> Unit) -> Unit)?,
    onOpenDataDirectory: (() -> Unit)?
) {
    var showBugReportDialog by remember { mutableStateOf(false) }
    var bugReportWorking by remember { mutableStateOf(false) }
    var bugReportResultMsg by remember { mutableStateOf<String?>(null) }

    var showUpdateDialog by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateHasNew by remember { mutableStateOf(false) }
    var updateLatestVersion by remember { mutableStateOf(appVersion) }
    var updateReleaseNotes by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        SettingsSectionGroup(title = strings.toolsSection) {
            SettingActionItem(
                title = strings.bugReportTitle,
                subtitle = strings.bugReportSub,
                onClick = {
                    bugReportResultMsg = null
                    showBugReportDialog = true
                }
            )
            SettingActionItem(
                title = strings.dataDirTitle,
                subtitle = strings.dataDirSub,
                onClick = { onOpenDataDirectory?.invoke() }
            )
        }

        SettingsSectionGroup(title = strings.updatesSection) {
            SettingActionItem(
                title = strings.checkUpdateTitle,
                subtitle = strings.checkUpdateSub(appVersion),
                trailingBadge = appVersion,
                onClick = {
                    showUpdateDialog = true
                    if (onCheckUpdate == null) {
                        checkingUpdate = false
                        updateHasNew = false
                        updateLatestVersion = appVersion
                        updateReleaseNotes = strings.noUpdateDefaultNotes
                    } else {
                        checkingUpdate = true
                        onCheckUpdate { hasUpdate, latestVer, notes ->
                            checkingUpdate = false
                            updateHasNew = hasUpdate
                            updateLatestVersion = latestVer
                            updateReleaseNotes = notes
                        }
                    }
                }
            )
        }

        SettingsSectionGroup(title = strings.communitySection) {
            SettingActionItem(
                title = strings.repoTitle,
                subtitle = strings.repoSub(githubRepoUrl),
                onClick = { openExternalWebUi(githubRepoUrl) }
            )
            SettingActionItem(
                title = strings.issuesTitle,
                subtitle = strings.issuesSub,
                onClick = { openExternalWebUi("${githubRepoUrl.trimEnd('/')}/issues") }
            )
            SettingActionItem(
                title = strings.docsTitle,
                subtitle = strings.docsSub,
                onClick = { openExternalWebUi("https://wiki.metacubex.one") }
            )
        }
    }

    if (showBugReportDialog) {
        val dialogBg = settingsColor(SettingsLightSubtleCardBg, SettingsDarkPalette.CardSurface)
        val accentColor = settingsColor(SettingsLightPrimaryBlue, SettingsDarkPalette.AccentLink)
        val btnBg = settingsColor(SettingsLightAccentBlue, SettingsDarkPalette.ActiveBlue)
        val resultBg = settingsColor(Color.White, SettingsDarkPalette.CardSurfaceAlt)
        val textPrimary = settingsColor(SettingsLightTitleText, SettingsDarkPalette.TextPrimary)

        AlertDialog(
            onDismissRequest = { if (!bugReportWorking) showBugReportDialog = false },
            shape = RoundedCornerShape(18.dp),
            containerColor = dialogBg,
            title = {
                Text(
                    text = strings.bugReportTitle,
                    color = accentColor,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        enabled = !bugReportWorking,
                        onClick = {
                            if (onCreateBugReport == null) {
                                bugReportResultMsg = strings.defaultEncryptedBugReportMsg
                            } else {
                                bugReportWorking = true
                                onCreateBugReport(true) { _, msg ->
                                    bugReportWorking = false
                                    bugReportResultMsg = msg
                                }
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = btnBg,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = strings.createBugReportBtn,
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    TextButton(
                        enabled = !bugReportWorking,
                        onClick = {
                            if (onCreateBugReport == null) {
                                bugReportResultMsg = strings.defaultPlainBugReportMsg
                            } else {
                                bugReportWorking = true
                                onCreateBugReport(false) { _, msg ->
                                    bugReportWorking = false
                                    bugReportResultMsg = msg
                                }
                            }
                        }
                    ) {
                        Text(
                            text = strings.createPlainBugReportBtn,
                            color = accentColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (!bugReportResultMsg.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = resultBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = bugReportResultMsg!!,
                                color = textPrimary,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !bugReportWorking,
                    onClick = { showBugReportDialog = false }
                ) {
                    Text(strings.closeBtn, color = accentColor)
                }
            }
        )
    }

    if (showUpdateDialog) {
        val dialogBg = settingsColor(Color.White, SettingsDarkPalette.CardSurface)
        val accentColor = settingsColor(SettingsLightPrimaryBlue, SettingsDarkPalette.AccentLink)
        val textPrimary = settingsColor(SettingsLightTitleText, SettingsDarkPalette.TextPrimary)
        val textSecondary = settingsColor(SettingsLightBodyText, SettingsDarkPalette.TextSecondary)
        val textMuted = settingsColor(SettingsLightMutedText, SettingsDarkPalette.TextMuted)

        AlertDialog(
            onDismissRequest = { if (!checkingUpdate) showUpdateDialog = false },
            shape = RoundedCornerShape(18.dp),
            containerColor = dialogBg,
            title = {
                Text(
                    text = strings.checkUpdateTitle,
                    color = accentColor,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
            },
            text = {
                if (checkingUpdate) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = accentColor,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = strings.checkingUpdateMsg,
                            color = textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (updateHasNew) {
                                strings.foundNewVersionMsg(updateLatestVersion, appVersion)
                            } else {
                                strings.currentVersionMsg(appVersion)
                            },
                            color = textPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = updateReleaseNotes.ifBlank { strings.noUpdateDefaultNotes },
                            color = textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                if (!checkingUpdate && updateHasNew) {
                    TextButton(
                        onClick = {
                            openExternalWebUi("${githubRepoUrl.trimEnd('/')}/releases/latest")
                            showUpdateDialog = false
                        }
                    ) {
                        Text(
                            text = strings.openReleasesBtn,
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else if (!checkingUpdate) {
                    TextButton(onClick = { showUpdateDialog = false }) {
                        Text(
                            text = strings.confirmBtn,
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            dismissButton = {
                if (!checkingUpdate && updateHasNew) {
                    TextButton(onClick = { showUpdateDialog = false }) {
                        Text(strings.laterBtn, color = textMuted)
                    }
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val sectionTitleColor = settingsColor(SettingsLightPrimaryBlue, SettingsDarkPalette.AccentLink)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            color = sectionTitleColor,
            style = MaterialTheme.typography.labelMedium,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content
        )
    }
}

@Composable
private fun SettingActionItem(
    title: String,
    subtitle: String,
    trailingBadge: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val titleColor = settingsColor(SettingsLightTitleText, SettingsDarkPalette.TextPrimary)
    val subtitleColor = settingsColor(SettingsLightBodyText, SettingsDarkPalette.TextSecondary)
    val badgeBg = settingsColor(SettingsLightSelectedContainer, SettingsDarkPalette.SelectedContainer)
    val badgeText = settingsColor(SettingsLightPrimaryBlue, SettingsDarkPalette.AccentSky)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.48f)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = titleColor,
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = subtitleColor,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!trailingBadge.isNullOrBlank()) {
            Spacer(Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = badgeBg
            ) {
                Text(
                    text = trailingBadge,
                    color = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingToggleItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val titleColor = settingsColor(SettingsLightTitleText, SettingsDarkPalette.TextPrimary)
    val subtitleColor = settingsColor(SettingsLightBodyText, SettingsDarkPalette.TextSecondary)
    val checkedTrack = settingsColor(SettingsLightAccentBlue, SettingsDarkPalette.ActiveBlue)
    val uncheckedThumb = settingsColor(Color(0xFF475569), Color(0xFF94A3B8))
    val uncheckedTrack = settingsColor(Color(0xFFE2E8F0), Color(0xFF282B35))
    val uncheckedBorder = settingsColor(Color(0xFF64748B), Color(0xFF475569))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.48f)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = titleColor,
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = subtitleColor,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = checkedTrack,
                uncheckedThumbColor = uncheckedThumb,
                uncheckedTrackColor = uncheckedTrack,
                uncheckedBorderColor = uncheckedBorder
            )
        )
    }
}

@Composable
private fun SingleTextEditorDialog(
    strings: SettingsStrings,
    title: String,
    label: String,
    initialValue: String,
    placeholder: String,
    allowEmpty: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var input by remember { mutableStateOf(initialValue) }
    val dialogBg = settingsColor(Color.White, SettingsDarkPalette.CardSurface)
    val accentColor = settingsColor(SettingsLightPrimaryBlue, SettingsDarkPalette.AccentLink)
    val textPrimary = settingsColor(SettingsLightTitleText, SettingsDarkPalette.TextPrimary)
    val textSecondary = settingsColor(SettingsLightBodyText, SettingsDarkPalette.TextSecondary)
    val borderColor = settingsColor(Color(0xFFCBD5E1), SettingsDarkPalette.BorderMuted)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(18.dp),
        containerColor = dialogBg,
        title = {
            Text(
                text = title,
                color = accentColor,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
        },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text(label, fontSize = 12.sp) },
                placeholder = { Text(placeholder, fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = settingsColor(Color.Transparent, SettingsDarkPalette.CardSurfaceAlt),
                    unfocusedContainerColor = settingsColor(Color.Transparent, SettingsDarkPalette.CardSurfaceAlt),
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary,
                    focusedLabelColor = accentColor,
                    unfocusedLabelColor = textSecondary,
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = borderColor,
                    cursorColor = accentColor
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                enabled = allowEmpty || input.isNotBlank(),
                onClick = { onConfirm(input) }
            ) {
                Text(
                    text = strings.confirmBtn,
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelBtn, color = accentColor)
            }
        }
    )
}

@Composable
private fun StringListEditorDialog(
    strings: SettingsStrings,
    title: String,
    itemPlaceholder: String,
    initialItems: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    val items = remember { mutableStateListOf<String>().apply { addAll(initialItems) } }
    var newEntry by remember { mutableStateOf("") }

    val dialogBg = settingsColor(Color.White, SettingsDarkPalette.CardSurface)
    val itemBg = settingsColor(SettingsLightSubtleCardBg, SettingsDarkPalette.CardSurfaceAlt)
    val accentColor = settingsColor(SettingsLightPrimaryBlue, SettingsDarkPalette.AccentLink)
    val textPrimary = settingsColor(SettingsLightTitleText, SettingsDarkPalette.TextPrimary)
    val textSecondary = settingsColor(SettingsLightBodyText, SettingsDarkPalette.TextSecondary)
    val textMuted = settingsColor(SettingsLightMutedText, SettingsDarkPalette.TextMuted)
    val borderColor = settingsColor(Color(0xFFCBD5E1), SettingsDarkPalette.BorderMuted)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(18.dp),
        containerColor = dialogBg,
        title = {
            Text(
                text = title,
                color = accentColor,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newEntry,
                        onValueChange = { newEntry = it },
                        placeholder = { Text(itemPlaceholder, fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = settingsColor(
                                Color.Transparent,
                                SettingsDarkPalette.CardSurfaceAlt
                            ),
                            unfocusedContainerColor = settingsColor(
                                Color.Transparent,
                                SettingsDarkPalette.CardSurfaceAlt
                            ),
                            focusedTextColor = textPrimary,
                            unfocusedTextColor = textPrimary,
                            focusedLabelColor = accentColor,
                            unfocusedLabelColor = textSecondary,
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = borderColor,
                            cursorColor = accentColor
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = {
                            val trimmed = newEntry.trim()
                            if (trimmed.isNotEmpty() && !items.contains(trimmed)) {
                                items.add(trimmed)
                                newEntry = ""
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = itemBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = strings.addBtn,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.addBtn,
                                color = accentColor,
                                style = MaterialTheme.typography.labelMedium,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                items.forEachIndexed { index, item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = itemBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item,
                                color = textPrimary,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { items.removeAt(index) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(items.toList()) }) {
                Text(
                    text = strings.confirmBtn,
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelBtn, color = accentColor)
            }
        }
    )
}

@Composable
private fun ProxyUsersEditorDialog(
    strings: SettingsStrings,
    initialUsers: List<ProxyAuthUser>,
    onDismiss: () -> Unit,
    onConfirm: (List<ProxyAuthUser>) -> Unit
) {
    val users = remember { mutableStateListOf<ProxyAuthUser>().apply { addAll(initialUsers) } }
    var addingNew by remember { mutableStateOf(false) }
    var draftUsername by remember { mutableStateOf("") }
    var draftPassword by remember { mutableStateOf("") }

    val dialogBg = settingsColor(Color.White, SettingsDarkPalette.CardSurface)
    val itemBg = settingsColor(SettingsLightSubtleCardBg, SettingsDarkPalette.CardSurfaceAlt)
    val accentColor = settingsColor(SettingsLightPrimaryBlue, SettingsDarkPalette.AccentLink)
    val textPrimary = settingsColor(SettingsLightTitleText, SettingsDarkPalette.TextPrimary)
    val textMuted = settingsColor(SettingsLightMutedText, SettingsDarkPalette.TextMuted)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(18.dp),
        containerColor = dialogBg,
        title = {
            Text(
                text = strings.authUsersTitle,
                color = accentColor,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 300.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { addingNew = !addingNew },
                    shape = RoundedCornerShape(10.dp),
                    color = itemBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = strings.addBtn,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = strings.addBtn,
                            color = accentColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (addingNew) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = settingsColor(SettingsLightBg, SettingsDarkPalette.BgCanvas),
                        border = BorderStroke(
                            1.dp,
                            settingsColor(SettingsLightSelectedContainer, SettingsDarkPalette.BorderMuted)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = draftUsername,
                                onValueChange = { draftUsername = it },
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draftPassword,
                                onValueChange = { draftPassword = it },
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    enabled = draftUsername.isNotBlank() && draftPassword.isNotBlank(),
                                    onClick = {
                                        users.add(ProxyAuthUser(draftUsername.trim(), draftPassword))
                                        draftUsername = ""
                                        draftPassword = ""
                                        addingNew = false
                                    }
                                ) {
                                    Text(strings.confirmBtn, color = accentColor)
                                }
                            }
                        }
                    }
                }

                users.forEachIndexed { index, user ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = itemBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.username,
                                    color = textPrimary,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "*".repeat(user.password.length.coerceAtLeast(4)),
                                    color = textMuted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            IconButton(
                                onClick = { users.removeAt(index) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(users.toList()) }) {
                Text(
                    text = strings.confirmBtn,
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelBtn, color = accentColor)
            }
        }
    )
}