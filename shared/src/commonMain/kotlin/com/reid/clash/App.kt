package com.reid.clash // 请确认你的包名

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.reid.clash.main.pages.ActiveConnectionInfo
import com.reid.clash.main.pages.ExternalReferenceInfo
import com.reid.clash.main.pages.PersistentTrafficStats
import com.reid.clash.main.pages.RealtimeTrafficSpeeds
import com.reid.clash.main.MainPage // 请确认 MainPage 的包名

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
    // 👇 下面这三个参数是新增的，用来接收实时连接列表
    activeConnectionsList: List<ActiveConnectionInfo> = emptyList(),
    externalRefsList: List<ExternalReferenceInfo> = emptyList(),
    liveConnectionsCount: Long = 0L
) {
    MaterialTheme {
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
            // 👇 继续往 MainPage 传
            activeConnectionsList = activeConnectionsList,
            externalRefsList = externalRefsList,
            liveConnectionsCount = liveConnectionsCount
        )
    }
}