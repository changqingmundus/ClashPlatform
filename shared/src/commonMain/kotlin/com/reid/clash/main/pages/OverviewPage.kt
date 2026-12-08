package com.reid.clash.main.pages

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun OverviewPage() {
    var selectedMode by remember { mutableStateOf("规则") }
    var systemProxy by remember { mutableStateOf(false) }
    var tunEnabled by remember { mutableStateOf(false) }
    var dnsEnabled by remember { mutableStateOf(false) }
    var httpSocksEnabled by remember { mutableStateOf(false) }
    var externalCtrlEnabled by remember { mutableStateOf(false) }

    val modes = listOf("直连", "全局", "规则", "脚本")

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isTwoColumn = maxWidth >= 760.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isTwoColumn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    LeftOverviewColumn(modifier = Modifier.weight(1.1f))
                    RightOverviewColumn(
                        modes = modes,
                        selectedMode = selectedMode,
                        onSelectMode = { selectedMode = it },
                        systemProxy = systemProxy,
                        onSystemProxyChange = { systemProxy = it },
                        tunEnabled = tunEnabled,
                        onTunChange = { tunEnabled = it },
                        dnsEnabled = dnsEnabled,
                        onDnsChange = { dnsEnabled = it },
                        httpSocksEnabled = httpSocksEnabled,
                        onHttpSocksChange = { httpSocksEnabled = it },
                        externalCtrlEnabled = externalCtrlEnabled,
                        onExternalCtrlChange = { externalCtrlEnabled = it },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                LeftOverviewColumn(modifier = Modifier.fillMaxWidth())
                RightOverviewColumn(
                    modes = modes,
                    selectedMode = selectedMode,
                    onSelectMode = { selectedMode = it },
                    systemProxy = systemProxy,
                    onSystemProxyChange = { systemProxy = it },
                    tunEnabled = tunEnabled,
                    onTunChange = { tunEnabled = it },
                    dnsEnabled = dnsEnabled,
                    onDnsChange = { dnsEnabled = it },
                    httpSocksEnabled = httpSocksEnabled,
                    onHttpSocksChange = { httpSocksEnabled = it },
                    externalCtrlEnabled = externalCtrlEnabled,
                    onExternalCtrlChange = { externalCtrlEnabled = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun LeftOverviewColumn(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Clash",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("无配置文件", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "没有激活的配置文件。",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF4B5563),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "激活一个配置文件以转发流量。",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth()) {
                    TrafficItem("↑ 直连", "0 Bytes/s", Modifier.weight(1f))
                    TrafficItem("↓ 直连", "0 Bytes/s", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth()) {
                    TrafficItem("↑ 代理", "0 Bytes/s", Modifier.weight(1f))
                    TrafficItem("↓ 代理", "0 Bytes/s", Modifier.weight(1f))
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatLine("已连接", "0")
                StatLine("已转发", "20")
                StatLine("直连上传", "6.37 KiB")
                StatLine("直连下载", "956.2 KiB")
                StatLine("代理上传", "0 Bytes")
                StatLine("代理下载", "0 Bytes")

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {},
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("管理外部引用")
                }
                Button(
                    onClick = {},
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
    onSelectMode: (String) -> Unit,
    systemProxy: Boolean,
    onSystemProxyChange: (Boolean) -> Unit,
    tunEnabled: Boolean,
    onTunChange: (Boolean) -> Unit,
    dnsEnabled: Boolean,
    onDnsChange: (Boolean) -> Unit,
    httpSocksEnabled: Boolean,
    onHttpSocksChange: (Boolean) -> Unit,
    externalCtrlEnabled: Boolean,
    onExternalCtrlChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .padding(8.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                modes.forEach { mode ->
                    val active = selectedMode == mode
                    Surface(
                        onClick = { onSelectMode(mode) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = mode,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        OverviewSwitchCard("系统代理", systemProxy, onSystemProxyChange)
        OverviewSwitchCard("TUN", tunEnabled, onTunChange)
        OverviewSwitchCard("DNS 服务器", dnsEnabled, onDnsChange)
        OverviewSwitchCard("HTTP 与 Socks5", httpSocksEnabled, onHttpSocksChange)
        OverviewSwitchCard("外部控制", externalCtrlEnabled, onExternalCtrlChange)
    }
}

@Composable
private fun TrafficItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(2.dp))
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = MaterialTheme.colorScheme.primary)
        Text(value)
    }
}

@Composable
private fun OverviewSwitchCard(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}