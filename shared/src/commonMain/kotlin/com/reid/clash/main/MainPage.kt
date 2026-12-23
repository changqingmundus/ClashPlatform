package com.reid.clash.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.InsertChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.reid.clash.main.pages.ActiveConnectionInfo
import com.reid.clash.main.pages.AppLanguageMode
import com.reid.clash.main.pages.AppThemeMode
import com.reid.clash.main.pages.ExternalReferenceInfo
import com.reid.clash.main.pages.FullAppSettings
import com.reid.clash.main.pages.OverviewCardsRuntimeInfo
import com.reid.clash.main.pages.OverviewPage
import com.reid.clash.main.pages.OverviewRuntimeState
import com.reid.clash.main.pages.PersistentTrafficStats
import com.reid.clash.main.pages.ProfilesPage
import com.reid.clash.main.pages.ProxyGroupItem
import com.reid.clash.main.pages.ProxiesPage
import com.reid.clash.main.pages.RealtimeTrafficSpeeds
import com.reid.clash.main.pages.RuntimeEndpointConfig
import com.reid.clash.main.pages.SettingsPage
import com.reid.clash.platform.PlatformLanguage

private fun resolveEffectiveLanguageMode(
    fullSettings: FullAppSettings
): AppLanguageMode {
    val mode = fullSettings.languageMode

    // 用户手动选择语言时，直接使用设置
    if (mode != AppLanguageMode.AUTO) {
        return mode
    }

    // 自动获取系统语言，例如 zh-CN、zh-TW、en-US、ja-JP
    val languageTag = PlatformLanguage.getSystemLanguageTag().trim()

    val parts = languageTag.split('-', '_')

    val lang = parts.firstOrNull()?.lowercase().orEmpty()
    val region = parts.firstOrNull { it.length == 2 }?.uppercase().orEmpty()
    val script = parts.firstOrNull { it.length == 4 }?.uppercase().orEmpty()

    return when (lang) {
        "zh" -> {
            if (script == "HANT" || region in setOf("TW", "HK", "MO")) {
                AppLanguageMode.ZH_TW
            } else {
                AppLanguageMode.ZH_CN
            }
        }

        "en" -> AppLanguageMode.EN
        "ja" -> AppLanguageMode.JA
        "ko" -> AppLanguageMode.KO

        else -> AppLanguageMode.ZH_CN
    }
}

private enum class MainDestination(
    val titles: Map<AppLanguageMode, String>,
    val icon: ImageVector
) {
    Overview(
        titles = mapOf(
            AppLanguageMode.ZH_CN to "概览",
            AppLanguageMode.ZH_TW to "總覽",
            AppLanguageMode.EN to "Overview",
            AppLanguageMode.JA to "概要",
            AppLanguageMode.KO to "개요"
        ),
        icon = Icons.Outlined.InsertChart
    ),
    Profiles(
        titles = mapOf(
            AppLanguageMode.ZH_CN to "配置",
            AppLanguageMode.ZH_TW to "設定檔",
            AppLanguageMode.EN to "Profiles",
            AppLanguageMode.JA to "プロファイル",
            AppLanguageMode.KO to "프로필"
        ),
        icon = Icons.Outlined.TableChart
    ),
    Proxy(
        titles = mapOf(
            AppLanguageMode.ZH_CN to "代理",
            AppLanguageMode.ZH_TW to "代理",
            AppLanguageMode.EN to "Proxy",
            AppLanguageMode.JA to "プロキシ",
            AppLanguageMode.KO to "프록시"
        ),
        icon = Icons.Outlined.DataUsage
    ),
    Settings(
        titles = mapOf(
            AppLanguageMode.ZH_CN to "设置",
            AppLanguageMode.ZH_TW to "設定",
            AppLanguageMode.EN to "Settings",
            AppLanguageMode.JA to "設定",
            AppLanguageMode.KO to "설정"
        ),
        icon = Icons.Outlined.Settings
    );

    fun title(mode: AppLanguageMode): String =
        titles[mode] ?: titles[AppLanguageMode.ZH_CN] ?: titles.values.first()
}

private val ClashLightColorScheme =
    lightColorScheme(
        primary = Color(0xFF28528A),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD9E6FA),
        onPrimaryContainer = Color(0xFF0E2647),
        secondaryContainer = Color(0xFFEEF2F6),
        onSecondaryContainer = Color(0xFF1E293B),
        background = Color(0xFFF8FAFC),
        onBackground = Color(0xFF0F172A),
        surface = Color.White,
        onSurface = Color(0xFF0F172A),
        outlineVariant = Color(0xFFE2E8F0)
    )

private val ClashDarkColorScheme =
    darkColorScheme(
        primary = Color(0xFF93C5FD),
        onPrimary = Color(0xFF0E2647),
        primaryContainer = Color(0xFF1E3A5F),
        onPrimaryContainer = Color(0xFFD9E6FA),
        secondaryContainer = Color(0xFF1E293B),
        onSecondaryContainer = Color(0xFFE2E8F0),
        background = Color(0xFF0F172A),
        onBackground = Color(0xFFF8FAFC),
        surface = Color(0xFF1E293B),
        onSurface = Color(0xFFF8FAFC),
        outlineVariant = Color(0xFF334155)
    )

@Composable
fun ClashTheme(
    isDarkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = if (isDarkTheme) ClashDarkColorScheme else ClashLightColorScheme
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun MainPage(
    onSystemProxyToggle: ((targetEnabled: Boolean, onDone: (success: Boolean, message: String?, listenAddress: String?) -> Unit) -> Unit)? = null,
    onModeChange: ((mode: String, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)? = null,
    onTunToggle: ((enabled: Boolean, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)? = null,
    onDnsToggle: ((enabled: Boolean, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)? = null,
    onHttpSocksToggle: ((enabled: Boolean, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)? = null,
    onExternalCtrlToggle: ((enabled: Boolean, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)? = null,
    onManageExternalRefs: (() -> Unit)? = null,
    onClearStats: (() -> Unit)? = null,
    speeds: RealtimeTrafficSpeeds = RealtimeTrafficSpeeds(),
    incomingDeltaStats: PersistentTrafficStats? = null,
    activeProfileName: String? = null,
    activeMode: String = "规则",
    onActiveProfileChanged: ((profileName: String?, configFilePath: String?) -> Unit)? = null,
    activeConnectionsList: List<ActiveConnectionInfo> = emptyList(),
    externalRefsList: List<ExternalReferenceInfo> = emptyList(),
    liveConnectionsCount: Long = 0L,
    cardsRuntimeInfo: OverviewCardsRuntimeInfo = OverviewCardsRuntimeInfo(),
    endpointConfig: RuntimeEndpointConfig = RuntimeEndpointConfig(),
    onSaveEndpointConfig: ((RuntimeEndpointConfig) -> Unit)? = null,
    fullSettings: FullAppSettings = FullAppSettings(),
    onFullSettingsChange: ((FullAppSettings) -> Unit)? = null,
    onAutoStartChange: ((enabled: Boolean, onDone: (success: Boolean) -> Unit) -> Unit)? = null,
    onCreateBugReport: ((encrypt: Boolean, onDone: (success: Boolean, outputPathOrMsg: String) -> Unit) -> Unit)? = null,
    onCheckUpdate: ((onResult: (hasUpdate: Boolean, latestVersion: String, releaseNotes: String) -> Unit) -> Unit)? = null,
    onOpenDataDirectory: (() -> Unit)? = null,
    externalCtrlListen: String = "",
    onFetchProxiesGroups: (suspend () -> Result<List<ProxyGroupItem>>)? = null,
    onSelectProxyNode: (suspend (groupName: String, nodeName: String) -> Result<Unit>)? = null,
    onTestProxyGroupDelay: (suspend (groupName: String, nodeNames: List<String>) -> Map<String, Long?>)? = null
) {
    var selectedDestination by remember { mutableIntStateOf(0) }
    val destinations = MainDestination.entries
    val effectiveCtrlListen = externalCtrlListen.ifBlank { cardsRuntimeInfo.externalCtrlListen }

    // 唯一可信的概览运行态：切 Tab、横竖屏缩放都不重置
    var overviewRuntimeState by remember { mutableStateOf(OverviewRuntimeState()) }

    LaunchedEffect(cardsRuntimeInfo.systemProxyListen) {
        val listen = cardsRuntimeInfo.systemProxyListen.takeIf { it.isNotBlank() }
        if (listen != null && overviewRuntimeState.systemProxyEnabled) {
            overviewRuntimeState = overviewRuntimeState.copy(systemProxyListen = listen)
        }
    }

    val systemDark = isSystemInDarkTheme()
    val isDarkTheme = when (fullSettings.themeMode) {
        AppThemeMode.FOLLOW_SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val effectiveLanguageMode = remember(fullSettings.languageMode) {
        resolveEffectiveLanguageMode(fullSettings)
    }
    val navContainerColor = if (isDarkTheme) Color(0xFF162032) else Color(0xFFF3F6FA)

    // 状态保存器：切换页面不丢失状态
    val saveableStateHolder = rememberSaveableStateHolder()

    ClashTheme(isDarkTheme = isDarkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // 关键：判断是否为大屏（电脑端）
            val wideLayout = maxWidth >= 700.dp

            if (wideLayout) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        containerColor = navContainerColor,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Spacer(Modifier.weight(1f))
                        destinations.forEachIndexed { index, item ->
                            val labelText = item.title(effectiveLanguageMode)
                            NavigationRailItem(
                                selected = selectedDestination == index,
                                onClick = { selectedDestination = index },
                                icon = {
                                    Icon(imageVector = item.icon, contentDescription = labelText)
                                },
                                label = { Text(labelText) },
                                alwaysShowLabel = true,
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                                )
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        MainPageContent(
                            saveableStateHolder = saveableStateHolder,
                            selectedIndex = selectedDestination,
                            isWideLayout = true,
                            languageMode = effectiveLanguageMode,
                            overviewRuntimeState = overviewRuntimeState,
                            onOverviewRuntimeStateChange = { overviewRuntimeState = it },
                            onSystemProxyToggle = onSystemProxyToggle,
                            onModeChange = onModeChange,
                            onTunToggle = onTunToggle,
                            onDnsToggle = onDnsToggle,
                            onHttpSocksToggle = onHttpSocksToggle,
                            onExternalCtrlToggle = onExternalCtrlToggle,
                            onManageExternalRefs = onManageExternalRefs,
                            onClearStats = onClearStats,
                            speeds = speeds,
                            incomingDeltaStats = incomingDeltaStats,
                            activeProfileName = activeProfileName,
                            activeMode = activeMode,
                            onActiveProfileChanged = onActiveProfileChanged,
                            activeConnectionsList = activeConnectionsList,
                            externalRefsList = externalRefsList,
                            liveConnectionsCount = liveConnectionsCount,
                            cardsRuntimeInfo = cardsRuntimeInfo,
                            endpointConfig = endpointConfig,
                            onSaveEndpointConfig = onSaveEndpointConfig,
                            fullSettings = fullSettings,
                            onFullSettingsChange = onFullSettingsChange,
                            onAutoStartChange = onAutoStartChange,
                            onCreateBugReport = onCreateBugReport,
                            onCheckUpdate = onCheckUpdate,
                            onOpenDataDirectory = onOpenDataDirectory,
                            externalCtrlListen = effectiveCtrlListen,
                            onFetchProxiesGroups = onFetchProxiesGroups,
                            onSelectProxyNode = onSelectProxyNode,
                            onTestProxyGroupDelay = onTestProxyGroupDelay
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        MainPageContent(
                            saveableStateHolder = saveableStateHolder,
                            selectedIndex = selectedDestination,
                            isWideLayout = false,
                            languageMode = effectiveLanguageMode,
                            overviewRuntimeState = overviewRuntimeState,
                            onOverviewRuntimeStateChange = { overviewRuntimeState = it },
                            onSystemProxyToggle = onSystemProxyToggle,
                            onModeChange = onModeChange,
                            onTunToggle = onTunToggle,
                            onDnsToggle = onDnsToggle,
                            onHttpSocksToggle = onHttpSocksToggle,
                            onExternalCtrlToggle = onExternalCtrlToggle,
                            onManageExternalRefs = onManageExternalRefs,
                            onClearStats = onClearStats,
                            speeds = speeds,
                            incomingDeltaStats = incomingDeltaStats,
                            activeProfileName = activeProfileName,
                            activeMode = activeMode,
                            onActiveProfileChanged = onActiveProfileChanged,
                            activeConnectionsList = activeConnectionsList,
                            externalRefsList = externalRefsList,
                            liveConnectionsCount = liveConnectionsCount,
                            cardsRuntimeInfo = cardsRuntimeInfo,
                            endpointConfig = endpointConfig,
                            onSaveEndpointConfig = onSaveEndpointConfig,
                            fullSettings = fullSettings,
                            onFullSettingsChange = onFullSettingsChange,
                            onAutoStartChange = onAutoStartChange,
                            onCreateBugReport = onCreateBugReport,
                            onCheckUpdate = onCheckUpdate,
                            onOpenDataDirectory = onOpenDataDirectory,
                            externalCtrlListen = effectiveCtrlListen,
                            onFetchProxiesGroups = onFetchProxiesGroups,
                            onSelectProxyNode = onSelectProxyNode,
                            onTestProxyGroupDelay = onTestProxyGroupDelay
                        )
                    }

                    NavigationBar(
                        containerColor = navContainerColor,
                        tonalElevation = NavigationBarDefaults.Elevation
                    ) {
                        destinations.forEachIndexed { index, item ->
                            val labelText = item.title(effectiveLanguageMode)
                            NavigationBarItem(
                                selected = selectedDestination == index,
                                onClick = { selectedDestination = index },
                                icon = {
                                    Icon(imageVector = item.icon, contentDescription = labelText)
                                },
                                label = { Text(labelText) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainPageContent(
    saveableStateHolder: androidx.compose.runtime.saveable.SaveableStateHolder,
    selectedIndex: Int,
    isWideLayout: Boolean,
    languageMode: AppLanguageMode,
    overviewRuntimeState: OverviewRuntimeState,
    onOverviewRuntimeStateChange: (OverviewRuntimeState) -> Unit,
    onSystemProxyToggle: ((targetEnabled: Boolean, onDone: (success: Boolean, message: String?, listenAddress: String?) -> Unit) -> Unit)?,
    onModeChange: ((mode: String, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)?,
    onTunToggle: ((enabled: Boolean, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)?,
    onDnsToggle: ((enabled: Boolean, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)?,
    onHttpSocksToggle: ((enabled: Boolean, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)?,
    onExternalCtrlToggle: ((enabled: Boolean, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)?,
    onManageExternalRefs: (() -> Unit)?,
    onClearStats: (() -> Unit)?,
    speeds: RealtimeTrafficSpeeds,
    incomingDeltaStats: PersistentTrafficStats?,
    activeProfileName: String?,
    activeMode: String,
    onActiveProfileChanged: ((profileName: String?, configFilePath: String?) -> Unit)? = null,
    activeConnectionsList: List<ActiveConnectionInfo>,
    externalRefsList: List<ExternalReferenceInfo>,
    liveConnectionsCount: Long,
    cardsRuntimeInfo: OverviewCardsRuntimeInfo,
    endpointConfig: RuntimeEndpointConfig,
    onSaveEndpointConfig: ((RuntimeEndpointConfig) -> Unit)?,
    fullSettings: FullAppSettings,
    onFullSettingsChange: ((FullAppSettings) -> Unit)?,
    onAutoStartChange: ((enabled: Boolean, onDone: (success: Boolean) -> Unit) -> Unit)?,
    onCreateBugReport: ((encrypt: Boolean, onDone: (success: Boolean, outputPathOrMsg: String) -> Unit) -> Unit)?,
    onCheckUpdate: ((onResult: (hasUpdate: Boolean, latestVersion: String, releaseNotes: String) -> Unit) -> Unit)?,
    onOpenDataDirectory: (() -> Unit)?,
    externalCtrlListen: String,
    onFetchProxiesGroups: (suspend () -> Result<List<ProxyGroupItem>>)?,
    onSelectProxyNode: (suspend (groupName: String, nodeName: String) -> Result<Unit>)?,
    onTestProxyGroupDelay: (suspend (groupName: String, nodeNames: List<String>) -> Map<String, Long?>)?
) {
    AnimatedContent(
        targetState = selectedIndex,
        label = "AdaptivePageTransition",
        transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1

            if (isWideLayout) {
                (slideInVertically(animationSpec = tween(350)) { fullHeight -> direction * fullHeight / 2 } +
                        fadeIn(animationSpec = tween(300))) togetherWith
                        (slideOutVertically(animationSpec = tween(350)) { fullHeight -> -direction * fullHeight / 2 } +
                                fadeOut(animationSpec = tween(250)))
            } else {
                (slideInHorizontally(animationSpec = tween(350)) { fullWidth -> direction * fullWidth / 2 } +
                        fadeIn(animationSpec = tween(300))) togetherWith
                        (slideOutHorizontally(animationSpec = tween(350)) { fullWidth -> -direction * fullWidth / 2 } +
                                fadeOut(animationSpec = tween(250)))
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { pageIndex ->
        saveableStateHolder.SaveableStateProvider(pageIndex) {
            Box(modifier = Modifier.fillMaxSize()) {
                when (pageIndex) {
                    0 -> OverviewPage(
                        runtimeState = overviewRuntimeState,
                        onRuntimeStateChange = onOverviewRuntimeStateChange,
                        onSystemProxyToggle = onSystemProxyToggle?.let { externalToggle ->
                            { targetEnabled, onDone ->
                                externalToggle(targetEnabled) { success, message, listenAddr ->
                                    if (success) {
                                        val nextListen = if (targetEnabled) {
                                            listenAddr?.takeIf { it.isNotBlank() }
                                                ?: cardsRuntimeInfo.systemProxyListen.takeIf { it.isNotBlank() }
                                        } else {
                                            null
                                        }
                                        onOverviewRuntimeStateChange(
                                            overviewRuntimeState.copy(
                                                systemProxyEnabled = targetEnabled,
                                                systemProxyListen = nextListen
                                            )
                                        )
                                    }
                                    onDone(success, message, listenAddr)
                                }
                            }
                        },
                        onModeChange = onModeChange,
                        onTunToggle = onTunToggle?.let { externalToggle ->
                            { enabled, onDone ->
                                externalToggle(enabled) { success, message ->
                                    if (success) {
                                        onOverviewRuntimeStateChange(
                                            overviewRuntimeState.copy(tunEnabled = enabled)
                                        )
                                    }
                                    onDone(success, message)
                                }
                            }
                        },
                        onDnsToggle = onDnsToggle?.let { externalToggle ->
                            { enabled, onDone ->
                                externalToggle(enabled) { success, message ->
                                    if (success) {
                                        onOverviewRuntimeStateChange(
                                            overviewRuntimeState.copy(dnsEnabled = enabled)
                                        )
                                    }
                                    onDone(success, message)
                                }
                            }
                        },
                        onHttpSocksToggle = onHttpSocksToggle?.let { externalToggle ->
                            { enabled, onDone ->
                                externalToggle(enabled) { success, message ->
                                    if (success) {
                                        onOverviewRuntimeStateChange(
                                            overviewRuntimeState.copy(httpSocksEnabled = enabled)
                                        )
                                    }
                                    onDone(success, message)
                                }
                            }
                        },
                        onExternalCtrlToggle = onExternalCtrlToggle?.let { externalToggle ->
                            { enabled, onDone ->
                                externalToggle(enabled) { success, message ->
                                    if (success) {
                                        onOverviewRuntimeStateChange(
                                            overviewRuntimeState.copy(externalCtrlEnabled = enabled)
                                        )
                                    }
                                    onDone(success, message)
                                }
                            }
                        },
                        onManageExternalRefs = onManageExternalRefs,
                        onClearStats = onClearStats,
                        speeds = speeds,
                        incomingDeltaStats = incomingDeltaStats,
                        activeProfileName = activeProfileName,
                        activeMode = activeMode,
                        activeConnectionsList = activeConnectionsList,
                        externalRefsList = externalRefsList,
                        liveConnectionsCount = liveConnectionsCount,
                        endpointConfig = endpointConfig,
                        fullSettings = fullSettings,
                        cardsRuntimeInfo = cardsRuntimeInfo
                    )

                    1 -> ProfilesPage(
                        onActiveProfileChanged = onActiveProfileChanged
                    )

                    2 -> ProxiesPage(
                        refreshTriggerKey = externalCtrlListen,
                        hasActiveProfile = !activeProfileName.isNullOrBlank(),
                        activeMode = activeMode,
                        onFetchGroups = onFetchProxiesGroups,
                        onSelectProxy = onSelectProxyNode,
                        onTestGroupDelay = onTestProxyGroupDelay
                    )

                    3 -> SettingsPage(
                        endpointConfig = endpointConfig,
                        onSaveEndpointConfig = onSaveEndpointConfig,
                        fullSettings = fullSettings,
                        onFullSettingsChange = onFullSettingsChange,
                        onAutoStartChange = onAutoStartChange,
                        onCreateBugReport = onCreateBugReport,
                        onCheckUpdate = onCheckUpdate,
                        onOpenDataDirectory = onOpenDataDirectory
                    )
                }
            }
        }
    }
}