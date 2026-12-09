
package com.reid.clash.main.pages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO
import kotlin.math.roundToInt

@Composable
fun OverviewPage(
    onSystemProxyToggle: ((targetEnabled: Boolean, onDone: (success: Boolean, message: String?) -> Unit) -> Unit)? = null
) {
    var selectedMode by remember { mutableStateOf("规则") }
    var systemProxy by remember { mutableStateOf(false) }
    var tunEnabled by remember { mutableStateOf(false) }
    var dnsEnabled by remember { mutableStateOf(false) }
    var httpSocksEnabled by remember { mutableStateOf(false) }
    var externalCtrlEnabled by remember { mutableStateOf(false) }
    var statusTip by remember { mutableStateOf<String?>(null) }
    var proxyLoading by remember { mutableStateOf(false) }

    val resolvedLogoBitmap = remember {
        loadImageBitmapFromFiles(
            baseNames = listOf("clash-multiplatform", "clash", "app", "icon", "logo")
        )
    }

    val resolvedQuestionBitmap = remember {
        loadImageBitmapFromFiles(
            baseNames = listOf("question", "help", "info")
        )
    }

    val modes = listOf("直连", "全局", "规则", "脚本")

    // 系统代理开关：调用 main.kt 中传入的 Mihomo 控制回调
    val handleSystemProxyChange: (Boolean) -> Unit = { targetEnabled ->

        if (!proxyLoading) {
            if (onSystemProxyToggle == null) {
                statusTip = "系统代理功能尚未连接"
            } else {
                proxyLoading = true
                statusTip = if (targetEnabled) {
                    "正在启动 Mihomo..."
                } else {
                    "正在关闭系统代理..."
                }

                onSystemProxyToggle(targetEnabled) { success, msg ->

                    if (success) {
                        systemProxy = targetEnabled
                    }

                    proxyLoading = false

                    statusTip = msg ?: if (success) {
                        if (targetEnabled) {
                            "Mihomo 已启动，系统代理已开启"
                        } else {
                            "系统代理已关闭"
                        }
                    } else {
                        "操作失败"
                    }
                }
            }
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
                        questionBitmap = resolvedQuestionBitmap,
                        modifier = Modifier.weight(1f)
                    )

                    RightOverviewColumn(
                        modes = modes,
                        selectedMode = selectedMode,
                        onSelectMode = { selectedMode = it },
                        systemProxy = systemProxy,
                        onSystemProxyChange = handleSystemProxyChange,
                        proxyLoading = proxyLoading,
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
                LeftOverviewColumn(
                    logoBitmap = resolvedLogoBitmap,
                    questionBitmap = resolvedQuestionBitmap,
                    modifier = Modifier.fillMaxWidth()
                )

                RightOverviewColumn(
                    modes = modes,
                    selectedMode = selectedMode,
                    onSelectMode = { selectedMode = it },
                    systemProxy = systemProxy,
                    onSystemProxyChange = handleSystemProxyChange,
                    proxyLoading = proxyLoading,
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

            // 显示系统代理操作状态和错误信息
            statusTip?.let { message ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (proxyLoading) {
                        Color(0xFFD8E5FA)
                    } else {
                        Color(0xFFEEF1FA)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = message,
                        color = Color(0xFF26364A),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(
                            horizontal = 14.dp,
                            vertical = 10.dp
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun HighQualityImage(
    bitmap: ImageBitmap?,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    if (bitmap != null) {
        Canvas(modifier = modifier) {
            drawImage(
                image = bitmap,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(bitmap.width, bitmap.height),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(
                    size.width.roundToInt(),
                    size.height.roundToInt()
                ),
                filterQuality = FilterQuality.High
            )
        }
    }
}

@Composable
private fun LeftOverviewColumn(
    logoBitmap: ImageBitmap?,
    questionBitmap: ImageBitmap?,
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
                HighQualityImage(
                    bitmap = logoBitmap,
                    contentDescription = "Clash Logo",
                    modifier = Modifier.size(34.dp)
                )
            } else {
                FallbackBrandMark(
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }

            Text(
                text = "Clash",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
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
                if (questionBitmap != null) {
                    HighQualityImage(
                        bitmap = questionBitmap,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    QuestionCircleIcon(
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column {
                    Text(
                        text = "无配置文件",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "没有激活的配置文件。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(9.dp),
            color = Color(0xFF566171),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "激活一个配置文件以转发流量。",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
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
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFEEF1FA),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                StatLine("已连接", "0")
                StatLine("已转发", "20")
                StatLine("直连上传", "6.37 KiB")
                StatLine("直连下载", "956.2 KiB")
                StatLine("代理上传", "0 Bytes")
                StatLine("代理下载", "0 Bytes")

                Spacer(Modifier.height(6.dp))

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
    proxyLoading: Boolean,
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
            enabled = !proxyLoading
        )

        OverviewSwitchCard("TUN", tunEnabled, onTunChange)
        OverviewSwitchCard("DNS 服务器", dnsEnabled, onDnsChange)
        OverviewSwitchCard("HTTP 与 Socks5", httpSocksEnabled, onHttpSocksChange)
        OverviewSwitchCard("外部控制", externalCtrlEnabled, onExternalCtrlChange)
    }
}

private fun loadImageBitmapFromFiles(baseNames: List<String>): ImageBitmap? {
    val searchRoots = listOf(
        File("."),
        File(".."),
        File("../.."),
        File("desktopApp"),
        File("desktopApp/src/main/resources"),
        File("composeApp"),
        File("composeApp/src/commonMain/composeResources"),
        File("shared"),
        File("shared/src/commonMain/composeResources")
    )

    val extensions = listOf("png", "ico")

    for (root in searchRoots) {
        if (!root.exists() || !root.isDirectory) continue

        for (name in baseNames) {
            for (ext in extensions) {
                val file = File(root, "$name.$ext")
                if (!file.exists() || !file.isFile) continue

                val image = decodeImageFile(file) ?: continue
                return image.toComposeImageBitmap()
            }
        }
    }

    return null
}

private fun decodeImageFile(file: File): BufferedImage? {
    val direct: BufferedImage? = try {
        ImageIO.read(file)
    } catch (_: Exception) {
        null
    }

    if (direct != null) return direct

    if (file.extension.equals("ico", ignoreCase = true)) {
        return try {
            decodeIcoEntry(file.readBytes())
        } catch (_: Exception) {
            null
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
private fun QuestionCircleIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawCircle(
            color = tint,
            style = Stroke(width = size.minDimension * 0.09f)
        )

        drawArc(
            color = tint,
            startAngle = -150f,
            sweepAngle = 225f,
            useCenter = false,
            topLeft = Offset(size.width * 0.34f, size.height * 0.25f),
            size = Size(size.width * 0.32f, size.height * 0.30f),
            style = Stroke(width = size.minDimension * 0.09f)
        )

        drawLine(
            color = tint,
            start = Offset(size.width * 0.5f, size.height * 0.55f),
            end = Offset(size.width * 0.5f, size.height * 0.64f),
            strokeWidth = size.minDimension * 0.09f
        )

        drawCircle(
            color = tint,
            radius = size.minDimension * 0.055f,
            center = Offset(size.width * 0.5f, size.height * 0.76f)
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
            color = MaterialTheme.colorScheme.primary,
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
            color = MaterialTheme.colorScheme.primary,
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
    enabled: Boolean = true
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFD8E5FA),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFF26364A)
            )

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled
            )
        }
    }
}
