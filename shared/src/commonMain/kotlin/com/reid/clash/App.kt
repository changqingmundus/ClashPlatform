package com.reid.clash

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.reid.clash.main.MainPage
import com.reid.clash.main.pages.PersistentTrafficStats
import com.reid.clash.main.pages.RealtimeTrafficSpeeds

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
    activeProfileName: String? = "config.yaml"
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
            activeProfileName = activeProfileName
        )
    }
}