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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 测速任务使用进程级协程作用域：
 * 页面切换/重组时不会取消正在执行的测速。
 */
private object ProxyTestTaskScope {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val testingGroups = mutableStateListOf<String>()
    val testingNodes = mutableStateListOf<String>()
    val delays = mutableStateMapOf<String, Long?>()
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

private enum class ProxyResolvedLang {
    ZH_CN,
    ZH_TW,
    EN,
    JA,
    KO
}

private fun detectProxyLang(mode: AppLanguageMode): ProxyResolvedLang {
    val locale = mode.resolveLocale()
    val lang = locale.language.lowercase()
    val country = locale.country.uppercase()
    val script = locale.script.uppercase()

    return when {
        lang == "zh" && (
                country == "TW" ||
                        country == "HK" ||
                        country == "MO" ||
                        script == "HANT"
                ) -> ProxyResolvedLang.ZH_TW

        lang == "zh" -> ProxyResolvedLang.ZH_CN
        lang == "ja" -> ProxyResolvedLang.JA
        lang == "ko" -> ProxyResolvedLang.KO
        else -> ProxyResolvedLang.EN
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
    val file = File(resolveCoreCfgDir(), "proxy-selection.json")

    if (!file.exists() || !file.isFile) return emptyMap()

    return runCatching {
        val raw = file.readText().trim()

        if (!raw.startsWith("{") || !raw.endsWith("}")) {
            return emptyMap()
        }

        val body = raw.substring(1, raw.length - 1).trim()

        if (body.isEmpty()) return emptyMap()

        val result = mutableMapOf<String, String>()

        Regex(""""((?:\\.|[^"\\])*)"\s*:\s*"((?:\\.|[^"\\])*)"""")
            .findAll(body)
            .forEach { m ->
                val k = m.groupValues[1]
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\")

                val v = m.groupValues[2]
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\")

                if (k.isNotBlank()) result[k] = v
            }

        result
    }.getOrDefault(emptyMap())
}

private fun saveProxySelections(selections: Map<String, String>) {
    runCatching {
        val file = File(resolveCoreCfgDir(), "proxy-selection.json")

        file.parentFile?.mkdirs()

        val jsonEntries = selections.entries.joinToString(",\n") { (k, v) ->
            val ek = k.replace("\\", "\\\\").replace("\"", "\\\"")
            val ev = v.replace("\\", "\\\\").replace("\"", "\\\"")
            """  "$ek": "$ev""""
        }

        file.writeText("{\n$jsonEntries\n}\n")
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
    val resolvedLang = remember(languageMode) {
        detectProxyLang(languageMode)
    }

    val strings = remember(resolvedLang) {
        proxiesStringsFor(resolvedLang)
    }

    val coroutineScope = rememberCoroutineScope()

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

    var groups by remember {
        mutableStateOf(emptyList<ProxyGroupItem>())
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var statusMessage by remember {
        mutableStateOf<String?>(null)
    }

    var selectedMap by rememberSaveable {
        mutableStateOf(emptyMap<String, String>())
    }

    var expandedMap by rememberSaveable {
        mutableStateOf(emptyMap<String, Boolean>())
    }

    var delaysMap by rememberSaveable {
        mutableStateOf(emptyMap<String, Long?>())
    }

    val testingGroupSet = remember {
        mutableStateListOf<String>()
    }

    val testingNodeSet = remember {
        mutableStateListOf<String>()
    }

    LaunchedEffect(Unit) {
        val saved = withContext(Dispatchers.IO) {
            loadSavedProxySelections()
        }

        if (saved.isNotEmpty()) {
            selectedMap = saved + selectedMap
        }
    }

    fun processGroups(
        loaded: List<ProxyGroupItem>
    ): List<ProxyGroupItem> {
        var result = loaded

        if (isGlobalMode) {
            if (result.none {
                    it.name.equals("GLOBAL", ignoreCase = true)
                }
            ) {
                val allNodes = result
                    .flatMap { it.nodes }
                    .distinctBy { it.name }

                if (allNodes.isNotEmpty()) {
                    val globalGroup = ProxyGroupItem(
                        name = "GLOBAL",
                        selectedNode = allNodes.first().name,
                        nodes = allNodes
                    )

                    result = listOf(globalGroup) + result
                }
            } else {
                val (globals, others) = result.partition {
                    it.name.equals("GLOBAL", ignoreCase = true)
                }

                result = globals + others
            }
        } else {
            result = result.filter {
                !it.name.equals("GLOBAL", ignoreCase = true)
            }
        }

        return result
    }

    fun applyLoadedGroups(loaded: List<ProxyGroupItem>) {
        val ordered = processGroups(loaded)

        groups = ordered

        val nextSelected = selectedMap.toMutableMap()
        val nextExpanded = expandedMap.toMutableMap()

        ordered.forEachIndexed { index, group ->

            if (
                !nextSelected.containsKey(group.name) ||
                nextSelected[group.name].isNullOrBlank()
            ) {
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
                if (
                    node.delayMs != null &&
                    !delaysMap.containsKey("${group.name}::${node.name}")
                ) {
                    delaysMap = delaysMap.toMutableMap().apply {
                        this["${group.name}::${node.name}"] = node.delayMs
                    }
                }
            }
        }

        selectedMap = nextSelected
        expandedMap = nextExpanded
    }

    suspend fun refreshFromCore(showLoading: Boolean = true) {
        statusMessage = null

        if (showLoading && groups.isEmpty()) {
            isLoading = true
        }

        var hasLocalData = false

        val localConfigFile = File(
            resolveCoreCfgDir(),
            "config.yaml"
        )

        if (localConfigFile.exists()) {
            val localGroups = parseProxyGroupsFromYamlFile(localConfigFile)

            if (localGroups.isNotEmpty()) {
                applyLoadedGroups(localGroups)
                hasLocalData = true
                isLoading = false
            }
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

    val showEmptyGroupBadge = !isLoading && groups.isEmpty()

    val scrollState = rememberScrollState()

    var isDraggingScrollbar by remember {
        mutableStateOf(false)
    }

    var scrollbarHeightPx by remember {
        mutableIntStateOf(1)
    }

    val groupHeaderWindowPositions = remember {
        mutableStateMapOf<String, Float>()
    }

    val groupHeaderWindowBounds = remember {
        mutableStateMapOf<String, Pair<Float, Float>>()
    }

    val groupNodeWindowBounds = remember {
        mutableStateMapOf<String, Pair<Float, Float>>()
    }

    var containerTopY by remember {
        mutableStateOf(0f)
    }

    val currentStickyGroup by remember {
        derivedStateOf {
            val threshold = containerTopY + 52f

            groups
                .filter { group ->
                    expandedMap[group.name] == true
                }
                .filter { group ->

                    val headerY = groupHeaderWindowPositions[group.name]
                    val headerBounds = groupHeaderWindowBounds[group.name]
                    val nodeBounds = groupNodeWindowBounds[group.name]

                    headerY != null &&
                            headerBounds != null &&
                            nodeBounds != null &&
                            headerBounds.second <= containerTopY + 12f &&
                            nodeBounds.second > threshold
                }
                .maxByOrNull { group ->
                    groupHeaderWindowPositions[group.name]
                        ?: Float.NEGATIVE_INFINITY
                }
                ?.name
        }
    }

    val pageBgColor = proxiesColor(
        Color(0xFFFAFBFD),
        ProxiesDarkPalette.BgCanvas
    )

    val selectedNodeBg = proxiesColor(
        Color(0xFF56606D),
        ProxiesDarkPalette.ActiveBlue
    )

    val unselectedNodeBg = proxiesColor(
        Color(0xFFF8FAFC),
        ProxiesDarkPalette.CardSurface
    )

    val unselectedNodeBorder = proxiesColor(
        Color(0xFFD6E3FF),
        ProxiesDarkPalette.BorderMuted
    )

    val nodePrimaryText = proxiesColor(
        Color(0xFF1E293B),
        ProxiesDarkPalette.TextPrimary
    )

    val nodeSecondaryText = proxiesColor(
        Color(0xFF334155),
        ProxiesDarkPalette.TextSecondary
    )

    val nodeAccentColor = proxiesColor(
        Color(0xFF1E56C6),
        ProxiesDarkPalette.AccentLink
    )

    val refreshIconTint = proxiesColor(
        Color(0xFF1D4ED8),
        ProxiesDarkPalette.AccentLink
    )

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBgColor)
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
                    color = proxiesColor(
                        Color(0xFF56606D),
                        ProxiesDarkPalette.CardSurface
                    ),
                    border = BorderStroke(
                        1.dp,
                        proxiesColor(
                            Color.Transparent,
                            ProxiesDarkPalette.BorderMuted
                        )
                    )
                ) {
                    Text(
                        text = statusMessage ?: strings.noProxyGroups,
                        color = proxiesColor(
                            Color.White,
                            ProxiesDarkPalette.TextPrimary
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.padding(
                            horizontal = 24.dp,
                            vertical = 14.dp
                        )
                    )
                }
            }

        } else {

            // =====================================================
            // 页面主区域
            // =====================================================

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onGloballyPositioned {
                        containerTopY = it.positionInWindow().y
                    }
            ) {

                // =================================================
                // 核心修改：
                // 最大宽度 820dp，超宽时整个内容居中
                // =================================================

                Box(
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .align(Alignment.TopCenter)
                ) {

                    // =================================================
                    // 节点列表
                    // =================================================

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(
                                start = 18.dp,
                                end = 12.dp,
                                top = 52.dp,
                                bottom = 20.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {

                        groups.forEach { group ->

                            val currentSelected =
                                selectedMap[group.name] ?: group.selectedNode

                            val isExpanded =
                                expandedMap[group.name] ?: true

                            val isTesting =
                                testingGroupSet.contains(group.name)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { coords ->
                                        groupHeaderWindowPositions[group.name] =
                                            coords.positionInWindow().y
                                    },
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {

                                // =====================================
                                // 代理组标题
                                // =====================================

                                Box(
                                    modifier = Modifier.onGloballyPositioned { coords ->
                                        val top = coords.positionInWindow().y

                                        groupHeaderWindowBounds[group.name] =
                                            top to (top + coords.size.height)
                                    }
                                ) {

                                    GroupHeader(
                                        group = group,
                                        currentSelected = currentSelected,
                                        isExpanded = isExpanded,
                                        testContentDescription = strings.testAction,
                                        expandContentDescription = strings.toggleExpandAction,

                                        onToggleExpand = {
                                            expandedMap =
                                                expandedMap.toMutableMap().apply {
                                                    this[group.name] = !isExpanded
                                                }
                                        },

                                        onTestGroup = {

                                            val tester = onTestGroupDelay
                                                ?: return@GroupHeader

                                            if (isTesting) {
                                                return@GroupHeader
                                            }

                                            testingGroupSet.add(group.name)

                                            ProxyTestTaskScope.scope.launch {
                                                try {
                                                    val results = tester(
                                                        group.name,
                                                        group.nodes.map { it.name }
                                                    )

                                                    delaysMap =
                                                        delaysMap.toMutableMap().apply {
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

                                // =====================================
                                // 节点列表
                                // =====================================

                                AnimatedVisibility(
                                    visible = isExpanded
                                ) {

                                    BoxWithConstraints(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onGloballyPositioned { coords ->

                                                val top = coords.positionInWindow().y

                                                groupNodeWindowBounds[group.name] =
                                                    top to (top + coords.size.height)
                                            }
                                    ) {

                                        val spacing = 8.dp
                                        val minCardWidth = 180.dp

                                        // 自动计算每行列数
                                        val columns = (
                                                (maxWidth + spacing) /
                                                        (minCardWidth + spacing)
                                                ).toInt().coerceIn(1, 6)

                                        // 均分卡片宽度
                                        val cardWidth = (
                                                maxWidth -
                                                        spacing * (columns - 1)
                                                ) / columns

                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(spacing),
                                            verticalArrangement = Arrangement.spacedBy(spacing)
                                        ) {

                                            group.nodes.forEach { node ->

                                                val isSelected =
                                                    currentSelected.equals(
                                                        node.name,
                                                        ignoreCase = true
                                                    )

                                                val delayMs =
                                                    delaysMap["${group.name}::${node.name}"]
                                                        ?: node.delayMs

                                                val displayTitle = when (node.name.uppercase()) {
                                                    "DIRECT" -> strings.directTitle
                                                    "REJECT" -> strings.rejectTitle
                                                    else -> node.name
                                                }

                                                Surface(
                                                    onClick = {

                                                        val updatedMap =
                                                            selectedMap.toMutableMap().apply {
                                                                this[group.name] = node.name
                                                            }

                                                        selectedMap = updatedMap

                                                        coroutineScope.launch(Dispatchers.IO) {
                                                            saveProxySelections(updatedMap)
                                                        }

                                                        val selector = onSelectProxy

                                                        if (selector != null) {
                                                            coroutineScope.launch {
                                                                runCatching {
                                                                    selector(
                                                                        group.name,
                                                                        node.name
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    },

                                                    shape = RoundedCornerShape(12.dp),

                                                    color = if (isSelected) {
                                                        selectedNodeBg
                                                    } else {
                                                        unselectedNodeBg
                                                    },

                                                    border = if (isSelected) {
                                                        BorderStroke(
                                                            1.dp,
                                                            proxiesColor(
                                                                Color.Transparent,
                                                                ProxiesDarkPalette.BorderBlue
                                                            )
                                                        )
                                                    } else {
                                                        BorderStroke(
                                                            1.dp,
                                                            unselectedNodeBorder
                                                        )
                                                    },

                                                    modifier = Modifier
                                                        .width(cardWidth)
                                                        .height(104.dp)

                                                ) {

                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(
                                                                horizontal = 14.dp,
                                                                vertical = 12.dp
                                                            )
                                                    ) {

                                                        Column(
                                                            modifier = Modifier.align(
                                                                Alignment.TopStart
                                                            )
                                                        ) {

                                                            Text(
                                                                text = displayTitle,
                                                                color = if (isSelected) {
                                                                    Color.White
                                                                } else {
                                                                    nodePrimaryText
                                                                },
                                                                style = MaterialTheme.typography.titleMedium,
                                                                fontWeight = FontWeight.Normal,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )

                                                            Spacer(
                                                                Modifier.height(4.dp)
                                                            )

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

                                                        val accentColor = if (isSelected) {
                                                            Color.White
                                                        } else {
                                                            nodeAccentColor
                                                        }

                                                        val nodeKey =
                                                            "${group.name}::${node.name}"

                                                        val delayText = when {
                                                            testingNodeSet.contains(nodeKey) -> "..."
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
                                                                modifier = Modifier.align(
                                                                    Alignment.BottomStart
                                                                )
                                                            )
                                                        }

                                                        // =============================
                                                        // 单节点测速按钮
                                                        // =============================

                                                        Box(
                                                            contentAlignment = Alignment.Center,
                                                            modifier = Modifier
                                                                .align(Alignment.BottomEnd)
                                                                .size(28.dp)
                                                                .clip(CircleShape)
                                                                .clickable {

                                                                    val tester =
                                                                        onTestGroupDelay
                                                                            ?: return@clickable

                                                                    if (
                                                                        testingNodeSet.contains(
                                                                            nodeKey
                                                                        )
                                                                    ) {
                                                                        return@clickable
                                                                    }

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
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // =================================================
                    // 右上角刷新按钮
                    // =================================================

                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(
                                top = 12.dp,
                                end = 28.dp
                            ),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        FilterLinesIcon(
                            tint = refreshIconTint,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable {
                                    coroutineScope.launch {
                                        refreshFromCore(showLoading = true)
                                    }
                                }
                        )
                    }

                    // =================================================
                    // 顶部悬浮代理组
                    // =================================================

                    val stickyGroup = groups.find {
                        it.name == currentStickyGroup
                    }

                    if (stickyGroup != null) {

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = 18.dp,
                                    end = 12.dp,
                                    top = 12.dp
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

                                    currentSelected =
                                        selectedMap[stickyGroup.name]
                                            ?: stickyGroup.selectedNode,

                                    isExpanded =
                                        expandedMap[stickyGroup.name] ?: true,

                                    testContentDescription = strings.testAction,
                                    expandContentDescription = strings.toggleExpandAction,

                                    onToggleExpand = {
                                        expandedMap =
                                            expandedMap.toMutableMap().apply {
                                                this[stickyGroup.name] =
                                                    !(expandedMap[stickyGroup.name] ?: true)
                                            }
                                    },

                                    onTestGroup = {

                                        val tester = onTestGroupDelay
                                            ?: return@GroupHeader

                                        val isTesting =
                                            testingGroupSet.contains(stickyGroup.name)

                                        if (isTesting) {
                                            return@GroupHeader
                                        }

                                        testingGroupSet.add(stickyGroup.name)

                                        ProxyTestTaskScope.scope.launch {
                                            try {

                                                val results = tester(
                                                    stickyGroup.name,
                                                    stickyGroup.nodes.map { it.name }
                                                )

                                                delaysMap =
                                                    delaysMap.toMutableMap().apply {
                                                        results.forEach { (nodeName, ms) ->
                                                            this["${stickyGroup.name}::$nodeName"] =
                                                                ms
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

        // =============================================================
        // 右侧独立滚动条
        // =============================================================

        val trackDefault = proxiesColor(
            Color(0xFFF1F5F9),
            ProxiesDarkPalette.ScrollTrackDark
        )

        val trackActive = proxiesColor(
            Color(0xFFE0EAFF),
            ProxiesDarkPalette.CardSurface
        )

        val thumbDefault = proxiesColor(
            Color(0xFFBFD2FF),
            ProxiesDarkPalette.ScrollThumbDark
        )

        val thumbActive = proxiesColor(
            Color(0xFF1E56C6),
            ProxiesDarkPalette.AccentLink
        )

        Canvas(
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight()
                .padding(
                    top = 38.dp,
                    bottom = 14.dp,
                    start = 4.dp,
                    end = 8.dp
                )
                .onSizeChanged {
                    scrollbarHeightPx = it.height.coerceAtLeast(1)
                }
                .draggable(
                    orientation = Orientation.Vertical,

                    state = rememberDraggableState { dragAmount ->

                        val maxScroll = scrollState.maxValue

                        if (
                            maxScroll > 0 &&
                            scrollbarHeightPx > 0
                        ) {

                            val scrollDelta =
                                dragAmount *
                                        maxScroll.toFloat() /
                                        scrollbarHeightPx

                            // 同步处理滚动，避免多个协程竞争
                            scrollState.dispatchRawDelta(scrollDelta)
                        }
                    },

                    onDragStarted = {
                        isDraggingScrollbar = true
                    },

                    onDragStopped = {
                        isDraggingScrollbar = false
                    }
                )
        ) {

            val trackColor = if (isDraggingScrollbar) {
                trackActive
            } else {
                trackDefault
            }

            val thumbColor = if (isDraggingScrollbar) {
                thumbActive
            } else {
                thumbDefault
            }

            drawRoundRect(
                color = trackColor,
                cornerRadius = CornerRadius(size.width / 2f)
            )

            if (scrollState.maxValue > 0) {

                val viewport = scrollState.viewportSize
                    .toFloat()
                    .coerceAtLeast(1f)

                val content = viewport + scrollState.maxValue

                val thumbHeight = (
                        size.height * viewport / content
                        )
                    .coerceAtLeast(32.dp.toPx())
                    .coerceAtMost(size.height)

                val travel = (
                        size.height - thumbHeight
                        ).coerceAtLeast(0f)

                val progress =
                    scrollState.value.toFloat() /
                            scrollState.maxValue.toFloat()

                drawRoundRect(
                    color = thumbColor,
                    topLeft = Offset(
                        0f,
                        travel * progress
                    ),
                    size = Size(
                        size.width,
                        thumbHeight
                    ),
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

    val headerBg = proxiesColor(
        Color(0xFFD6E3FF),
        ProxiesDarkPalette.HeaderSurfaceDark
    )

    val headerBorder = proxiesColor(
        Color.Transparent,
        ProxiesDarkPalette.BorderMuted
    )

    val groupNameColor = proxiesColor(
        Color(0xFF1E56C6),
        ProxiesDarkPalette.AccentLink
    )

    val selectedLabelColor = proxiesColor(
        Color(0xFF1E293B),
        ProxiesDarkPalette.TextPrimary
    )

    val iconTint = proxiesColor(
        Color(0xFF1E293B),
        ProxiesDarkPalette.AccentSky
    )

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
                .padding(
                    horizontal = 18.dp,
                    vertical = 16.dp
                ),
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

                // 组测速按钮
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable {
                            onTestGroup()
                        }
                ) {

                    LightningBoltIcon(
                        tint = iconTint,
                        modifier = Modifier.size(21.dp)
                    )
                }

                // 展开/收起按钮
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable {
                            onToggleExpand()
                        }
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

        drawPath(
            path = bolt,
            color = tint
        )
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

        val stroke = Stroke(
            width = h * 0.14f,
            cap = StrokeCap.Round
        )

        drawLine(
            tint,
            Offset(w * 0.1f, h * 0.2f),
            Offset(w * 0.9f, h * 0.2f),
            stroke.width,
            stroke.cap
        )

        drawLine(
            tint,
            Offset(w * 0.25f, h * 0.5f),
            Offset(w * 0.75f, h * 0.5f),
            stroke.width,
            stroke.cap
        )

        drawLine(
            tint,
            Offset(w * 0.4f, h * 0.8f),
            Offset(w * 0.6f, h * 0.8f),
            stroke.width,
            stroke.cap
        )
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

            cubicTo(
                w * 0.28f,
                h * 0.15f,
                w * 0.72f,
                h * 0.15f,
                w * 0.92f,
                h * 0.50f
            )

            cubicTo(
                w * 0.72f,
                h * 0.85f,
                w * 0.28f,
                h * 0.85f,
                w * 0.08f,
                h * 0.50f
            )

            close()
        }

        drawPath(
            path = eyePath,
            color = tint,
            style = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Round
            )
        )

        drawCircle(
            color = tint,
            radius = w * 0.18f,
            center = Offset(
                w * 0.50f,
                h * 0.50f
            )
        )

        if (isOff) {

            drawLine(
                color = tint,
                start = Offset(
                    w * 0.18f,
                    h * 0.18f
                ),
                end = Offset(
                    w * 0.82f,
                    h * 0.82f
                ),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}