package com.reid.clash.main.pages

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

data class ProxyNodeItem(
    val name: String,
    val typeLabel: String,
    val delayMs: Long? = null
)

data class ProxyGroupItem(
    val name: String,
    val selectedNode: String,
    val nodes: List<ProxyNodeItem>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProxiesPage(
    refreshTriggerKey: Any = 0,
    hasActiveProfile: Boolean = false,
    activeMode: String = "规则",
    onFetchGroups: (suspend () -> Result<List<ProxyGroupItem>>)? = null,
    onSelectProxy: (suspend (groupName: String, nodeName: String) -> Result<Unit>)? = null,
    onTestGroupDelay: (suspend (groupName: String, nodeNames: List<String>) -> Map<String, Long?>)? = null
) {
    val coroutineScope = rememberCoroutineScope()

    val isGlobalMode = remember(activeMode) {
        activeMode.equals("GLOBAL", ignoreCase = true) || activeMode.contains("全局")
    }

    val fallbackGlobalGroups = remember {
        listOf(
            ProxyGroupItem(
                name = "GLOBAL",
                selectedNode = "DIRECT",
                nodes = listOf(
                    ProxyNodeItem(name = "DIRECT", typeLabel = "Direct"),
                    ProxyNodeItem(name = "REJECT", typeLabel = "Reject")
                )
            )
        )
    }

    var groups by remember {
        mutableStateOf(if (!hasActiveProfile && isGlobalMode) fallbackGlobalGroups else emptyList())
    }
    var isLoading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val selectedMap = remember { mutableStateMapOf<String, String>() }
    val expandedMap = remember { mutableStateMapOf<String, Boolean>() }
    val hideUnavailableMap = remember { mutableStateMapOf<String, Boolean>() }
    val testingGroupSet = remember { mutableStateListOf<String>() }
    val delaysMap = remember { mutableStateMapOf<String, Long?>() }

    fun applyLoadedGroups(loaded: List<ProxyGroupItem>) {
        val (globals, others) = loaded.partition { it.name.equals("GLOBAL", ignoreCase = true) }
        val ordered = globals + others
        groups = ordered

        ordered.forEachIndexed { index, group ->
            if (!selectedMap.containsKey(group.name) || selectedMap[group.name].isNullOrBlank()) {
                selectedMap[group.name] = group.selectedNode
            }
            if (!expandedMap.containsKey(group.name)) {
                expandedMap[group.name] = index == 0
            }
            if (!hideUnavailableMap.containsKey(group.name)) {
                hideUnavailableMap[group.name] = false
            }
            group.nodes.forEach { node ->
                if (node.delayMs != null && !delaysMap.containsKey("${group.name}::${node.name}")) {
                    delaysMap["${group.name}::${node.name}"] = node.delayMs
                }
            }
        }
    }

    suspend fun refreshFromCore(showLoading: Boolean = true) {
        statusMessage = null
        if (!hasActiveProfile) {
            if (isGlobalMode) {
                applyLoadedGroups(fallbackGlobalGroups)
            } else {
                groups = emptyList()
            }
            isLoading = false
            return
        }

        val fetcher = onFetchGroups ?: return
        if (showLoading) isLoading = true
        val result = fetcher()
        isLoading = false
        result
            .onSuccess { loaded ->
                if (loaded.isEmpty() && isGlobalMode) {
                    applyLoadedGroups(fallbackGlobalGroups)
                } else {
                    applyLoadedGroups(loaded)
                }
            }
            .onFailure { err ->
                statusMessage = err.message ?: "无法读取代理组"
            }
    }

    LaunchedEffect(refreshTriggerKey, hasActiveProfile, activeMode, onFetchGroups) {
        refreshFromCore(showLoading = groups.isEmpty())
    }

    val showEmptyGroupBadge = !isLoading && groups.isEmpty()

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFAFBFD))
    ) {
        if (showEmptyGroupBadge) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF56606D)
                ) {
                    Text(
                        text = statusMessage ?: "无代理组",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterLinesIcon(
                        tint = Color(0xFF1D4ED8),
                        modifier = Modifier
                            .size(18.dp)
                            .clickable {
                                coroutineScope.launch { refreshFromCore(showLoading = true) }
                            }
                    )
                }

                groups.forEach { group ->
                    val currentSelected = selectedMap[group.name] ?: group.selectedNode
                    val isExpanded = expandedMap[group.name] ?: true
                    val hideUnavailable = hideUnavailableMap[group.name] ?: false
                    val isTesting = testingGroupSet.contains(group.name)

                    val visibleNodes = remember(group, hideUnavailable, delaysMap.toMap()) {
                        if (!hideUnavailable) {
                            group.nodes
                        } else {
                            group.nodes.filter { node ->
                                val d = delaysMap["${group.name}::${node.name}"] ?: node.delayMs
                                d != null && d >= 0L
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFFD6E3FF),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    expandedMap[group.name] = !isExpanded
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = group.name,
                                        color = Color(0xFF1E56C6),
                                        fontWeight = FontWeight.Normal,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = " > $currentSelected",
                                        color = Color(0xFF1E293B),
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(Modifier.width(12.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                val tester = onTestGroupDelay ?: return@clickable
                                                if (isTesting) return@clickable
                                                expandedMap[group.name] = true
                                                testingGroupSet.add(group.name)
                                                coroutineScope.launch {
                                                    try {
                                                        val results = tester(
                                                            group.name,
                                                            group.nodes.map { it.name }
                                                        )
                                                        results.forEach { (nodeName, ms) ->
                                                            delaysMap["${group.name}::${nodeName}"] = ms
                                                        }
                                                    } finally {
                                                        testingGroupSet.remove(group.name)
                                                    }
                                                }
                                            }
                                    ) {
                                        LightningBoltIcon(
                                            tint = Color(0xFF1E293B),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                hideUnavailableMap[group.name] = !hideUnavailable
                                            }
                                    ) {
                                        EyeSlashIcon(
                                            tint = if (hideUnavailable) Color(0xFF1E56C6) else Color(0xFF1E293B),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                visibleNodes.forEach { node ->
                                    val isSelected = currentSelected.equals(node.name, ignoreCase = true)
                                    val delayMs = delaysMap["${group.name}::${node.name}"] ?: node.delayMs
                                    val displayTitle = when (node.name.uppercase()) {
                                        "DIRECT" -> "Direct"
                                        "REJECT" -> "Reject"
                                        else -> node.name
                                    }

                                    Surface(
                                        onClick = {
                                            val previousSelected = currentSelected
                                            selectedMap[group.name] = node.name
                                            val selector = onSelectProxy ?: return@Surface
                                            coroutineScope.launch {
                                                selector(group.name, node.name)
                                                    .onFailure {
                                                        selectedMap[group.name] = previousSelected
                                                    }
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isSelected) Color(0xFF56606D) else Color(0xFFF8FAFC),
                                        border = if (isSelected) {
                                            null
                                        } else {
                                            BorderStroke(1.dp, Color(0xFFD6E3FF))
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
                                                    text = displayTitle,
                                                    color = if (isSelected) Color.White else Color(0xFF1E293B),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Normal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = node.name,
                                                    color = if (isSelected) Color.White.copy(alpha = 0.9f) else Color(0xFF334155),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Normal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            val accentColor = when {
                                                isSelected -> Color.White
                                                delayMs == null -> Color(0xFF1E56C6)
                                                delayMs < 0L -> Color(0xFFD32F2F)
                                                delayMs <= 150L -> Color(0xFF2E7D32)
                                                else -> Color(0xFFEF6C00)
                                            }

                                            val delayText = when {
                                                isTesting && delayMs == null -> "..."
                                                delayMs == null -> null
                                                delayMs < 0L -> "Timeout"
                                                else -> "${delayMs}ms"
                                            }

                                            if (delayText != null) {
                                                Text(
                                                    text = delayText,
                                                    color = accentColor,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    modifier = Modifier.align(Alignment.BottomEnd)
                                                )
                                            } else {
                                                LightningBoltIcon(
                                                    tint = accentColor,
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
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .width(16.dp)
                .fillMaxHeight()
                .padding(top = 38.dp, bottom = 14.dp, start = 4.dp, end = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        color = Color(0xFFD6E3FF),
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