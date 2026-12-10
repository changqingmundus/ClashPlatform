package com.reid.clash.main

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
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.reid.clash.main.pages.ActiveConnectionInfo
import com.reid.clash.main.pages.ExternalReferenceInfo
import com.reid.clash.main.pages.OverviewPage
import com.reid.clash.main.pages.PersistentTrafficStats
import com.reid.clash.main.pages.ProfilesPage
import com.reid.clash.main.pages.ProxiesPage
import com.reid.clash.main.pages.RealtimeTrafficSpeeds
import com.reid.clash.main.pages.SettingsPage

private enum class MainDestination(val title: String, val icon: ImageVector) {
    Overview("概览", Icons.Outlined.InsertChart),
    Profiles("配置", Icons.Outlined.TableChart),
    Proxy("代理", Icons.Outlined.DataUsage),
    Settings("设置", Icons.Outlined.Settings)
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

@Composable
fun ClashTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ClashLightColorScheme, content = content)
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
    activeProfileName: String? = "config.yaml",
    // 👇 新增的三个参数
    activeConnectionsList: List<ActiveConnectionInfo> = emptyList(),
    externalRefsList: List<ExternalReferenceInfo> = emptyList(),
    liveConnectionsCount: Long = 0L
) {
    var selectedDestination by remember { mutableIntStateOf(0) }
    val destinations = MainDestination.entries

    ClashTheme {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wideLayout = maxWidth >= 700.dp

            if (wideLayout) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        containerColor = Color(0xFFF3F6FA),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Spacer(Modifier.weight(1f))
                        destinations.forEachIndexed { index, item ->
                            NavigationRailItem(
                                selected = selectedDestination == index,
                                onClick = { selectedDestination = index },
                                icon = {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.title
                                    )
                                },
                                label = { Text(item.title) },
                                alwaysShowLabel = true,
                                colors =
                                    NavigationRailItemDefaults.colors(
                                        selectedIconColor =
                                            MaterialTheme.colorScheme
                                                .onPrimaryContainer,
                                        selectedTextColor =
                                            MaterialTheme.colorScheme.onSurface,
                                        indicatorColor =
                                            MaterialTheme.colorScheme
                                                .primaryContainer,
                                        unselectedIconColor =
                                            MaterialTheme.colorScheme.onSurface
                                                .copy(alpha = 0.75f),
                                        unselectedTextColor =
                                            MaterialTheme.colorScheme.onSurface
                                                .copy(alpha = 0.75f)
                                    )
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        MainPageContent(
                            selectedIndex = selectedDestination,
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
                            // 👇 往下透传
                            activeConnectionsList = activeConnectionsList,
                            externalRefsList = externalRefsList,
                            liveConnectionsCount = liveConnectionsCount
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        MainPageContent(
                            selectedIndex = selectedDestination,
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
                            // 👇 往下透传
                            activeConnectionsList = activeConnectionsList,
                            externalRefsList = externalRefsList,
                            liveConnectionsCount = liveConnectionsCount
                        )
                    }

                    NavigationBar(
                        containerColor = Color(0xFFF3F6FA),
                        tonalElevation = NavigationBarDefaults.Elevation
                    ) {
                        destinations.forEachIndexed { index, item ->
                            NavigationBarItem(
                                selected = selectedDestination == index,
                                onClick = { selectedDestination = index },
                                icon = {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.title
                                    )
                                },
                                label = { Text(item.title) },
                                colors =
                                    NavigationBarItemDefaults.colors(
                                        selectedIconColor =
                                            MaterialTheme.colorScheme
                                                .onPrimaryContainer,
                                        selectedTextColor =
                                            MaterialTheme.colorScheme.onSurface,
                                        indicatorColor =
                                            MaterialTheme.colorScheme
                                                .primaryContainer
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
    selectedIndex: Int,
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
    // 👇 接收透传参数
    activeConnectionsList: List<ActiveConnectionInfo>,
    externalRefsList: List<ExternalReferenceInfo>,
    liveConnectionsCount: Long
) {
    Box(modifier = Modifier.fillMaxSize()) {
        when (selectedIndex) {
            0 -> OverviewPage(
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
                // 👇 最终传给 OverviewPage
                activeConnectionsList = activeConnectionsList,
                externalRefsList = externalRefsList,
                liveConnectionsCount = liveConnectionsCount
            )
            1 -> ProfilesPage()
            2 -> ProxiesPage()
            3 -> SettingsPage()
        }
    }
}