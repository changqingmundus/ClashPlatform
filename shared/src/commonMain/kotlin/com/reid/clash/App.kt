package com.reid.clash

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.reid.clash.main.MainPage
import com.reid.clash.main.pages.ActiveConnectionInfo
import com.reid.clash.main.pages.ExternalReferenceInfo
import com.reid.clash.main.pages.FullAppSettings
import com.reid.clash.main.pages.OverviewCardsRuntimeInfo
import com.reid.clash.main.pages.PersistentTrafficStats
import com.reid.clash.main.pages.ProxyGroupItem
import com.reid.clash.main.pages.RealtimeTrafficSpeeds
import com.reid.clash.main.pages.RuntimeEndpointConfig

@Composable
@Preview
fun App(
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
    MainPage(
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
        activeProfileName = activeProfileName, // <-- 补上这行
        activeConnectionsList = activeConnectionsList,
        activeMode = activeMode,
        onActiveProfileChanged = onActiveProfileChanged,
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
        externalCtrlListen = externalCtrlListen, // <-- 顺手补上，避免代理页刷新触发器失效
        onFetchProxiesGroups = onFetchProxiesGroups,
        onSelectProxyNode = onSelectProxyNode,
        onTestProxyGroupDelay = onTestProxyGroupDelay
    )
}