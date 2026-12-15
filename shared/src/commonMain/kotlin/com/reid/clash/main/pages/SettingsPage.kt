package com.reid.clash.main.pages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.awt.Desktop
import java.net.URI

// 统一设计色板（与 OverviewPage 保持一致）
private val SettingsBgColor = Color(0xFFF8FAFC)
private val SettingsPrimaryBlue = Color(0xFF28558D)
private val SettingsAccentBlue = Color(0xFF1F5493)
private val SettingsSelectedContainer = Color(0xFFD8E5FA)
private val SettingsSubtleCardBg = Color(0xFFEEF1FA)
private val SettingsTitleText = Color(0xFF1E293B)
private val SettingsBodyText = Color(0xFF475569)
private val SettingsMutedText = Color(0xFF64748B)
private val SettingsBorderBlue = Color(0xFF28558D)

/**
 * 权限运行模式
 */
enum class PrivilegeRunMode(val label: String) {
    BASIC("普通用户模式"),
    RUN_AS("在 RunAs 中运行。")
}

/**
 * 界面主题模式
 */
enum class AppThemeMode(val displayName: String, val subtitle: String) {
    FOLLOW_SYSTEM("跟随系统", "界面主题模式跟随系统设置。"),
    LIGHT("浅色", "始终使用浅色界面主题。"),
    DARK("深色", "始终使用深色界面主题。")
}

/**
 * HTTP / Socks5 代理认证用户
 */
data class ProxyAuthUser(
    val username: String,
    val password: String
)

/**
 * 扩展 Settings 所需的全量业务设置状态（不破坏 OverviewPage 中 RuntimeEndpointConfig 的原有字段）
 */
data class FullAppSettings(
    // 1. 特权模式
    val privilegeMode: PrivilegeRunMode = PrivilegeRunMode.RUN_AS,
    val runAsInstalled: Boolean = true,

    // 2. App 设置
    val autoStart: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.FOLLOW_SYSTEM,

    // 3. 入站补充字段（核心端口/开关同步存放在 RuntimeEndpointConfig 中）
    val systemProxyExcludes: List<String> = listOf("localhost", "127.0.0.1/8"),
    val tunBoost: Boolean = true,
    val proxyUsers: List<ProxyAuthUser> = emptyList(),

    // 4. 配置 (Profiles - 对应截图 Updater 分区)
    val profileDownloadWithProxy: Boolean = true,
    val profileNotifyOnSuccess: Boolean = true,
    val profileNotifyOnFailure: Boolean = true,
    val profileMaxRetryCount: Int = 3,

    // 5. 网络 (Network - 对应截图 Outbound / Resolver / Fake IP / Hosts / Interface 分区)
    val outboundIpv6: Boolean = true,
    val primaryNameServers: List<String> = listOf("223.5.5.5", "119.29.29.29", "https://dns.alidns.com/dns-query", "https://doh.pub/dns-query"),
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

/**
 * 核心桥梁函数：将 RuntimeEndpointConfig 实时转换为 OverviewPage 右侧 5 张卡片的展示模型
 */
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

private fun openSystemBrowser(url: String) {
    try {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            Desktop.getDesktop().browse(URI(url))
        }
    } catch (_: Exception) {
    }
}

private enum class SettingsCategory(
    val title: String,
    val icon: ImageVector
) {
    PrivilegedMode("特权模式", Icons.Outlined.Tag),
    App("App", Icons.Outlined.DashboardCustomize),
    Inbound("入站", Icons.AutoMirrored.Outlined.Login),
    Profiles("配置", Icons.Outlined.TableChart),
    Network("网络", Icons.Outlined.Language),
    Help("帮助", Icons.Outlined.HelpOutline)
}

@Composable
fun SettingsPage(
    endpointConfig: RuntimeEndpointConfig = RuntimeEndpointConfig(),
    onSaveEndpointConfig: ((RuntimeEndpointConfig) -> Unit)? = null,
    fullSettings: FullAppSettings = FullAppSettings(),
    onFullSettingsChange: ((FullAppSettings) -> Unit)? = null,
    // 与底层服务及外部动作联动的预留回调接口
    onPrivilegedModeSwitch: ((targetMode: PrivilegeRunMode, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)? = null,
    onRunAsManageAction: ((install: Boolean, onDone: (success: Boolean, installed: Boolean) -> Unit) -> Unit)? = null,
    onAutoStartChange: ((enabled: Boolean, onDone: (success: Boolean) -> Unit) -> Unit)? = null,
    onThemeModeChange: ((mode: AppThemeMode) -> Unit)? = null,
    onCreateBugReport: ((encrypt: Boolean, onDone: (success: Boolean, outputPathOrMsg: String) -> Unit) -> Unit)? = null,
    onCheckUpdate: ((onResult: (hasUpdate: Boolean, latestVersion: String, releaseNotes: String) -> Unit) -> Unit)? = null,
    onOpenDataDirectory: (() -> Unit)? = null,
    appVersion: String = "v1.0.0",
    githubRepoUrl: String = "https://github.com/MetaCubeX/mihomo"
) {
    var selectedCategory by rememberSaveable { mutableStateOf(SettingsCategory.PrivilegedMode) }

    var currentEndpoint by remember(endpointConfig) { mutableStateOf(endpointConfig) }
    var currentSettings by remember(fullSettings) { mutableStateOf(fullSettings) }

    val updateEndpoint: (RuntimeEndpointConfig) -> Unit = { updated ->
        currentEndpoint = updated
        onSaveEndpointConfig?.invoke(updated)
    }

    val updateSettings: (FullAppSettings) -> Unit = { updated ->
        currentSettings = updated
        onFullSettingsChange?.invoke(updated)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsBgColor)
    ) {
        val isWide = maxWidth >= 680.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                SettingsSidebar(
                    selectedCategory = selectedCategory,
                    privilegeSubtitle = currentSettings.privilegeMode.label,
                    onSelectCategory = { selectedCategory = it },
                    modifier = Modifier
                        .width(260.dp)
                        .fillMaxHeight()
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    SettingsDetailContent(
                        category = selectedCategory,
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SettingsSidebar(
                    selectedCategory = selectedCategory,
                    privilegeSubtitle = currentSettings.privilegeMode.label,
                    onSelectCategory = { selectedCategory = it },
                    modifier = Modifier.fillMaxWidth()
                )
                Box(modifier = Modifier.weight(1f)) {
                    SettingsDetailContent(
                        category = selectedCategory,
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

@Composable
private fun SettingsSidebar(
    selectedCategory: SettingsCategory,
    privilegeSubtitle: String,
    onSelectCategory: (SettingsCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SettingsCategory.entries.forEach { category ->
            val isSelected = selectedCategory == category
            val isPrivileged = category == SettingsCategory.PrivilegedMode

            if (isPrivileged) {
                Surface(
                    onClick = { onSelectCategory(category) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) SettingsSelectedContainer else Color.White,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) SettingsSelectedContainer else SettingsPrimaryBlue.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(
                            imageVector = category.icon,
                            contentDescription = category.title,
                            tint = if (isSelected) Color(0xFF1E293B) else SettingsPrimaryBlue,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = category.title,
                                color = if (isSelected) Color(0xFF1E293B) else SettingsPrimaryBlue,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = privilegeSubtitle,
                                color = if (isSelected) Color(0xFF334155) else SettingsPrimaryBlue.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            } else {
                Surface(
                    onClick = { onSelectCategory(category) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) SettingsSelectedContainer else Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(
                            imageVector = category.icon,
                            contentDescription = category.title,
                            tint = if (isSelected) Color(0xFF1E293B) else SettingsPrimaryBlue,
                            modifier = Modifier.size(21.dp)
                        )
                        Text(
                            text = category.title,
                            color = if (isSelected) Color(0xFF1E293B) else SettingsPrimaryBlue,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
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
            .padding(end = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        when (category) {
            SettingsCategory.PrivilegedMode -> {
                PrivilegedSettingsView(
                    settings = settings,
                    onUpdateSettings = onUpdateSettings,
                    onPrivilegedModeSwitch = onPrivilegedModeSwitch,
                    onRunAsManageAction = onRunAsManageAction
                )
            }

            SettingsCategory.App -> {
                AppSettingsView(
                    settings = settings,
                    onUpdateSettings = onUpdateSettings,
                    onAutoStartChange = onAutoStartChange,
                    onThemeModeChange = onThemeModeChange
                )
            }

            SettingsCategory.Inbound -> {
                InboundSettingsView(
                    endpoint = endpoint,
                    onUpdateEndpoint = onUpdateEndpoint,
                    settings = settings,
                    onUpdateSettings = onUpdateSettings
                )
            }

            SettingsCategory.Profiles -> {
                ProfilesSettingsView(
                    settings = settings,
                    onUpdateSettings = onUpdateSettings
                )
            }

            SettingsCategory.Network -> {
                NetworkSettingsView(
                    endpoint = endpoint,
                    onUpdateEndpoint = onUpdateEndpoint,
                    settings = settings,
                    onUpdateSettings = onUpdateSettings
                )
            }

            SettingsCategory.Help -> {
                HelpSettingsView(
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

// ============================================================================
// 1. 特权模式子页面 (Privileged)
// ============================================================================

@Composable
private fun PrivilegedSettingsView(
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
            title = "基础模式 (Basic Mode)",
            subtitle = "以普通用户权限运行。",
            bullets = listOf(
                "开箱即用，无需提权服务。",
                "支持自动配置系统代理。",
                "支持手动配置 HTTP / Socks5 / Redirect 代理。",
                "进程规则支持受限。"
            ),
            isCurrentActive = isBasicActive,
            switchEnabled = !isBasicActive && !switching,
            onSwitchClick = { handleSwitchMode(PrivilegeRunMode.BASIC) }
        )

        PrivilegedModeCard(
            title = "RunAs 模式",
            subtitle = "在 RunAs 提权环境下运行。",
            bullets = listOf(
                "需要安装并启用 RunAs 服务。",
                "支持自动配置 TUN 虚拟网卡与系统代理。",
                "支持手动配置 HTTP / Socks5 / Redirect 代理。",
                "完整支持进程匹配与高级路由规则。"
            ),
            isCurrentActive = isRunAsActive,
            switchEnabled = !isRunAsActive && settings.runAsInstalled && !switching,
            showManageButton = true,
            onManageClick = { showManageDialog = true },
            onSwitchClick = { handleSwitchMode(PrivilegeRunMode.RUN_AS) }
        )
    }

    if (showManageDialog) {
        AlertDialog(
            onDismissRequest = { if (!managing) showManageDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = SettingsSubtleCardBg,
            title = {
                Text(
                    text = "RunAs 模式",
                    color = SettingsPrimaryBlue,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "RunAs 是内置的特权权限提升服务，用于接管 TUN 网卡与系统级网络路由。",
                        color = SettingsTitleText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "已安装：",
                            color = SettingsTitleText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (settings.runAsInstalled) "true" else "false",
                            color = SettingsPrimaryBlue,
                            style = MaterialTheme.typography.bodyMedium,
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
                                    val nextMode = if (!installed && settings.privilegeMode == PrivilegeRunMode.RUN_AS) {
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
                        text = if (settings.runAsInstalled) "卸载" else "安装",
                        color = SettingsPrimaryBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !managing,
                    onClick = { showManageDialog = false }
                ) {
                    Text("关闭", color = SettingsMutedText)
                }
            }
        )
    }
}

@Composable
private fun PrivilegedModeCard(
    title: String,
    subtitle: String,
    bullets: List<String>,
    isCurrentActive: Boolean,
    switchEnabled: Boolean,
    showManageButton: Boolean = false,
    onManageClick: (() -> Unit)? = null,
    onSwitchClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, SettingsBorderBlue),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = SettingsPrimaryBlue,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium
                )
                if (isCurrentActive) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SettingsSelectedContainer
                    ) {
                        Text(
                            text = "当前使用中",
                            color = SettingsPrimaryBlue,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = subtitle,
                color = SettingsTitleText,
                style = MaterialTheme.typography.bodyLarge
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                bullets.forEach { line ->
                    Text(
                        text = "- $line",
                        color = SettingsBodyText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showManageButton && onManageClick != null) {
                    TextButton(onClick = onManageClick) {
                        Text(
                            text = "管理",
                            color = SettingsPrimaryBlue,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                Button(
                    onClick = onSwitchClick,
                    enabled = switchEnabled,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SettingsAccentBlue,
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFFE2E8F0),
                        disabledContentColor = Color(0xFF94A3B8)
                    ),
                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "切换",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

// ============================================================================
// 2. App 设置子页面
// ============================================================================

@Composable
private fun AppSettingsView(
    settings: FullAppSettings,
    onUpdateSettings: (FullAppSettings) -> Unit,
    onAutoStartChange: ((enabled: Boolean, onDone: (success: Boolean) -> Unit) -> Unit)?,
    onThemeModeChange: ((mode: AppThemeMode) -> Unit)?
) {
    var autoStartLoading by remember { mutableStateOf(false) }
    var themeMenuExpanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        SettingsSectionGroup(title = "App") {
            SettingToggleItem(
                title = "开机自启",
                subtitle = if (settings.autoStart) "允许应用在系统启动时自动运行。" else "禁止应用在系统启动时自动运行。",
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

        SettingsSectionGroup(title = "界面 (UI)") {
            Box {
                SettingActionItem(
                    title = "界面模式",
                    subtitle = settings.themeMode.subtitle,
                    trailingBadge = settings.themeMode.displayName,
                    onClick = { themeMenuExpanded = true }
                )

                DropdownMenu(
                    expanded = themeMenuExpanded,
                    onDismissRequest = { themeMenuExpanded = false },
                    shape = RoundedCornerShape(14.dp),
                    containerColor = SettingsSubtleCardBg
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        val selected = settings.themeMode == mode
                        DropdownMenuItem(
                            modifier = Modifier
                                .width(220.dp)
                                .background(if (selected) SettingsAccentBlue else Color.Transparent),
                            text = {
                                Text(
                                    text = mode.displayName,
                                    color = if (selected) Color.White else SettingsTitleText,
                                    style = MaterialTheme.typography.bodyLarge,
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

// ============================================================================
// 3. 入站设置子页面 (Inbounds - 直接修改 RuntimeEndpointConfig 并同步 OverviewPage)
// ============================================================================

@Composable
private fun InboundSettingsView(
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

    Column(verticalArrangement = Arrangement.spacedBy(26.dp)) {
        // 1. System Proxy
        SettingsSectionGroup(title = "系统代理 (System Proxy)") {
            SettingActionItem(
                title = "监听地址",
                subtitle = "监听于 $displaySystemProxy。",
                onClick = { editingDialogType = InboundDialogType.SYSTEM_PROXY_LISTEN }
            )
            SettingActionItem(
                title = "排除列表",
                subtitle = "已排除 ${settings.systemProxyExcludes.size} 个主机地址。",
                onClick = { editingDialogType = InboundDialogType.SYSTEM_PROXY_EXCLUDES }
            )
        }

        // 2. TUN
        SettingsSectionGroup(title = "TUN 虚拟网卡") {
            SettingActionItem(
                title = "设备地址",
                subtitle = "将 ${endpoint.tunAddress} 设为 TUN 虚拟网卡网段。",
                onClick = { editingDialogType = InboundDialogType.TUN_DEVICE_ADDRESS }
            )
            SettingToggleItem(
                title = "自动路由",
                subtitle = "自动将 TUN 网卡作为默认网关插入系统路由表。",
                checked = endpoint.tunAutoRoute,
                onCheckedChange = { onUpdateEndpoint(endpoint.copy(tunAutoRoute = it)) }
            )
            SettingToggleItem(
                title = "DNS 劫持",
                subtitle = "通过 TUN 设备劫持所有 UDP/TCP DNS 查询请求。",
                checked = endpoint.tunDnsHijack,
                onCheckedChange = { onUpdateEndpoint(endpoint.copy(tunDnsHijack = it)) }
            )
            SettingToggleItem(
                title = "性能增强 (Boost)",
                subtitle = "允许增强 TUN 模式的 TCP 吞吐性能。",
                checked = settings.tunBoost,
                onCheckedChange = {
                    onUpdateSettings(settings.copy(tunBoost = it))
                    onUpdateEndpoint(endpoint.copy(tunStrictRoute = it))
                }
            )
        }

        // 3. DNS Server
        SettingsSectionGroup(title = "DNS 服务器") {
            SettingActionItem(
                title = "监听地址",
                subtitle = "监听于 $displayDnsListen。",
                onClick = { editingDialogType = InboundDialogType.DNS_LISTEN }
            )
            SettingToggleItem(
                title = "IPv6 过滤",
                subtitle = "过滤 DNS 响应中的 IPv6 地址。",
                checked = endpoint.dnsIpv6,
                onCheckedChange = { onUpdateEndpoint(endpoint.copy(dnsIpv6 = it)) }
            )
            SettingToggleItem(
                title = "使用 Hosts",
                subtitle = if (endpoint.dnsHosts) "优先响应 Hosts 文件中的域名映射。" else "不响应 Hosts 文件中的域名映射。",
                checked = endpoint.dnsHosts,
                onCheckedChange = { onUpdateEndpoint(endpoint.copy(dnsHosts = it)) }
            )
        }

        // 4. HTTP and Socks5
        SettingsSectionGroup(title = "HTTP 和 Socks5") {
            SettingActionItem(
                title = "监听地址",
                subtitle = "监听于 $displayHttpSocks。",
                onClick = { editingDialogType = InboundDialogType.HTTP_SOCKS_LISTEN }
            )
            SettingActionItem(
                title = "认证用户",
                subtitle = if (settings.proxyUsers.isEmpty()) "无需身份验证即可连接。" else "已配置 ${settings.proxyUsers.size} 个认证账号。",
                onClick = { editingDialogType = InboundDialogType.HTTP_SOCKS_USERS }
            )
        }

        // 5. External Controller
        SettingsSectionGroup(title = "外部控制器 (External Controller)") {
            SettingActionItem(
                title = "监听地址",
                subtitle = "监听于 $displayExternalCtrl。",
                onClick = { editingDialogType = InboundDialogType.EXTERNAL_CTRL_LISTEN }
            )
            SettingActionItem(
                title = "访问密钥 (Secret)",
                subtitle = if (endpoint.externalCtrlSecret.isNullOrBlank()) {
                    "允许任意客户端无密钥访问。"
                } else {
                    "已启用访问密钥保护 (${"•".repeat(endpoint.externalCtrlSecret.length.coerceAtMost(8))})。"
                },
                onClick = { editingDialogType = InboundDialogType.EXTERNAL_CTRL_SECRET }
            )
        }
    }

    when (editingDialogType) {
        InboundDialogType.SYSTEM_PROXY_LISTEN -> {
            SingleTextEditorDialog(
                title = "系统代理监听地址",
                label = "监听地址 (Host:Port)",
                initialValue = displaySystemProxy,
                placeholder = "例如 127.0.0.1:0 或 127.0.0.1:7890",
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
                title = "排除列表 (Excludes)",
                itemPlaceholder = "输入域名或 CIDR 网段 (如 *.local)",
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
                title = "TUN 设备地址",
                label = "虚拟网卡 CIDR 网段",
                initialValue = endpoint.tunAddress,
                placeholder = "例如 198.18.0.1/16",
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
                title = "DNS 服务器监听地址",
                label = "监听地址 (Host:Port)",
                initialValue = displayDnsListen,
                placeholder = "例如 127.0.0.1:1053",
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
                title = "HTTP 和 Socks5 监听地址",
                label = "监听地址 (Host:Port)",
                initialValue = displayHttpSocks,
                placeholder = "例如 127.0.0.1:7890",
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
                title = "外部控制器监听地址",
                label = "RESTful API 监听地址",
                initialValue = displayExternalCtrl,
                placeholder = "例如 127.0.0.1:9090",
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
                title = "外部控制器密钥 (Secret)",
                label = "访问密钥（留空表示不限制）",
                initialValue = endpoint.externalCtrlSecret.orEmpty(),
                placeholder = "输入自定义 API Secret",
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

// ============================================================================
// 4. 配置子页面 (Profiles - 对应截图 Updater 分区)
// ============================================================================

@Composable
private fun ProfilesSettingsView(
    settings: FullAppSettings,
    onUpdateSettings: (FullAppSettings) -> Unit
) {
    var showRetryDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(26.dp)) {
        SettingsSectionGroup(title = "更新器 (Updater)") {
            SettingToggleItem(
                title = "使用代理下载",
                subtitle = "更新订阅配置文件时通过当前代理链路下载。",
                checked = settings.profileDownloadWithProxy,
                onCheckedChange = { onUpdateSettings(settings.copy(profileDownloadWithProxy = it)) }
            )
            SettingToggleItem(
                title = "更新成功时通知",
                subtitle = "配置文件更新完成后发送系统通知。",
                checked = settings.profileNotifyOnSuccess,
                onCheckedChange = { onUpdateSettings(settings.copy(profileNotifyOnSuccess = it)) }
            )
            SettingToggleItem(
                title = "更新失败时通知",
                subtitle = "配置文件更新失败时发送系统通知。",
                checked = settings.profileNotifyOnFailure,
                onCheckedChange = { onUpdateSettings(settings.copy(profileNotifyOnFailure = it)) }
            )
            SettingActionItem(
                title = "最大重试次数",
                subtitle = if (settings.profileMaxRetryCount <= 0) {
                    "更新失败时不自动重试。"
                } else {
                    "配置更新失败时自动重试 ${settings.profileMaxRetryCount} 次。"
                },
                onClick = { showRetryDialog = true }
            )
        }
    }

    if (showRetryDialog) {
        SingleTextEditorDialog(
            title = "最大重试次数",
            label = "重试次数 (0 - 10)",
            initialValue = settings.profileMaxRetryCount.toString(),
            placeholder = "例如 3",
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

// ============================================================================
// 5. 网络子页面 (Network - 对应截图 Outbound / Resolver / Fake IP / Hosts / Interface)
// ============================================================================

@Composable
private fun NetworkSettingsView(
    endpoint: RuntimeEndpointConfig,
    onUpdateEndpoint: (RuntimeEndpointConfig) -> Unit,
    settings: FullAppSettings,
    onUpdateSettings: (FullAppSettings) -> Unit
) {
    var activeDialog by remember { mutableStateOf<NetworkDialogType?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(26.dp)) {
        // 1. Outbound
        SettingsSectionGroup(title = "出站 (Outbound)") {
            SettingToggleItem(
                title = "IPv6",
                subtitle = "允许建立连接时使用 IPv4/IPv6 双栈拨号。",
                checked = settings.outboundIpv6,
                onCheckedChange = { onUpdateSettings(settings.copy(outboundIpv6 = it)) }
            )
        }

        // 2. Resolver
        SettingsSectionGroup(title = "解析器 (Resolver)") {
            SettingActionItem(
                title = "主 DNS 服务器 (Primary NameServers)",
                subtitle = if (settings.primaryNameServers.isEmpty()) {
                    "未配置主 DNS 服务器。"
                } else {
                    "优先使用 ${settings.primaryNameServers.size} 个主解析服务器。"
                },
                onClick = { activeDialog = NetworkDialogType.PRIMARY_NS }
            )
            SettingActionItem(
                title = "备用 DNS 服务器 (Fallback NameServers)",
                subtitle = if (settings.fallbackNameServers.isEmpty()) {
                    "始终使用主解析服务器。"
                } else {
                    "已配置 ${settings.fallbackNameServers.size} 个备用解析服务器。"
                },
                onClick = { activeDialog = NetworkDialogType.FALLBACK_NS }
            )
            SettingActionItem(
                title = "引导 DNS 服务器 (Bootstrap NameServers)",
                subtitle = if (settings.bootstrapNameServers.isEmpty()) {
                    "未配置引导服务器。"
                } else {
                    "使用 ${settings.bootstrapNameServers.size} 个服务器解析 DoT/DoH 域名。"
                },
                onClick = { activeDialog = NetworkDialogType.BOOTSTRAP_NS }
            )
            SettingToggleItem(
                title = "Fallback GeoIP",
                subtitle = if (settings.fallbackGeoIp) {
                    "启用基于 GeoIP 匹配的备用 DNS 回退。"
                } else {
                    "不使用 GeoIP 匹配进行 DNS 回退。"
                },
                checked = settings.fallbackGeoIp,
                onCheckedChange = { onUpdateSettings(settings.copy(fallbackGeoIp = it)) }
            )
            SettingActionItem(
                title = "Fallback GeoIP 代码",
                subtitle = "使用 GeoIP 国家代码 ${settings.fallbackGeoIpCode} 作为回退判定。",
                enabled = settings.fallbackGeoIp,
                onClick = { activeDialog = NetworkDialogType.FALLBACK_GEOIP_CODE }
            )
            SettingActionItem(
                title = "Fallback IPCIDR",
                subtitle = if (settings.fallbackIpCidr.isEmpty()) {
                    "不使用子网 CIDR 匹配进行回退。"
                } else {
                    "已配置 ${settings.fallbackIpCidr.size} 个回退子网规则。"
                },
                onClick = { activeDialog = NetworkDialogType.FALLBACK_IPCIDR }
            )
            SettingActionItem(
                title = "Fallback Hosts",
                subtitle = if (settings.fallbackHosts.isEmpty()) {
                    "不使用主机名匹配进行回退。"
                } else {
                    "已配置 ${settings.fallbackHosts.size} 条回退主机映射。"
                },
                onClick = { activeDialog = NetworkDialogType.FALLBACK_HOSTS }
            )
        }

        // 3. Fake IP
        SettingsSectionGroup(title = "Fake IP") {
            SettingToggleItem(
                title = "启用 (Enabled)",
                subtitle = "返回 Fake-IP 以快速获取目标主机并降低 DNS 解析延迟。",
                checked = endpoint.dnsFakeIp,
                onCheckedChange = { onUpdateEndpoint(endpoint.copy(dnsFakeIp = it)) }
            )
            SettingActionItem(
                title = "IP 范围 (Range)",
                subtitle = "在 ${settings.fakeIpRange} 网段内分配 Fake-IP 地址。",
                onClick = { activeDialog = NetworkDialogType.FAKE_IP_RANGE }
            )
            SettingActionItem(
                title = "过滤列表 (Filter)",
                subtitle = "命中 ${settings.fakeIpFilter.size} 条规则时返回真实 IP 地址。",
                onClick = { activeDialog = NetworkDialogType.FAKE_IP_FILTER }
            )
        }

        // 4. Hosts
        SettingsSectionGroup(title = "Hosts") {
            SettingActionItem(
                title = "Hosts 映射",
                subtitle = if (settings.staticHosts.isEmpty()) {
                    "暂无静态域名地址映射。"
                } else {
                    "已配置 ${settings.staticHosts.size} 条静态地址映射。"
                },
                onClick = { activeDialog = NetworkDialogType.STATIC_HOSTS }
            )
        }

        // 5. Interface
        SettingsSectionGroup(title = "网络接口 (Interface)") {
            SettingActionItem(
                title = "静态绑定网卡 (Static Interface)",
                subtitle = if (settings.autoDetectInterface || settings.staticInterfaceName.isBlank()) {
                    "使用默认出站网络接口。"
                } else {
                    "已绑定出站网卡：${settings.staticInterfaceName}。"
                },
                enabled = !settings.autoDetectInterface,
                onClick = { activeDialog = NetworkDialogType.STATIC_INTERFACE }
            )
            SettingToggleItem(
                title = "自动检测网卡 (Auto Detect Interface)",
                subtitle = "自动检测默认网络接口以转发流量。",
                checked = settings.autoDetectInterface,
                onCheckedChange = { onUpdateSettings(settings.copy(autoDetectInterface = it)) }
            )
        }
    }

    when (activeDialog) {
        NetworkDialogType.PRIMARY_NS -> {
            StringListEditorDialog(
                title = "主 DNS 服务器 (Primary NameServers)",
                itemPlaceholder = "如 223.5.5.5 或 https://dns.alidns.com/dns-query",
                initialItems = settings.primaryNameServers,
                onDismiss = { activeDialog = null },
                onConfirm = {
                    onUpdateSettings(settings.copy(primaryNameServers = it))
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.FALLBACK_NS -> {
            StringListEditorDialog(
                title = "备用 DNS 服务器 (Fallback NameServers)",
                itemPlaceholder = "如 https://1.1.1.1/dns-query 或 tls://8.8.8.8",
                initialItems = settings.fallbackNameServers,
                onDismiss = { activeDialog = null },
                onConfirm = {
                    onUpdateSettings(settings.copy(fallbackNameServers = it))
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.BOOTSTRAP_NS -> {
            StringListEditorDialog(
                title = "引导 DNS 服务器 (Bootstrap NameServers)",
                itemPlaceholder = "输入纯 IP 地址 (如 223.5.5.5)",
                initialItems = settings.bootstrapNameServers,
                onDismiss = { activeDialog = null },
                onConfirm = {
                    onUpdateSettings(settings.copy(bootstrapNameServers = it))
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.FALLBACK_GEOIP_CODE -> {
            SingleTextEditorDialog(
                title = "Fallback GeoIP 代码",
                label = "国家/地区两位代码",
                initialValue = settings.fallbackGeoIpCode,
                placeholder = "例如 cn",
                onDismiss = { activeDialog = null },
                onConfirm = {
                    if (it.isNotBlank()) {
                        onUpdateSettings(settings.copy(fallbackGeoIpCode = it.trim().lowercase()))
                    }
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.FALLBACK_IPCIDR -> {
            StringListEditorDialog(
                title = "Fallback IPCIDR",
                itemPlaceholder = "如 240.0.0.0/4 或 127.0.0.1/8",
                initialItems = settings.fallbackIpCidr,
                onDismiss = { activeDialog = null },
                onConfirm = {
                    onUpdateSettings(settings.copy(fallbackIpCidr = it))
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.FALLBACK_HOSTS -> {
            StringListEditorDialog(
                title = "Fallback Hosts",
                itemPlaceholder = "如 *.example.com=1.2.3.4",
                initialItems = settings.fallbackHosts,
                onDismiss = { activeDialog = null },
                onConfirm = {
                    onUpdateSettings(settings.copy(fallbackHosts = it))
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.FAKE_IP_RANGE -> {
            SingleTextEditorDialog(
                title = "Fake-IP 地址范围 (Range)",
                label = "CIDR 网段",
                initialValue = settings.fakeIpRange,
                placeholder = "例如 198.18.0.0/16",
                onDismiss = { activeDialog = null },
                onConfirm = {
                    if (it.isNotBlank()) {
                        onUpdateSettings(settings.copy(fakeIpRange = it.trim()))
                    }
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.FAKE_IP_FILTER -> {
            StringListEditorDialog(
                title = "Fake-IP 过滤列表 (Filter)",
                itemPlaceholder = "如 *.lan 或 +.msftconnecttest.com",
                initialItems = settings.fakeIpFilter,
                onDismiss = { activeDialog = null },
                onConfirm = {
                    onUpdateSettings(settings.copy(fakeIpFilter = it))
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.STATIC_HOSTS -> {
            StringListEditorDialog(
                title = "静态 Hosts 映射",
                itemPlaceholder = "格式：域名=IP (如 nas.local=192.168.1.10)",
                initialItems = settings.staticHosts,
                onDismiss = { activeDialog = null },
                onConfirm = {
                    onUpdateSettings(settings.copy(staticHosts = it))
                    activeDialog = null
                }
            )
        }

        NetworkDialogType.STATIC_INTERFACE -> {
            SingleTextEditorDialog(
                title = "静态绑定网卡 (Static Interface)",
                label = "网卡名称",
                initialValue = settings.staticInterfaceName,
                placeholder = "例如 eth0 / WLAN / 以太网",
                allowEmpty = true,
                onDismiss = { activeDialog = null },
                onConfirm = {
                    onUpdateSettings(settings.copy(staticInterfaceName = it.trim()))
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

// ============================================================================
// 6. 帮助子页面 (Help - 还原截图 BugReport 弹窗 + 新增检查更新 / GitHub 等卡片)
// ============================================================================

@Composable
private fun HelpSettingsView(
    appVersion: String,
    githubRepoUrl: String,
    onCreateBugReport: ((encrypt: Boolean, onDone: (success: Boolean, outputPathOrMsg: String) -> Unit) -> Unit)?,
    onCheckUpdate: ((onResult: (hasUpdate: Boolean, latestVersion: String, releaseNotes: String) -> Unit) -> Unit)?,
    onOpenDataDirectory: (() -> Unit)?
) {
    // BugReport 弹窗状态
    var showBugReportDialog by remember { mutableStateOf(false) }
    var bugReportWorking by remember { mutableStateOf(false) }
    var bugReportResultMsg by remember { mutableStateOf<String?>(null) }

    // 检查更新弹窗状态
    var showUpdateDialog by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateHasNew by remember { mutableStateOf(false) }
    var updateLatestVersion by remember { mutableStateOf(appVersion) }
    var updateReleaseNotes by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(26.dp)) {
        // 1. 工具 (Tools - 对应截图)
        SettingsSectionGroup(title = "工具 (Tools)") {
            SettingActionItem(
                title = "BugReport 诊断工具",
                subtitle = "打开诊断报告工具，打包运行环境、脱敏配置与错误日志。",
                onClick = {
                    bugReportResultMsg = null
                    showBugReportDialog = true
                }
            )
            SettingActionItem(
                title = "数据与配置目录",
                subtitle = "打开本地应用配置、订阅文件与持久化统计存储目录。",
                onClick = { onOpenDataDirectory?.invoke() }
            )
        }

        // 2. 版本与更新 (Updates)
        SettingsSectionGroup(title = "版本与更新") {
            SettingActionItem(
                title = "检查更新",
                subtitle = "当前版本 $appVersion · 点击检查最新发行版。",
                trailingBadge = appVersion,
                onClick = {
                    showUpdateDialog = true
                    if (onCheckUpdate == null) {
                        checkingUpdate = false
                        updateHasNew = false
                        updateLatestVersion = appVersion
                        updateReleaseNotes = "当前已是最新版本，暂无可用更新。"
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

        // 3. 项目与社区 (Project & GitHub)
        SettingsSectionGroup(title = "项目与社区") {
            SettingActionItem(
                title = "查看软件 GitHub 仓库",
                subtitle = "访问开源仓库主页 ($githubRepoUrl)，获取源码与版本发布说明。",
                onClick = { openSystemBrowser(githubRepoUrl) }
            )
            SettingActionItem(
                title = "提交问题反馈 (Issues)",
                subtitle = "前往 GitHub Issues 提交 Bug 反馈或功能建议。",
                onClick = { openSystemBrowser("${githubRepoUrl.trimEnd('/')}/issues") }
            )
            SettingActionItem(
                title = "使用文档与规则指南",
                subtitle = "查看 Clash / Mihomo 配置语法、分流规则与 TUN 模式说明。",
                onClick = { openSystemBrowser("https://wiki.metacubex.one") }
            )
        }
    }

    // BugReport 弹窗（还原截图中的双按钮样式）
    if (showBugReportDialog) {
        AlertDialog(
            onDismissRequest = { if (!bugReportWorking) showBugReportDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = SettingsSubtleCardBg,
            title = {
                Text(
                    text = "BugReport",
                    color = SettingsPrimaryBlue,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Spacer(Modifier.height(4.dp))

                    Button(
                        enabled = !bugReportWorking,
                        onClick = {
                            if (onCreateBugReport == null) {
                                bugReportResultMsg = "已生成加密诊断报告：BugReport_encrypted.zip"
                            } else {
                                bugReportWorking = true
                                onCreateBugReport(true) { _, msg ->
                                    bugReportWorking = false
                                    bugReportResultMsg = msg
                                }
                            }
                        },
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SettingsAccentBlue,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = "生成诊断报告 (Create BugReport)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    TextButton(
                        enabled = !bugReportWorking,
                        onClick = {
                            if (onCreateBugReport == null) {
                                bugReportResultMsg = "已生成未加密诊断报告：BugReport_plain.zip"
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
                            text = "生成未加密报告 (without Encrypt)",
                            color = SettingsPrimaryBlue,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (!bugReportResultMsg.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = bugReportResultMsg!!,
                                color = SettingsTitleText,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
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
                    Text("关闭", color = SettingsPrimaryBlue)
                }
            }
        )
    }

    // 检查更新结果弹窗
    if (showUpdateDialog) {
        AlertDialog(
            onDismissRequest = { if (!checkingUpdate) showUpdateDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = Color.White,
            title = {
                Text(
                    text = "检查更新",
                    color = SettingsPrimaryBlue,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium
                )
            },
            text = {
                if (checkingUpdate) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(vertical = 12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = SettingsPrimaryBlue,
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = "正在连接 GitHub Releases 检查最新版本...",
                            color = SettingsBodyText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (updateHasNew) {
                                "发现新版本：$updateLatestVersion（当前：$appVersion）"
                            } else {
                                "当前版本：$appVersion"
                            },
                            color = SettingsTitleText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = updateReleaseNotes.ifBlank { "当前已是最新版本。" },
                            color = SettingsBodyText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                if (!checkingUpdate && updateHasNew) {
                    TextButton(
                        onClick = {
                            openSystemBrowser("${githubRepoUrl.trimEnd('/')}/releases/latest")
                            showUpdateDialog = false
                        }
                    ) {
                        Text(
                            text = "前往 GitHub 下载",
                            color = SettingsPrimaryBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else if (!checkingUpdate) {
                    TextButton(onClick = { showUpdateDialog = false }) {
                        Text(
                            text = "确定",
                            color = SettingsPrimaryBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            dismissButton = {
                if (!checkingUpdate && updateHasNew) {
                    TextButton(onClick = { showUpdateDialog = false }) {
                        Text("稍后再说", color = SettingsMutedText)
                    }
                }
            }
        )
    }
}

// ============================================================================
// 统一样式通用组件库（区块标题、开关行、点击行、统一风格弹窗）
// ============================================================================

@Composable
private fun SettingsSectionGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = title,
            color = SettingsPrimaryBlue,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.48f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                color = SettingsTitleText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Normal
            )
            Text(
                text = subtitle,
                color = SettingsBodyText,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!trailingBadge.isNullOrBlank()) {
            Spacer(Modifier.width(12.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SettingsSelectedContainer
            ) {
                Text(
                    text = trailingBadge,
                    color = SettingsPrimaryBlue,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.48f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                color = SettingsTitleText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Normal
            )
            Text(
                text = subtitle,
                color = SettingsBodyText,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SettingsAccentBlue,
                uncheckedThumbColor = Color(0xFF475569),
                uncheckedTrackColor = Color(0xFFE2E8F0),
                uncheckedBorderColor = Color(0xFF64748B)
            )
        )
    }
}

@Composable
private fun SingleTextEditorDialog(
    title: String,
    label: String,
    initialValue: String,
    placeholder: String,
    allowEmpty: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var input by remember { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White,
        title = {
            Text(
                text = title,
                color = SettingsPrimaryBlue,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(label) },
                    placeholder = { Text(placeholder) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = allowEmpty || input.isNotBlank(),
                onClick = { onConfirm(input) }
            ) {
                Text(
                    text = "确定",
                    color = SettingsPrimaryBlue,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = SettingsPrimaryBlue)
            }
        }
    )
}

@Composable
private fun StringListEditorDialog(
    title: String,
    itemPlaceholder: String,
    initialItems: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    val items = remember { mutableStateListOf<String>().apply { addAll(initialItems) } }
    var newEntry by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White,
        title = {
            Text(
                text = title,
                color = SettingsPrimaryBlue,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newEntry,
                        onValueChange = { newEntry = it },
                        placeholder = { Text(itemPlaceholder, fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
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
                        shape = RoundedCornerShape(12.dp),
                        color = SettingsSubtleCardBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "添加",
                                tint = SettingsPrimaryBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "添加",
                                color = SettingsPrimaryBlue,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                items.forEachIndexed { index, item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SettingsSubtleCardBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item,
                                color = SettingsTitleText,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { items.removeAt(index) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "删除",
                                    tint = SettingsMutedText,
                                    modifier = Modifier.size(18.dp)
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
                    text = "确定",
                    color = SettingsPrimaryBlue,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = SettingsPrimaryBlue)
            }
        }
    )
}

@Composable
private fun ProxyUsersEditorDialog(
    initialUsers: List<ProxyAuthUser>,
    onDismiss: () -> Unit,
    onConfirm: (List<ProxyAuthUser>) -> Unit
) {
    val users = remember { mutableStateListOf<ProxyAuthUser>().apply { addAll(initialUsers) } }
    var addingNew by remember { mutableStateOf(false) }
    var draftUsername by remember { mutableStateOf("") }
    var draftPassword by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White,
        title = {
            Text(
                text = "认证用户 (Users)",
                color = SettingsPrimaryBlue,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = { addingNew = !addingNew },
                    shape = RoundedCornerShape(12.dp),
                    color = SettingsSubtleCardBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "新建用户",
                            tint = SettingsPrimaryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "新建用户",
                            color = SettingsPrimaryBlue,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (addingNew) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SettingsBgColor,
                        border = BorderStroke(1.dp, SettingsSelectedContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = draftUsername,
                                onValueChange = { draftUsername = it },
                                label = { Text("用户名") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draftPassword,
                                onValueChange = { draftPassword = it },
                                label = { Text("密码") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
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
                                    Text("确认添加", color = SettingsPrimaryBlue)
                                }
                            }
                        }
                    }
                }

                users.forEachIndexed { index, user ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SettingsSubtleCardBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.username,
                                    color = SettingsTitleText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "密码：${"•".repeat(user.password.length.coerceAtLeast(4))}",
                                    color = SettingsMutedText,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            IconButton(
                                onClick = { users.removeAt(index) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "删除用户",
                                    tint = SettingsMutedText,
                                    modifier = Modifier.size(18.dp)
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
                    text = "确定",
                    color = SettingsPrimaryBlue,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = SettingsPrimaryBlue)
            }
        }
    )
}