package com.reid.clash.main.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.reid.clash.platform.PlatformLanguage
import com.reid.clash.platform.ProfileFileManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * 測速任務使用進程級協程作用域：
 * 頁面切換/重組時不會取消正在執行的測速。
 */
private object ProxyTestTaskScope {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val testingGroups = mutableStateListOf<String>()
    val testingNodes = mutableStateListOf<String>()
    val delays = mutableStateMapOf<String, Long?>()
}

private object ProxiesPageCache {
    var groups: List<ProxyGroupItem> = emptyList()
}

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

enum class ProxyResolvedLang {
    ZH_CN,
    ZH_TW,
    EN,
    JA,
    KO
}

private fun detectProxyLang(mode: AppLanguageMode): ProxyResolvedLang {
    return when (mode) {
        AppLanguageMode.ZH_CN -> ProxyResolvedLang.ZH_CN
        AppLanguageMode.ZH_TW -> ProxyResolvedLang.ZH_TW
        AppLanguageMode.EN -> ProxyResolvedLang.EN
        AppLanguageMode.JA -> ProxyResolvedLang.JA
        AppLanguageMode.KO -> ProxyResolvedLang.KO
        AppLanguageMode.AUTO -> {
            when (PlatformLanguage.currentLanguage()) {
                "zh-CN" -> ProxyResolvedLang.ZH_CN
                "zh-TW" -> ProxyResolvedLang.ZH_TW
                "ja" -> ProxyResolvedLang.JA
                "ko" -> ProxyResolvedLang.KO
                else -> ProxyResolvedLang.EN
            }
        }
    }
}

private data class ProxiesStrings(
    val noProxyGroups: String,
    val noProfileHint: String,
    val timeoutLabel: String,
    val directTitle: String,
    val rejectTitle: String,
    val testAction: String,
    val toggleExpandAction: String,
    val refreshAction: String
)

private fun proxiesStringsFor(lang: ProxyResolvedLang): ProxiesStrings {
    return when (lang) {
        ProxyResolvedLang.ZH_TW -> ProxiesStrings(
            noProxyGroups = "無代理群組",
            noProfileHint = "未找到設定，請先在設定頁面新增設定檔",
            timeoutLabel = "逾時",
            directTitle = "直連",
            rejectTitle = "拒絕",
            testAction = "延遲測試",
            toggleExpandAction = "展開或收合節點",
            refreshAction = "重新整理"
        )

        ProxyResolvedLang.EN -> ProxiesStrings(
            noProxyGroups = "No Proxy Groups",
            noProfileHint = "No profile found. Please add a config file in Profiles first.",
            timeoutLabel = "Timeout",
            directTitle = "Direct",
            rejectTitle = "Reject",
            testAction = "Latency Test",
            toggleExpandAction = "Expand or Collapse Nodes",
            refreshAction = "Refresh"
        )

        ProxyResolvedLang.JA -> ProxiesStrings(
            noProxyGroups = "プロキシグループなし",
            noProfileHint = "プロファイルが見つかりません。先にプロファイル画面で設定ファイルを追加してください。",
            timeoutLabel = "タイムアウト",
            directTitle = "ダイレクト",
            rejectTitle = "拒否",
            testAction = "遅延テスト",
            toggleExpandAction = "ノードの展開/折りたたみ",
            refreshAction = "更新"
        )

        ProxyResolvedLang.KO -> ProxiesStrings(
            noProxyGroups = "프록시 그룹 없음",
            noProfileHint = "프로필을 찾을 수 없습니다. 먼저 프로필 화면에서 설정 파일을 추가하세요.",
            timeoutLabel = "시간 초과",
            directTitle = "직접 연결",
            rejectTitle = "차단",
            testAction = "지연 시간 테스트",
            toggleExpandAction = "노드 펼치기/접기",
            refreshAction = "새로고침"
        )

        ProxyResolvedLang.ZH_CN -> ProxiesStrings(
            noProxyGroups = "无代理组",
            noProfileHint = "未找到配置，请先在配置页面添加配置文件",
            timeoutLabel = "Timeout",
            directTitle = "Direct",
            rejectTitle = "Reject",
            testAction = "延迟测速",
            toggleExpandAction = "展开或收合节点",
            refreshAction = "刷新"
        )
    }
}

private object ProxiesDarkPalette {
    val BgCanvas = Color(0xFF141519)
    val CardSurface = Color(0xFF1E2028)
    val CardSurfaceAlt = Color(0xFF1A1C23)
    val ActiveBlue = Color(0xFF005CB8)
    val HeaderSurfaceDark = Color(0xFF1E2A3A)
    val AccentSky = Color(0xFFA6C4F0)
    val AccentLink = Color(0xFF5FA8FF)
    val TextPrimary = Color(0xFFF3F5F8)
    val TextSecondary = Color(0xFFB8C0CC)
    val BorderMuted = Color(0xFF2B2F3B)
    val BorderBlue = Color(0xFF2B6CB0)
    val ScrollTrackDark = Color(0xFF1A1C23)
    val ScrollThumbDark = Color(0xFF334155)
}

@Composable
private fun proxiesColor(light: Color, dark: Color): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) dark else light
}

private fun loadSavedProxySelections(): Map<String, String> {
    val raw = ProfileFileManager.readProxySelections().trim()
    if (!raw.startsWith("{") || !raw.endsWith("}")) {
        return emptyMap()
    }

    val body = raw.substring(1, raw.length - 1).trim()
    if (body.isEmpty()) return emptyMap()

    return runCatching {
        val result = mutableMapOf<String, String>()
        Regex(""""((?:\\.|[^"\\])*)"\s*:\s*"((?:\\.|[^"\\])*)"\s*""".trim())
            .findAll(body)
            .forEach { m ->
                val k = m.groupValues[1]
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\")
                val v = m.groupValues[2]
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\")
                if (k.isNotBlank()) {
                    result[k] = v
                }
            }
        result
    }.getOrDefault(emptyMap())
}

private fun saveProxySelections(selections: Map<String, String>) {
    runCatching {
        val jsonEntries = selections.entries.joinToString(",\n") { (k, v) ->
            val ek = k.replace("\\", "\\\\").replace("\"", "\\\"")
            val ev = v.replace("\\", "\\\\").replace("\"", "\\\"")
            """  "$ek": "$ev""""
        }
        ProfileFileManager.writeProxySelections("{\n$jsonEntries\n}\n")
    }
}

private fun computeColumns(
    availableWidth: Dp,
    spacing: Dp,
    minCardWidth: Dp,
    maxColumns: Int = 6
): Int {
    if (availableWidth <= 0.dp) return 1
    return (((availableWidth + spacing) / (minCardWidth + spacing)).toInt()).coerceIn(1, maxColumns)
}

@Composable
fun ProxiesPage(
    refreshTriggerKey: Any = 0,
    hasActiveProfile: Boolean = false,
    activeMode: String = "规则",
    languageMode: AppLanguageMode = AppLanguageMode.AUTO,
    onFetchGroups: (suspend () -> Result<List<ProxyGroupItem>>)? = null,
    onSelectProxy: (suspend (groupName: String, nodeName: String) -> Result<Unit>)? = null,
    onTestGroupDelay: (suspend (groupName: String, nodeNames: List<String>) -> Map<String, Long?>)? = null
) {
    val resolvedLang = remember(languageMode) { detectProxyLang(languageMode) }
    val strings = remember(resolvedLang) { proxiesStringsFor(resolvedLang) }
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val statusBarTopPx = with(density) { statusBarTop.toPx() }

    val isGlobalMode = remember(activeMode) {
        activeMode.equals("GLOBAL", ignoreCase = true) ||
                activeMode.contains("全局") ||
                activeMode.contains("全域")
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

    var groups by remember { mutableStateOf(ProxiesPageCache.groups) }
    var isLoading by remember { mutableStateOf(ProxiesPageCache.groups.isEmpty()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var selectedMap by rememberSaveable { mutableStateOf(emptyMap<String, String>()) }
    var expandedMap by rememberSaveable { mutableStateOf(emptyMap<String, Boolean>()) }
    var delaysMap by rememberSaveable { mutableStateOf(emptyMap<String, Long?>()) }
    var hiddenGroups by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var showGroupDrawer by rememberSaveable { mutableStateOf(false) }

    val testingGroupSet = remember { mutableStateListOf<String>() }
    val testingNodeSet = remember { mutableStateListOf<String>() }

    LaunchedEffect(Unit) {
        val saved = withContext(Dispatchers.Default) { loadSavedProxySelections() }
        if (saved.isNotEmpty()) {
            selectedMap = saved + selectedMap
        }
    }

    fun processGroups(loaded: List<ProxyGroupItem>): List<ProxyGroupItem> {
        var result = loaded
        if (isGlobalMode) {
            if (result.none { it.name.equals("GLOBAL", ignoreCase = true) }) {
                val allNodes = result.flatMap { it.nodes }.distinctBy { it.name }
                if (allNodes.isNotEmpty()) {
                    val globalGroup = ProxyGroupItem(
                        name = "GLOBAL",
                        selectedNode = allNodes.first().name,
                        nodes = allNodes
                    )
                    result = listOf(globalGroup) + result
                }
            } else {
                val (globals, others) = result.partition { it.name.equals("GLOBAL", ignoreCase = true) }
                result = globals + others
            }
        } else {
            result = result.filter { !it.name.equals("GLOBAL", ignoreCase = true) }
        }
        return result
    }

    fun applyLoadedGroups(loaded: List<ProxyGroupItem>) {
        val ordered = processGroups(loaded)
        groups = ordered
        ProxiesPageCache.groups = ordered


        val nextSelected = selectedMap.toMutableMap()
        val nextExpanded = expandedMap.toMutableMap()
        val nextDelays = delaysMap.toMutableMap()

        ordered.forEachIndexed { index, group ->
            if (!nextSelected.containsKey(group.name) || nextSelected[group.name].isNullOrBlank()) {
                nextSelected[group.name] = group.selectedNode
            }
            if (!nextExpanded.containsKey(group.name)) {
                nextExpanded[group.name] = if (isGlobalMode) {
                    group.name.equals("GLOBAL", ignoreCase = true)
                } else {
                    index == 0
                }
            }
            group.nodes.forEach { node ->
                val delayKey = "${group.name}::${node.name}"
                if (node.delayMs != null && !nextDelays.containsKey(delayKey)) {
                    nextDelays[delayKey] = node.delayMs
                }
            }
        }

        selectedMap = nextSelected
        expandedMap = nextExpanded
        delaysMap = nextDelays
    }

    suspend fun refreshFromCore(showLoading: Boolean = true) {
        statusMessage = null
        if (showLoading && groups.isEmpty()) {
            isLoading = true
        }

        var hasLocalData = false

        val localGroups = withContext(Dispatchers.Default) {
            val yamlText = ProfileFileManager.readActiveConfig()
            if (yamlText.isNullOrBlank()) {
                emptyList()
            } else {
                parseProxyGroupsFromYaml(yamlText)
            }
        }

        if (localGroups.isNotEmpty()) {
            applyLoadedGroups(localGroups)
            hasLocalData = true
            isLoading = false
        }

        val fetcher = onFetchGroups
        if (fetcher != null && hasActiveProfile) {
            val result = fetcher()
            if (result.isSuccess) {
                val loaded = result.getOrNull().orEmpty()
                if (loaded.isNotEmpty()) {
                    applyLoadedGroups(loaded)
                }
            } else {
                if (!hasLocalData && statusMessage == null) {
                    statusMessage = result.exceptionOrNull()?.message
                }
            }
        }

        if (groups.isEmpty()) {
            if (isGlobalMode) {
                applyLoadedGroups(fallbackGlobalGroups)
            } else {
                if (statusMessage == null) {
                    statusMessage = strings.noProfileHint
                }
            }
        }
        isLoading = false
    }

    LaunchedEffect(refreshTriggerKey, hasActiveProfile, activeMode) {
        refreshFromCore(showLoading = groups.isEmpty())
    }

    val visibleGroups by remember(groups, hiddenGroups) {
        derivedStateOf { groups.filter { it.name !in hiddenGroups } }
    }

    val showEmptyGroupBadge = !isLoading && visibleGroups.isEmpty()
    val scrollState = rememberScrollState()

    var isDraggingScrollbar by remember { mutableStateOf(false) }
    var scrollbarHeightPx by remember { mutableIntStateOf(1) }

    val groupHeaderWindowPositions = remember { mutableStateMapOf<String, Float>() }
    val groupHeaderWindowBounds = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    val groupNodeWindowBounds = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    var containerTopY by remember { mutableStateOf(0f) }

    var columns by remember { mutableIntStateOf(1) }

    val currentStickyGroup by remember {
        derivedStateOf {
            val threshold = containerTopY + statusBarTopPx + 52f
            visibleGroups
                .filter { group -> expandedMap[group.name] == true }
                .filter { group ->
                    val headerY = groupHeaderWindowPositions[group.name]
                    val headerBounds = groupHeaderWindowBounds[group.name]
                    val nodeBounds = groupNodeWindowBounds[group.name]
                    headerY != null &&
                            headerBounds != null &&
                            nodeBounds != null &&
                            headerBounds.second <= containerTopY + statusBarTopPx + 12f &&
                            nodeBounds.second > threshold
                }
                .maxByOrNull { group -> groupHeaderWindowPositions[group.name] ?: Float.NEGATIVE_INFINITY }
                ?.name
        }
    }

    val pageBgColor = proxiesColor(Color(0xFFFAFBFD), ProxiesDarkPalette.BgCanvas)
    val selectedNodeBg = proxiesColor(Color(0xFF56606D), ProxiesDarkPalette.ActiveBlue)
    val unselectedNodeBg = proxiesColor(Color(0xFFF8FAFC), ProxiesDarkPalette.CardSurface)
    val unselectedNodeBorder = proxiesColor(Color(0xFFD6E3FF), ProxiesDarkPalette.BorderMuted)
    val nodePrimaryText = proxiesColor(Color(0xFF1E293B), ProxiesDarkPalette.TextPrimary)
    val nodeSecondaryText = proxiesColor(Color(0xFF334155), ProxiesDarkPalette.TextSecondary)
    val nodeAccentColor = proxiesColor(Color(0xFF1E56C6), ProxiesDarkPalette.AccentLink)
    val refreshIconTint = proxiesColor(Color(0xFF1D4ED8), ProxiesDarkPalette.AccentLink)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBgColor)
    ) {
        if (showEmptyGroupBadge) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(top = statusBarTop),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = proxiesColor(Color(0xFF56606D), ProxiesDarkPalette.CardSurface),
                    border = BorderStroke(
                        1.dp,
                        proxiesColor(Color.Transparent, ProxiesDarkPalette.BorderMuted)
                    )
                ) {
                    Text(
                        text = statusMessage ?: strings.noProxyGroups,
                        color = proxiesColor(Color.White, ProxiesDarkPalette.TextPrimary),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onGloballyPositioned { coords ->
                        val nextTop = coords.positionInWindow().y
                        if (abs(nextTop - containerTopY) > 2f) {
                            containerTopY = nextTop
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .align(Alignment.TopCenter)
                ) {
                    val spacing = 8.dp
                    val minCardWidth = 136.dp

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(
                                start = 14.dp,
                                end = 8.dp,
                                top = statusBarTop + 12.dp,
                                bottom = 20.dp
                            )
                            .onSizeChanged { size ->
                                val wDp = with(density) { size.width.toDp() }
                                val nextCols = computeColumns(
                                    availableWidth = wDp,
                                    spacing = spacing,
                                    minCardWidth = minCardWidth,
                                    maxColumns = 6
                                )
                                if (nextCols != columns) {
                                    columns = nextCols
                                }
                            },
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        visibleGroups.forEach { group ->
                            val currentSelected = selectedMap[group.name] ?: group.selectedNode
                            val isExpanded = expandedMap[group.name] ?: true
                            val isTesting = testingGroupSet.contains(group.name)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { coords ->
                                        val y = coords.positionInWindow().y
                                        val prev = groupHeaderWindowPositions[group.name]
                                        if (prev == null || abs(y - prev) > 2f) {
                                            groupHeaderWindowPositions[group.name] = y
                                        }
                                    },
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier.onGloballyPositioned { coords ->
                                        val top = coords.positionInWindow().y
                                        val bottom = top + coords.size.height
                                        val prev = groupHeaderWindowBounds[group.name]
                                        if (
                                            prev == null ||
                                            abs(top - prev.first) > 2f ||
                                            abs(bottom - prev.second) > 2f
                                        ) {
                                            groupHeaderWindowBounds[group.name] = top to bottom
                                        }
                                    }
                                ) {
                                    GroupHeader(
                                        group = group,
                                        currentSelected = currentSelected,
                                        isExpanded = isExpanded,
                                        testContentDescription = strings.testAction,
                                        expandContentDescription = strings.toggleExpandAction,
                                        onToggleExpand = {
                                            expandedMap = expandedMap.toMutableMap().apply {
                                                this[group.name] = !isExpanded
                                            }
                                        },
                                        onTestGroup = {
                                            val tester = onTestGroupDelay ?: return@GroupHeader
                                            if (isTesting) return@GroupHeader
                                            testingGroupSet.add(group.name)
                                            ProxyTestTaskScope.scope.launch {
                                                try {
                                                    val results = tester(group.name, group.nodes.map { it.name })
                                                    delaysMap = delaysMap.toMutableMap().apply {
                                                        results.forEach { (nodeName, ms) ->
                                                            this["${group.name}::$nodeName"] = ms
                                                        }
                                                    }
                                                } finally {
                                                    testingGroupSet.remove(group.name)
                                                }
                                            }
                                        }
                                    )
                                }

                                AnimatedVisibility(visible = isExpanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onGloballyPositioned { coords ->
                                                val top = coords.positionInWindow().y
                                                val bottom = top + coords.size.height
                                                val prev = groupNodeWindowBounds[group.name]
                                                if (
                                                    prev == null ||
                                                    abs(top - prev.first) > 2f ||
                                                    abs(bottom - prev.second) > 2f
                                                ) {
                                                    groupNodeWindowBounds[group.name] = top to bottom
                                                }
                                            },
                                        verticalArrangement = Arrangement.spacedBy(spacing)
                                    ) {
                                        val rows = group.nodes.chunked(columns.coerceAtLeast(1))
                                        rows.forEach { rowNodes ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(spacing)
                                            ) {
                                                rowNodes.forEach { node ->
                                                    val isSelected =
                                                        currentSelected.equals(node.name, ignoreCase = true)
                                                    val delayMs =
                                                        delaysMap["${group.name}::${node.name}"] ?: node.delayMs
                                                    val displayTitle = when (node.name.uppercase()) {
                                                        "DIRECT" -> strings.directTitle
                                                        "REJECT" -> strings.rejectTitle
                                                        else -> node.name
                                                    }

                                                    Surface(
                                                        onClick = {
                                                            val updatedMap = selectedMap.toMutableMap().apply {
                                                                this[group.name] = node.name
                                                            }
                                                            selectedMap = updatedMap
                                                            coroutineScope.launch(Dispatchers.IO) {
                                                                saveProxySelections(updatedMap)
                                                            }
                                                            val selector = onSelectProxy
                                                            if (selector != null) {
                                                                coroutineScope.launch {
                                                                    runCatching { selector(group.name, node.name) }
                                                                }
                                                            }
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = if (isSelected) selectedNodeBg else unselectedNodeBg,
                                                        border = if (isSelected) {
                                                            BorderStroke(
                                                                1.dp,
                                                                proxiesColor(
                                                                    Color.Transparent,
                                                                    ProxiesDarkPalette.BorderBlue
                                                                )
                                                            )
                                                        } else {
                                                            BorderStroke(1.dp, unselectedNodeBorder)
                                                        },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(104.dp)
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
                                                                    color = if (isSelected) Color.White else nodePrimaryText,
                                                                    style = MaterialTheme.typography.titleMedium,
                                                                    fontWeight = FontWeight.Normal,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Spacer(Modifier.height(4.dp))
                                                                Text(
                                                                    text = node.name,
                                                                    color = if (isSelected) {
                                                                        Color.White.copy(alpha = 0.9f)
                                                                    } else {
                                                                        nodeSecondaryText
                                                                    },
                                                                    style = MaterialTheme.typography.labelLarge,
                                                                    fontWeight = FontWeight.Normal,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }

                                                            val accentColor =
                                                                if (isSelected) Color.White else nodeAccentColor
                                                            val nodeKey = "${group.name}::${node.name}"

                                                            val delayText = when {
                                                                testingNodeSet.contains(nodeKey) -> "..."
                                                                isTesting && delayMs == null -> "..."
                                                                delayMs == null -> null
                                                                delayMs < 0L -> strings.timeoutLabel
                                                                else -> "${delayMs}ms"
                                                            }

                                                            if (delayText != null) {
                                                                Text(
                                                                    text = delayText,
                                                                    color = accentColor,
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    fontWeight = FontWeight.Medium,
                                                                    modifier = Modifier.align(Alignment.BottomStart)
                                                                )
                                                            }

                                                            Box(
                                                                contentAlignment = Alignment.Center,
                                                                modifier = Modifier
                                                                    .align(Alignment.BottomEnd)
                                                                    .size(28.dp)
                                                                    .clip(CircleShape)
                                                                    .clickable {
                                                                        val tester =
                                                                            onTestGroupDelay ?: return@clickable
                                                                        if (testingNodeSet.contains(nodeKey)) return@clickable
                                                                        testingNodeSet.add(nodeKey)
                                                                        ProxyTestTaskScope.scope.launch {
                                                                            try {
                                                                                val results = tester(
                                                                                    group.name,
                                                                                    listOf(node.name)
                                                                                )
                                                                                delaysMap =
                                                                                    delaysMap.toMutableMap().apply {
                                                                                        this[nodeKey] =
                                                                                            results[node.name]
                                                                                    }
                                                                            } finally {
                                                                                testingNodeSet.remove(nodeKey)
                                                                            }
                                                                        }
                                                                    }
                                                            ) {
                                                                LightningBoltIcon(
                                                                    tint = accentColor,
                                                                    modifier = Modifier.size(17.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                val missing = columns - rowNodes.size
                                                if (missing > 0) {
                                                    repeat(missing) {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val stickyGroup = visibleGroups.find { it.name == currentStickyGroup }
                    if (stickyGroup != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = 14.dp,
                                    end = 8.dp,
                                    top = statusBarTop + 12.dp
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(pageBgColor)
                                    .padding(bottom = 4.dp)
                            ) {
                                GroupHeader(
                                    group = stickyGroup,
                                    currentSelected = selectedMap[stickyGroup.name] ?: stickyGroup.selectedNode,
                                    isExpanded = expandedMap[stickyGroup.name] ?: true,
                                    testContentDescription = strings.testAction,
                                    expandContentDescription = strings.toggleExpandAction,
                                    onToggleExpand = {
                                        expandedMap = expandedMap.toMutableMap().apply {
                                            this[stickyGroup.name] = !(expandedMap[stickyGroup.name] ?: true)
                                        }
                                    },
                                    onTestGroup = {
                                        val tester = onTestGroupDelay ?: return@GroupHeader
                                        val isTesting = testingGroupSet.contains(stickyGroup.name)
                                        if (isTesting) return@GroupHeader
                                        testingGroupSet.add(stickyGroup.name)
                                        ProxyTestTaskScope.scope.launch {
                                            try {
                                                val results = tester(
                                                    stickyGroup.name,
                                                    stickyGroup.nodes.map { it.name }
                                                )
                                                delaysMap = delaysMap.toMutableMap().apply {
                                                    results.forEach { (nodeName, ms) ->
                                                        this["${stickyGroup.name}::$nodeName"] = ms
                                                    }
                                                }
                                            } finally {
                                                testingGroupSet.remove(stickyGroup.name)
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        val trackDefault = proxiesColor(Color(0xFFF1F5F9), ProxiesDarkPalette.ScrollTrackDark)
        val trackActive = proxiesColor(Color(0xFFE0EAFF), ProxiesDarkPalette.CardSurface)
        val thumbDefault = proxiesColor(Color(0xFFBFD2FF), ProxiesDarkPalette.ScrollThumbDark)
        val thumbActive = proxiesColor(Color(0xFF1E56C6), ProxiesDarkPalette.AccentLink)

        // 右侧固定栏：顶部常驻唯一三条线按钮，下方为滚动条
        Column(
            modifier = Modifier
                .width(36.dp)
                .fillMaxHeight()
                .padding(top = statusBarTop + 12.dp, bottom = 14.dp, end = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { showGroupDrawer = !showGroupDrawer }
                ) {
                    FilterLinesIcon(
                        tint = refreshIconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (showGroupDrawer) {
                    Popup(
                        alignment = Alignment.TopEnd,
                        onDismissRequest = { showGroupDrawer = false },
                        properties = PopupProperties(focusable = true)
                    ) {
                        Surface(
                            modifier = Modifier
                                .padding(top = 34.dp, end = 4.dp)
                                .widthIn(min = 230.dp, max = 300.dp)
                                .heightIn(max = 420.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = proxiesColor(Color.White, ProxiesDarkPalette.CardSurface),
                            border = BorderStroke(
                                1.dp,
                                proxiesColor(Color(0xFFD6E3FF), ProxiesDarkPalette.BorderMuted)
                            ),
                            shadowElevation = 8.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showGroupDrawer = false
                                            coroutineScope.launch {
                                                refreshFromCore(showLoading = true)
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = strings.refreshAction,
                                        color = refreshIconTint,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                HorizontalDivider(
                                    color = proxiesColor(
                                        Color(0xFFE2E8F0),
                                        ProxiesDarkPalette.BorderMuted
                                    )
                                )

                                groups.forEach { group ->
                                    val isHidden = group.name in hiddenGroups
                                    val isExpanded = expandedMap[group.name] ?: true
                                    val activeRowBg = proxiesColor(
                                        Color(0xFF56606D),
                                        ProxiesDarkPalette.HeaderSurfaceDark
                                    )
                                    val rowTextColor = if (!isHidden && isExpanded) {
                                        Color.White
                                    } else {
                                        nodePrimaryText
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                if (!isHidden && isExpanded) activeRowBg else Color.Transparent
                                            )
                                            .clickable {
                                                if (isHidden) {
                                                    hiddenGroups = hiddenGroups - group.name
                                                    expandedMap = expandedMap.toMutableMap().apply {
                                                        this[group.name] = true
                                                    }
                                                } else {
                                                    expandedMap = expandedMap.toMutableMap().apply {
                                                        this[group.name] = !isExpanded
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = group.name,
                                            color = rowTextColor,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )

                                        Spacer(Modifier.width(12.dp))

                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    hiddenGroups = if (isHidden) {
                                                        hiddenGroups - group.name
                                                    } else {
                                                        hiddenGroups + group.name
                                                    }
                                                }
                                        ) {
                                            EyeIcon(
                                                tint = if (!isHidden && isExpanded) {
                                                    Color.White
                                                } else {
                                                    nodeSecondaryText
                                                },
                                                isOff = isHidden,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Canvas(
                modifier = Modifier
                    .width(12.dp)
                    .weight(1f)
                    .onSizeChanged { scrollbarHeightPx = it.height.coerceAtLeast(1) }
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState { dragAmount ->
                            val maxScroll = scrollState.maxValue
                            if (maxScroll > 0 && scrollbarHeightPx > 0) {
                                coroutineScope.launch {
                                    val next = (
                                            scrollState.value +
                                                    dragAmount * maxScroll / scrollbarHeightPx
                                            ).toInt().coerceIn(0, maxScroll)
                                    scrollState.scrollTo(next)
                                }
                            }
                        },
                        onDragStarted = { isDraggingScrollbar = true },
                        onDragStopped = { isDraggingScrollbar = false }
                    )
            ) {
                val trackColor = if (isDraggingScrollbar) trackActive else trackDefault
                val thumbColor = if (isDraggingScrollbar) thumbActive else thumbDefault

                drawRoundRect(
                    color = trackColor,
                    cornerRadius = CornerRadius(size.width / 2f)
                )

                if (scrollState.maxValue > 0) {
                    val viewport = scrollState.viewportSize.toFloat().coerceAtLeast(1f)
                    val content = viewport + scrollState.maxValue
                    val thumbHeight = (size.height * viewport / content)
                        .coerceAtLeast(32.dp.toPx())
                        .coerceAtMost(size.height)
                    val travel = (size.height - thumbHeight).coerceAtLeast(0f)
                    val progress = scrollState.value.toFloat() / scrollState.maxValue.toFloat()
                    drawRoundRect(
                        color = thumbColor,
                        topLeft = Offset(0f, travel * progress),
                        size = Size(size.width, thumbHeight),
                        cornerRadius = CornerRadius(size.width / 2f)
                    )
                } else {
                    drawRoundRect(
                        color = thumbColor,
                        cornerRadius = CornerRadius(size.width / 2f)
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupHeader(
    group: ProxyGroupItem,
    currentSelected: String,
    isExpanded: Boolean,
    testContentDescription: String,
    expandContentDescription: String,
    onToggleExpand: () -> Unit,
    onTestGroup: () -> Unit
) {
    val headerBg = proxiesColor(Color(0xFFD6E3FF), ProxiesDarkPalette.HeaderSurfaceDark)
    val headerBorder = proxiesColor(Color.Transparent, ProxiesDarkPalette.BorderMuted)
    val groupNameColor = proxiesColor(Color(0xFF1E56C6), ProxiesDarkPalette.AccentLink)
    val selectedLabelColor = proxiesColor(Color(0xFF1E293B), ProxiesDarkPalette.TextPrimary)
    val iconTint = proxiesColor(Color(0xFF1E293B), ProxiesDarkPalette.AccentSky)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = headerBg,
        border = BorderStroke(1.dp, headerBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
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
                    color = groupNameColor,
                    fontWeight = FontWeight.Normal,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = " > $currentSelected",
                    color = selectedLabelColor,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { onTestGroup() }
                ) {
                    LightningBoltIcon(
                        tint = iconTint,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { onToggleExpand() }
                ) {
                    EyeIcon(
                        tint = iconTint,
                        isOff = isExpanded,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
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
            moveTo(w * 0.38f, h * 0.05f)
            lineTo(w * 0.82f, h * 0.05f)
            lineTo(w * 0.54f, h * 0.44f)
            lineTo(w * 0.80f, h * 0.44f)
            lineTo(w * 0.28f, h * 0.95f)
            lineTo(w * 0.46f, h * 0.56f)
            lineTo(w * 0.20f, h * 0.56f)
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
private fun EyeIcon(
    tint: Color,
    isOff: Boolean = false,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val eyePath = Path().apply {
            moveTo(w * 0.08f, h * 0.50f)
            cubicTo(w * 0.28f, h * 0.15f, w * 0.72f, h * 0.15f, w * 0.92f, h * 0.50f)
            cubicTo(w * 0.72f, h * 0.85f, w * 0.28f, h * 0.85f, w * 0.08f, h * 0.50f)
            close()
        }
        drawPath(
            path = eyePath,
            color = tint,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        drawCircle(
            color = tint,
            radius = w * 0.18f,
            center = Offset(w * 0.50f, h * 0.50f)
        )

        if (isOff) {
            drawLine(
                color = tint,
                start = Offset(w * 0.18f, h * 0.18f),
                end = Offset(w * 0.82f, h * 0.82f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}