package com.reid.clash.main.pages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class ProxyNodeItem(
    val title: String,
    val subtitle: String,
    val testedDelayText: String? = null,
    val isHidden: Boolean = false
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProxiesPage() {
    var selectedNode by remember { mutableStateOf("Direct") }
    var hideUnavailable by remember { mutableStateOf(false) }
    var isTestingDelay by remember { mutableStateOf(false) }

    val nodes = remember {
        mutableStateListOf(
            ProxyNodeItem("Direct", "DIRECT"),
            ProxyNodeItem("Reject", "REJECT")
        )
    }

    val visibleNodes = if (hideUnavailable) {
        nodes.filter { !it.isHidden }
    } else {
        nodes.toList()
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 顶部策略组标题栏 + 右上角紧凑图标
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    FilterLinesIcon(
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 6.dp)
                            .size(16.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "GLOBAL",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = " > $selectedNode",
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        isTestingDelay = !isTestingDelay
                                        for (i in nodes.indices) {
                                            nodes[i] = nodes[i].copy(
                                                testedDelayText = if (isTestingDelay) "12ms" else null
                                            )
                                        }
                                    }
                            ) {
                                LightningBoltIcon(
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable { hideUnavailable = !hideUnavailable }
                            ) {
                                EyeSlashIcon(
                                    tint = if (hideUnavailable) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 节点卡片网格
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                visibleNodes.forEach { node ->
                    val isSelected = selectedNode == node.title
                    Surface(
                        onClick = { selectedNode = node.title },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) Color(0xFF56606D) else MaterialTheme.colorScheme.surface,
                        border = if (isSelected) {
                            null
                        } else {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primaryContainer)
                        },
                        modifier = Modifier
                            .width(176.dp)
                            .height(94.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(
                                modifier = Modifier.align(Alignment.TopStart)
                            ) {
                                Text(
                                    text = node.title,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Normal
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = node.subtitle,
                                    color = if (isSelected) {
                                        Color.White.copy(alpha = 0.9f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            val boltTint = if (isSelected) {
                                Color.White
                            } else {
                                MaterialTheme.colorScheme.primary
                            }

                            if (node.testedDelayText != null) {
                                Text(
                                    text = node.testedDelayText,
                                    color = boltTint,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.align(Alignment.BottomEnd)
                                )
                            } else {
                                LightningBoltIcon(
                                    tint = boltTint,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 右侧细滚动条轨道
        Box(
            modifier = Modifier
                .width(14.dp)
                .fillMaxHeight()
                .padding(top = 34.dp, bottom = 14.dp, start = 4.dp, end = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(99.dp)
                    )
            )
        }
    }
}

@Composable
private fun LightningBoltIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bolt = Path().apply {
            moveTo(w * 0.58f, h * 0.06f)
            lineTo(w * 0.18f, h * 0.56f)
            lineTo(w * 0.48f, h * 0.56f)
            lineTo(w * 0.42f, h * 0.94f)
            lineTo(w * 0.82f, h * 0.44f)
            lineTo(w * 0.52f, h * 0.44f)
            close()
        }
        drawPath(path = bolt, color = tint)
    }
}

@Composable
private fun FilterLinesIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = h * 0.14f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.1f, h * 0.2f), Offset(w * 0.9f, h * 0.2f), stroke.width, stroke.cap)
        drawLine(tint, Offset(w * 0.25f, h * 0.5f), Offset(w * 0.75f, h * 0.5f), stroke.width, stroke.cap)
        drawLine(tint, Offset(w * 0.4f, h * 0.8f), Offset(w * 0.6f, h * 0.8f), stroke.width, stroke.cap)
    }
}

@Composable
private fun EyeSlashIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round)

        drawOval(
            color = tint,
            topLeft = Offset(w * 0.1f, h * 0.26f),
            size = Size(w * 0.8f, h * 0.48f),
            style = stroke
        )
        drawCircle(
            color = tint,
            radius = w * 0.11f,
            center = Offset(w * 0.5f, h * 0.5f)
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.18f, h * 0.18f),
            end = Offset(w * 0.82f, h * 0.82f),
            strokeWidth = w * 0.1f,
            cap = StrokeCap.Round
        )
    }
}