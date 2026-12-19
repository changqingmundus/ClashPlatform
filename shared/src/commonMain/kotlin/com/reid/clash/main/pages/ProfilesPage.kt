package com.reid.clash.main.pages

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.reid.clash.platform.ProfileFileInfo
import com.reid.clash.platform.ProfileFileManager
import com.reid.clash.platform.pickYamlFileFromSystem
import com.reid.clash.platform.PlatformLanguage

private enum class ProfileSourceType {
    Local,
    Remote
}

private enum class ProfileResolvedLang {
    ZH_CN,
    ZH_TW,
    EN,
    JA,
    KO
}

private fun detectProfileLang(
    mode: AppLanguageMode
): ProfileResolvedLang {

    val languageTag = when (mode) {
        AppLanguageMode.AUTO -> PlatformLanguage.getSystemLanguageTag()
        AppLanguageMode.ZH_CN -> "zh-CN"
        AppLanguageMode.ZH_TW -> "zh-TW"
        AppLanguageMode.EN -> "en"
        AppLanguageMode.JA -> "ja"
        AppLanguageMode.KO -> "ko"
    }

    val normalized = languageTag
        .replace('_', '-')
        .lowercase()

    return when {
        normalized.startsWith("zh-tw") ||
                normalized.startsWith("zh-hk") ||
                normalized.startsWith("zh-mo") ||
                normalized.contains("hant") -> ProfileResolvedLang.ZH_TW

        normalized.startsWith("zh") -> ProfileResolvedLang.ZH_CN
        normalized.startsWith("ja") -> ProfileResolvedLang.JA
        normalized.startsWith("ko") -> ProfileResolvedLang.KO
        else -> ProfileResolvedLang.EN
    }
}

private data class ProfilesStrings(
    val newProfile: String,
    val moreAction: String,
    val updatedAt: (String) -> String,
    val justImportedLocal: String,
    val justUpdatedRemote: String,
    val justEdited: String,
    val optionsTitle: String,
    val editAction: String,
    val deleteAction: String,
    val editProfileTitle: String,
    val nameLabel: String,
    val editConfigFileTitle: String,
    val editConfigFileDesc: String,
    val uploadConfigFileTitle: String,
    val uploadConfigFileDesc: String,
    val selectedFilePrefix: (String) -> String,
    val cancel: String,
    val save: String,
    val saveConfig: String,
    val editYamlTitle: (String) -> String,
    val createProfileTitle: String,
    val localSource: String,
    val remoteSource: String,
    val pickFileDesc: String,
    val selectedFileHint: (String) -> String,
    val reselectFileHint: String,
    val localRequirementHint: String,
    val profileNameLabel: String,
    val profileNamePlaceholder: String,
    val profileUrlLabel: String,
    val profileUrlPlaceholder: String,
    val remoteRequirementHint: String,
    val submit: String,
    val fileDialogTitle: String,
    val httpError: (Int) -> String,
    val emptyContentError: String,
    val importFailedError: String
)

private fun profilesStringsFor(lang: ProfileResolvedLang): ProfilesStrings {
    return when (lang) {
        ProfileResolvedLang.ZH_TW -> ProfilesStrings(
            newProfile = "新設定",
            moreAction = "更多",
            updatedAt = { time -> "更新於 $time" },
            justImportedLocal = "剛剛匯入 · 本機",
            justUpdatedRemote = "剛剛更新 · 遠端",
            justEdited = "剛剛編輯",
            optionsTitle = "選項",
            editAction = "編輯",
            deleteAction = "刪除",
            editProfileTitle = "編輯設定",
            nameLabel = "名稱",
            editConfigFileTitle = "編輯設定檔",
            editConfigFileDesc = "編輯 Clash 設定檔。",
            uploadConfigFileTitle = "上傳設定檔",
            uploadConfigFileDesc = "從本機上傳 Clash 設定檔。",
            selectedFilePrefix = { name -> "已選擇：$name" },
            cancel = "取消",
            save = "儲存",
            saveConfig = "儲存設定",
            editYamlTitle = { fileName -> "編輯設定檔 - $fileName" },
            createProfileTitle = "建立設定",
            localSource = "本機",
            remoteSource = "遠端",
            pickFileDesc = "選擇設定檔",
            selectedFileHint = { name -> "已選擇：$name" },
            reselectFileHint = "點擊重新選擇檔案",
            localRequirementHint = "* 本機類型需要您上傳一個 Clash 設定。",
            profileNameLabel = "設定名稱",
            profileNamePlaceholder = "例如：主力節點",
            profileUrlLabel = "設定 URL",
            profileUrlPlaceholder = "https://example.com/config.yaml",
            remoteRequirementHint = "* 遠端類型需要您提供一個 Clash 設定的連結。",
            submit = "送出",
            fileDialogTitle = "選擇 Clash 設定檔",
            httpError = { code -> "下載失敗 (HTTP $code)" },
            emptyContentError = "下載的設定內容為空",
            importFailedError = "匯入失敗"
        )

        ProfileResolvedLang.EN -> ProfilesStrings(
            newProfile = "New Profile",
            moreAction = "More",
            updatedAt = { time -> "Updated $time" },
            justImportedLocal = "Just imported · Local",
            justUpdatedRemote = "Just updated · Remote",
            justEdited = "Just edited",
            optionsTitle = "Options",
            editAction = "Edit",
            deleteAction = "Delete",
            editProfileTitle = "Edit Profile",
            nameLabel = "Name",
            editConfigFileTitle = "Edit Config File",
            editConfigFileDesc = "Edit Clash configuration file.",
            uploadConfigFileTitle = "Upload Config File",
            uploadConfigFileDesc = "Upload a local Clash configuration file.",
            selectedFilePrefix = { name -> "Selected: $name" },
            cancel = "Cancel",
            save = "Save",
            saveConfig = "Save Config",
            editYamlTitle = { fileName -> "Edit Config - $fileName" },
            createProfileTitle = "Create Profile",
            localSource = "Local",
            remoteSource = "Remote",
            pickFileDesc = "Select configuration file",
            selectedFileHint = { name -> "Selected: $name" },
            reselectFileHint = "Click to choose another file",
            localRequirementHint = "* Local type requires uploading a Clash config file.",
            profileNameLabel = "Profile Name",
            profileNamePlaceholder = "e.g. Primary Nodes",
            profileUrlLabel = "Profile URL",
            profileUrlPlaceholder = "https://example.com/config.yaml",
            remoteRequirementHint = "* Remote type requires a Clash configuration URL.",
            submit = "Submit",
            fileDialogTitle = "Select Clash Config File",
            httpError = { code -> "Download failed (HTTP $code)" },
            emptyContentError = "Downloaded configuration is empty",
            importFailedError = "Import failed"
        )

        ProfileResolvedLang.JA -> ProfilesStrings(
            newProfile = "新規プロファイル",
            moreAction = "その他",
            updatedAt = { time -> "$time に更新" },
            justImportedLocal = "インポート完了 · ローカル",
            justUpdatedRemote = "更新完了 · リモート",
            justEdited = "編集済み",
            optionsTitle = "オプション",
            editAction = "編集",
            deleteAction = "削除",
            editProfileTitle = "プロファイルの編集",
            nameLabel = "名前",
            editConfigFileTitle = "設定ファイルを編集",
            editConfigFileDesc = "Clash 設定ファイルを編集します。",
            uploadConfigFileTitle = "設定ファイルをアップロード",
            uploadConfigFileDesc = "ローカルから Clash 設定ファイルをアップロードします。",
            selectedFilePrefix = { name -> "選択済み：$name" },
            cancel = "キャンセル",
            save = "保存",
            saveConfig = "設定を保存",
            editYamlTitle = { fileName -> "設定ファイルを編集 - $fileName" },
            createProfileTitle = "プロファイル作成",
            localSource = "ローカル",
            remoteSource = "リモート",
            pickFileDesc = "設定ファイルを選択",
            selectedFileHint = { name -> "選択済み：$name" },
            reselectFileHint = "クリックして別のファイルを選択",
            localRequirementHint = "* ローカル形式では Clash 設定ファイルのアップロードが必要です。",
            profileNameLabel = "プロファイル名",
            profileNamePlaceholder = "例：メインノード",
            profileUrlLabel = "プロファイル URL",
            profileUrlPlaceholder = "https://example.com/config.yaml",
            remoteRequirementHint = "* リモート形式では Clash 設定のリンクが必要です。",
            submit = "送信",
            fileDialogTitle = "Clash 設定ファイルを選択",
            httpError = { code -> "ダウンロード失敗 (HTTP $code)" },
            emptyContentError = "ダウンロードした設定内容が空です",
            importFailedError = "インポートに失敗しました"
        )

        ProfileResolvedLang.KO -> ProfilesStrings(
            newProfile = "새 프로필",
            moreAction = "더보기",
            updatedAt = { time -> "$time 업데이트됨" },
            justImportedLocal = "방금 가져옴 · 로컬",
            justUpdatedRemote = "방금 업데이트됨 · 원격",
            justEdited = "방금 편집됨",
            optionsTitle = "옵션",
            editAction = "편집",
            deleteAction = "삭제",
            editProfileTitle = "프로필 편집",
            nameLabel = "이름",
            editConfigFileTitle = "설정 파일 편집",
            editConfigFileDesc = "Clash 설정 파일을 편집합니다.",
            uploadConfigFileTitle = "설정 파일 업로드",
            uploadConfigFileDesc = "로컬에서 Clash 설정 파일을 업로드합니다.",
            selectedFilePrefix = { name -> "선택됨: $name" },
            cancel = "취소",
            save = "저장",
            saveConfig = "설정 저장",
            editYamlTitle = { fileName -> "설정 파일 편집 - $fileName" },
            createProfileTitle = "프로필 만들기",
            localSource = "로컬",
            remoteSource = "원격",
            pickFileDesc = "설정 파일 선택",
            selectedFileHint = { name -> "선택됨: $name" },
            reselectFileHint = "클릭하여 파일 다시 선택",
            localRequirementHint = "* 로컬 유형은 Clash 설정 파일 업로드가 필요합니다.",
            profileNameLabel = "프로필 이름",
            profileNamePlaceholder = "예: 기본 노드",
            profileUrlLabel = "프로필 URL",
            profileUrlPlaceholder = "https://example.com/config.yaml",
            remoteRequirementHint = "* 원격 유형은 Clash 설정 링크가 필요합니다.",
            submit = "제출",
            fileDialogTitle = "Clash 설정 파일 선택",
            httpError = { code -> "다운로드 실패 (HTTP $code)" },
            emptyContentError = "다운로드한 설정 내용이 비어 있습니다",
            importFailedError = "가져오기 실패"
        )

        ProfileResolvedLang.ZH_CN -> ProfilesStrings(
            newProfile = "新配置",
            moreAction = "更多",
            updatedAt = { time -> "更新于 $time" },
            justImportedLocal = "刚刚导入 · 本地",
            justUpdatedRemote = "刚刚更新 · 远程",
            justEdited = "刚刚编辑",
            optionsTitle = "选项",
            editAction = "编辑",
            deleteAction = "删除",
            editProfileTitle = "编辑配置",
            nameLabel = "名称",
            editConfigFileTitle = "编辑配置文件",
            editConfigFileDesc = "编辑 Clash 配置文件。",
            uploadConfigFileTitle = "上传配置文件",
            uploadConfigFileDesc = "从本地上传 Clash 配置文件。",
            selectedFilePrefix = { name -> "已选择：$name" },
            cancel = "取消",
            save = "保存",
            saveConfig = "保存配置",
            editYamlTitle = { fileName -> "编辑配置文件 - $fileName" },
            createProfileTitle = "创建配置",
            localSource = "本地",
            remoteSource = "远程",
            pickFileDesc = "选择配置文件",
            selectedFileHint = { name -> "已选择：$name" },
            reselectFileHint = "点击重新选择文件",
            localRequirementHint = "* 本地类型需要您上传一个 Clash 配置。",
            profileNameLabel = "配置名称",
            profileNamePlaceholder = "例如：主力节点",
            profileUrlLabel = "配置 URL",
            profileUrlPlaceholder = "https://example.com/config.yaml",
            remoteRequirementHint = "* 远程类型需要您提供一个 Clash 配置的链接。",
            submit = "提交",
            fileDialogTitle = "选择 Clash 配置文件",
            httpError = { code -> "下载失败 (HTTP $code)" },
            emptyContentError = "下载的配置内容为空",
            importFailedError = "导入失败"
        )
    }
}

private data class ProfileCardData(
    val id: Int,
    val name: String,
    val filePath: String,
    val updatedText: String,
    val isRemote: Boolean,
    val sourceUrl: String? = null,
    val progress: Float? = null,
    val trafficText: String? = null,
    val expireText: String? = null
)

/**
 * 暗黑模式配色常量：
 * - 背景：#141519
 * - 卡片：#1E2028，次級卡片/彈窗：#1A1C23
 * - 激活/主藍色：#005CB8，淺藍高亮：#A6C4F0 / #5FA8FF
 * - 刪除危險色（暗黑模式）：#F87171
 */
private object ProfilesDarkPalette {
    val BgCanvas = Color(0xFF141519)
    val CardSurface = Color(0xFF1E2028)
    val CardSurfaceAlt = Color(0xFF1A1C23)
    val InputSurface = Color(0xFF282B35)
    val ActiveBlue = Color(0xFF005CB8)
    val AccentSky = Color(0xFFA6C4F0)
    val AccentLink = Color(0xFF5FA8FF)
    val TextPrimary = Color(0xFFF3F5F8)
    val TextSecondary = Color(0xFFB8C0CC)
    val BorderMuted = Color(0xFF2B2F3B)
    val DangerText = Color(0xFFF87171)
}

@Composable
private fun profilesColor(light: Color, dark: Color): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) dark else light
}

fun parseProxyGroupsFromYaml(yamlText: String): List<ProxyGroupItem> {
    if (yamlText.isBlank()) return emptyList()

    val lines = yamlText.lines()

    var section = ""
    val allProxyNames = mutableListOf<String>()
    val rawGroups = mutableListOf<Triple<String, String, MutableList<String>>>()

    var currentGroupName: String? = null
    var currentGroupType = "select"
    var currentGroupProxies = mutableListOf<String>()
    var inGroupProxiesList = false

    fun flushGroup() {
        val gName = currentGroupName
        if (!gName.isNullOrBlank()) {
            rawGroups.add(Triple(gName, currentGroupType, currentGroupProxies.toMutableList()))
        }
        currentGroupName = null
        currentGroupType = "select"
        currentGroupProxies = mutableListOf()
        inGroupProxiesList = false
    }

    for (rawLine in lines) {
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("#")) continue

        if (!rawLine.startsWith(" ") && !rawLine.startsWith("\t") && trimmed.endsWith(":")) {
            flushGroup()
            section = trimmed.removeSuffix(":").trim()
            continue
        }

        when (section) {
            "proxies" -> {
                val inlineName = Regex("""name\s*:\s*['"]?([^,'"}]+)['"]?""").find(trimmed)?.groupValues?.get(1)?.trim()
                if (!inlineName.isNullOrBlank() && (trimmed.startsWith("-") || trimmed.startsWith("name:"))) {
                    if (!allProxyNames.contains(inlineName)) {
                        allProxyNames.add(inlineName)
                    }
                }
            }

            "proxy-groups" -> {
                val indent = rawLine.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
                if (trimmed.startsWith("-") && indent <= 4) {
                    flushGroup()
                    val nameMatch = Regex("""name\s*:\s*['"]?([^,'"}]+)['"]?""").find(trimmed)
                    currentGroupName = nameMatch?.groupValues?.get(1)?.trim()
                    val typeMatch = Regex("""type\s*:\s*['"]?([^,'"}]+)['"]?""").find(trimmed)
                    if (typeMatch != null) currentGroupType = typeMatch.groupValues[1].trim()

                    val inlineList = Regex("""proxies\s*:\s*\[([^\]]*)]""").find(trimmed)?.groupValues?.get(1)
                    if (inlineList != null) {
                        inlineList.split(",").map { it.trim().trim('\'', '"') }
                            .filter { it.isNotBlank() }
                            .forEach { currentGroupProxies.add(it) }
                    }
                } else if (currentGroupName != null) {
                    if (trimmed.startsWith("name:")) {
                        currentGroupName = trimmed.substringAfter("name:").trim().trim('\'', '"')
                        inGroupProxiesList = false
                    } else if (trimmed.startsWith("type:")) {
                        currentGroupType = trimmed.substringAfter("type:").trim().trim('\'', '"')
                        inGroupProxiesList = false
                    } else if (trimmed.startsWith("proxies:")) {
                        val rest = trimmed.substringAfter("proxies:").trim()
                        if (rest.startsWith("[") && rest.endsWith("]")) {
                            rest.removePrefix("[").removeSuffix("]").split(",")
                                .map { it.trim().trim('\'', '"') }
                                .filter { it.isNotBlank() }
                                .forEach { currentGroupProxies.add(it) }
                            inGroupProxiesList = false
                        } else {
                            inGroupProxiesList = true
                        }
                    } else if (inGroupProxiesList && trimmed.startsWith("-")) {
                        val item = trimmed.removePrefix("-").trim().trim('\'', '"')
                        if (item.isNotBlank()) {
                            currentGroupProxies.add(item)
                        }
                    } else if (!trimmed.startsWith("-")) {
                        inGroupProxiesList = false
                    }
                }
            }
        }
    }
    flushGroup()

    val result = mutableListOf<ProxyGroupItem>()
    for ((gName, gType, gNodes) in rawGroups) {
        val nodes = gNodes.ifEmpty { allProxyNames }
        if (nodes.isNotEmpty()) {
            result.add(
                ProxyGroupItem(
                    name = gName,
                    selectedNode = nodes.first(),
                    nodes = nodes.map { ProxyNodeItem(name = it, typeLabel = "Proxy") }
                )
            )
        }
    }

    if (result.isEmpty() && allProxyNames.isNotEmpty()) {
        result.add(
            ProxyGroupItem(
                name = "PROXY",
                selectedNode = allProxyNames.first(),
                nodes = allProxyNames.map { ProxyNodeItem(name = it, typeLabel = "Proxy") }
            )
        )
    }

    return result
}

private fun formatProfileTime(timestamp: Long): String {
    if (timestamp <= 0L) return "--"

    val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
    val diff = (now - timestamp).coerceAtLeast(0L)

    val minutes = diff / 60_000L
    val hours = diff / 3_600_000L
    val days = diff / 86_400_000L

    return when {
        minutes < 1 -> "刚刚"
        minutes < 60 -> "${minutes}分钟前"
        hours < 24 -> "${hours}小时前"
        days < 30 -> "${days}天前"
        else -> "${days / 30}个月前"
    }
}

@Composable
fun ProfilesPage(
    languageMode: AppLanguageMode = AppLanguageMode.AUTO,
    onActiveProfileChanged: ((profileName: String?, configFilePath: String?) -> Unit)? = null
) {
    val resolvedLang = remember(languageMode) { detectProfileLang(languageMode) }
    val strings = remember(resolvedLang) { profilesStringsFor(resolvedLang) }
    val profiles = remember { mutableStateListOf<ProfileCardData>() }
    val coroutineScope = rememberCoroutineScope()

    var selectedProfileId by remember { mutableStateOf<Int?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showMenuFor by remember { mutableStateOf<Int?>(null) }
    var editingProfileId by remember { mutableStateOf<Int?>(null) }
    var editingYamlFilePath by remember { mutableStateOf<String?>(null) }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    // 启动时自动扫描 corecfg/profiles 下已导入的配置
    LaunchedEffect(Unit) {
        val existing = ProfileFileManager.listProfiles()

        existing.forEachIndexed { idx, file ->
            val id = idx + 1

            profiles.add(
                ProfileCardData(
                    id = id,
                    name = file.name,
                    filePath = file.filePath,
                    updatedText = strings.updatedAt(
                        formatProfileTime(file.lastModified)
                    ),
                    isRemote = false
                )
            )
        }

        val first = profiles.firstOrNull()

        if (first != null) {
            selectedProfileId = first.id

            ProfileFileManager.activateProfile(first.filePath)

            onActiveProfileChanged?.invoke(
                first.name,
                first.filePath
            )
        } else {
            onActiveProfileChanged?.invoke(null, null)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(profilesColor(MaterialTheme.colorScheme.background, ProfilesDarkPalette.BgCanvas))
    ) {
        if (profiles.isEmpty()) {
            Button(
                onClick = { showCreateDialog = true },
                modifier = Modifier.align(Alignment.Center),
                colors = ButtonDefaults.buttonColors(
                    containerColor = profilesColor(MaterialTheme.colorScheme.primary, ProfilesDarkPalette.ActiveBlue),
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(strings.newProfile)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 220.dp),
                modifier = Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxWidth()
                    .fillMaxSize()
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = statusBarTop + 12.dp,
                    bottom = 12.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = profiles,
                    key = { it.id }
                ) { profile ->
                    ProfileCard(
                        profile = profile,
                        isActive = selectedProfileId == profile.id,
                        moreContentDescription = strings.moreAction,
                        onClick = {
                            selectedProfileId = profile.id
                            ProfileFileManager.activateProfile(profile.filePath)
                            onActiveProfileChanged?.invoke(profile.name, profile.filePath)
                        },
                        onMenuClick = {
                            showMenuFor = profile.id
                        }
                    )
                }

                item(key = "new-profile") {
                    NewProfileCard(
                        label = strings.newProfile,
                        onClick = { showCreateDialog = true }
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateProfileDialog(
            strings = strings,
            onDismiss = { showCreateDialog = false },

            // 导入本地配置
            onImportLocal = { selectedPath ->
                val importedFile = ProfileFileManager.importLocal(selectedPath)

                val newId = (profiles.maxOfOrNull { it.id } ?: 0) + 1
                val displayName = importedFile.name

                profiles.add(
                    ProfileCardData(
                        id = newId,
                        name = displayName,
                        filePath = importedFile.filePath,
                        updatedText = strings.justImportedLocal,
                        isRemote = false
                    )
                )

                selectedProfileId = newId

                ProfileFileManager.activateProfile(importedFile.filePath)

                onActiveProfileChanged?.invoke(
                    displayName,
                    importedFile.filePath
                )

                showCreateDialog = false
            },

            // 导入远程配置
            onImportRemote = { name, url, onResult ->
                coroutineScope.launch {
                    try {
                        val savedFile = withContext(Dispatchers.Default) {
                            ProfileFileManager.downloadRemote(name, url)
                        }

                        val newId = (profiles.maxOfOrNull { it.id } ?: 0) + 1
                        val displayName = name.trim().ifBlank {
                            savedFile.name
                        }

                        profiles.add(
                            ProfileCardData(
                                id = newId,
                                name = displayName,
                                filePath = savedFile.filePath,
                                updatedText = strings.justUpdatedRemote,
                                isRemote = true,
                                sourceUrl = url.trim()
                            )
                        )

                        selectedProfileId = newId

                        ProfileFileManager.activateProfile(savedFile.filePath)

                        onActiveProfileChanged?.invoke(
                            displayName,
                            savedFile.filePath
                        )

                        onResult(true, null)
                        showCreateDialog = false

                    } catch (e: Exception) {
                        onResult(
                            false,
                            e.message ?: strings.importFailedError
                        )
                    }
                }
            }
        )
    }

    val menuProfile = profiles.firstOrNull { it.id == showMenuFor }

    // 选项弹窗（编辑 / 删除）
    if (menuProfile != null) {
        val optionAccent = profilesColor(Color(0xFF28528A), ProfilesDarkPalette.AccentLink)
        val optionDanger = profilesColor(Color(0xFFC62828), ProfilesDarkPalette.DangerText)

        Dialog(onDismissRequest = { showMenuFor = null }) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 340.dp, max = 400.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = profilesColor(Color(0xFFE9EFFA), ProfilesDarkPalette.CardSurface),
                border = BorderStroke(1.dp, profilesColor(Color.Transparent, ProfilesDarkPalette.BorderMuted)),
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Text(
                        text = strings.optionsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = optionAccent,
                        fontWeight = FontWeight.Medium
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(profilesColor(Color.Transparent, ProfilesDarkPalette.CardSurfaceAlt))
                                .clickable {
                                    showMenuFor = null
                                    editingProfileId = menuProfile.id
                                }
                                .padding(horizontal = 24.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = strings.editAction,
                                tint = optionAccent,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = strings.editAction,
                                style = MaterialTheme.typography.bodyMedium,
                                color = optionAccent,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(profilesColor(Color.Transparent, ProfilesDarkPalette.CardSurfaceAlt))
                                .clickable {
                                    ProfileFileManager.deleteProfile(menuProfile.filePath)

                                    profiles.removeAll { it.id == menuProfile.id }

                                    if (selectedProfileId == menuProfile.id) {
                                        val next = profiles.firstOrNull()
                                        selectedProfileId = next?.id

                                        if (next != null) {
                                            ProfileFileManager.activateProfile(next.filePath)

                                            onActiveProfileChanged?.invoke(
                                                next.name,
                                                next.filePath
                                            )
                                        } else {
                                            ProfileFileManager.deleteActiveConfig()
                                            onActiveProfileChanged?.invoke(null, null)
                                        }
                                    }

                                    showMenuFor = null
                                }
                                .padding(horizontal = 24.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = strings.deleteAction,
                                tint = optionDanger,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = strings.deleteAction,
                                style = MaterialTheme.typography.bodyMedium,
                                color = optionDanger,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }

    // 编辑配置弹窗（名称 + 编辑配置文件 + 上传配置文件）
    val editingProfile = profiles.firstOrNull { it.id == editingProfileId }

    if (editingProfile != null) {
        var nameInput by remember(editingProfile.id) {
            mutableStateOf(
                editingProfile.filePath
                    .substringAfterLast('/')
                    .substringAfterLast('\\')
            )
        }

        var replacementFilePath by remember(editingProfile.id) {
            mutableStateOf<String?>(null)
        }

        val editAccent = profilesColor(Color(0xFF28528A), ProfilesDarkPalette.AccentLink)
        val editTextPrimary = profilesColor(Color(0xFF1F2937), ProfilesDarkPalette.TextPrimary)
        val editTextSecondary = profilesColor(Color(0xFF4B5563), ProfilesDarkPalette.TextSecondary)
        val editBorder = profilesColor(Color(0xFF7B8494), ProfilesDarkPalette.BorderMuted)

        Dialog(onDismissRequest = { editingProfileId = null }) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 380.dp, max = 440.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = profilesColor(Color(0xFFF3F6FC), ProfilesDarkPalette.CardSurface),
                border = BorderStroke(1.dp, profilesColor(Color.Transparent, ProfilesDarkPalette.BorderMuted)),
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = strings.editProfileTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = editAccent,
                        fontWeight = FontWeight.Normal
                    )

                    TextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(strings.nameLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = profilesColor(
                                Color(0xFFDFE4EE),
                                ProfilesDarkPalette.InputSurface
                            ),
                            unfocusedContainerColor = profilesColor(
                                Color(0xFFDFE4EE),
                                ProfilesDarkPalette.InputSurface
                            ),
                            focusedTextColor = editTextPrimary,
                            unfocusedTextColor = editTextPrimary,
                            focusedLabelColor = editAccent,
                            unfocusedLabelColor = editTextSecondary,
                            cursorColor = editAccent,
                            focusedIndicatorColor = editAccent,
                            unfocusedIndicatorColor = editBorder
                        )
                    )

                    // 编辑 YAML 文件
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                editingYamlFilePath = editingProfile.filePath
                                editingProfileId = null
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = profilesColor(Color.Transparent, ProfilesDarkPalette.CardSurfaceAlt),
                        border = BorderStroke(1.dp, editBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                tint = profilesColor(Color(0xFF3E4859), ProfilesDarkPalette.AccentSky),
                                modifier = Modifier.size(22.dp)
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = strings.editConfigFileTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = editTextPrimary,
                                    fontWeight = FontWeight.Medium
                                )

                                Text(
                                    text = strings.editConfigFileDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = editTextSecondary
                                )
                            }
                        }
                    }

                    // 上传替换配置文件
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                coroutineScope.launch {
                                    val pickedPath = pickYamlFileFromSystem(
                                        strings.fileDialogTitle
                                    )

                                    if (pickedPath != null) {
                                        replacementFilePath = pickedPath
                                    }
                                }
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = profilesColor(Color.Transparent, ProfilesDarkPalette.CardSurfaceAlt),
                        border = BorderStroke(1.dp, editBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = profilesColor(Color(0xFF3E4859), ProfilesDarkPalette.AccentSky),
                                modifier = Modifier.size(22.dp)
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = strings.uploadConfigFileTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = editTextPrimary,
                                    fontWeight = FontWeight.Medium
                                )

                                Text(
                                    text = replacementFilePath?.let {
                                        val fileName = it
                                            .substringAfterLast('/')
                                            .substringAfterLast('\\')

                                        strings.selectedFilePrefix(fileName)
                                    } ?: strings.uploadConfigFileDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (replacementFilePath != null) {
                                        editAccent
                                    } else {
                                        editTextSecondary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(48.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { editingProfileId = null }
                        ) {
                            Text(
                                text = strings.cancel,
                                color = editAccent
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val idx = profiles.indexOfFirst {
                                    it.id == editingProfile.id
                                }

                                if (idx >= 0) {
                                    val cleanBaseName = nameInput.trim()
                                        .removeSuffix(".yaml")
                                        .removeSuffix(".yml")
                                        .ifBlank { editingProfile.name }
                                        .replace(
                                            Regex("""[\\/:*?"<>|]"""),
                                            "_"
                                        )

                                    val updatedFile = ProfileFileManager.updateProfile(
                                        oldPath = editingProfile.filePath,
                                        newName = cleanBaseName,
                                        replacementPath = replacementFilePath
                                    )

                                    val updated = editingProfile.copy(
                                        name = updatedFile.name,
                                        filePath = updatedFile.filePath,
                                        updatedText = strings.justEdited
                                    )

                                    profiles[idx] = updated

                                    if (selectedProfileId == updated.id) {
                                        ProfileFileManager.activateProfile(
                                            updated.filePath
                                        )

                                        onActiveProfileChanged?.invoke(
                                            updated.name,
                                            updated.filePath
                                        )
                                    }
                                }

                                editingProfileId = null
                            },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, editBorder)
                        ) {
                            Text(
                                text = strings.save,
                                color = editAccent,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }

// YAML 文本编辑器弹窗
    val yamlFilePathToEdit = editingYamlFilePath

    if (yamlFilePathToEdit != null) {
        var yamlText by remember(yamlFilePathToEdit) {
            mutableStateOf(
                ProfileFileManager.readText(yamlFilePathToEdit)
            )
        }

        val yamlAccent = profilesColor(Color(0xFF28528A), ProfilesDarkPalette.AccentLink)
        val yamlTextColor = profilesColor(Color(0xFF1F2937), ProfilesDarkPalette.TextPrimary)
        val yamlBorderColor = profilesColor(Color(0xFFCBD5E1), ProfilesDarkPalette.BorderMuted)

        val yamlFileName = yamlFilePathToEdit
            .substringAfterLast('/')
            .substringAfterLast('\\')

        Dialog(
            onDismissRequest = {
                editingYamlFilePath = null
            }
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 520.dp, max = 680.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = profilesColor(Color.White, ProfilesDarkPalette.CardSurface),
                border = BorderStroke(1.dp, profilesColor(Color.Transparent, ProfilesDarkPalette.BorderMuted)),
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = strings.editYamlTitle(yamlFileName),
                        style = MaterialTheme.typography.titleMedium,
                        color = yamlAccent,
                        fontWeight = FontWeight.SemiBold
                    )

                    OutlinedTextField(
                        value = yamlText,
                        onValueChange = { yamlText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp),
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            color = yamlTextColor
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = profilesColor(
                                Color.Transparent,
                                ProfilesDarkPalette.CardSurfaceAlt
                            ),
                            unfocusedContainerColor = profilesColor(
                                Color.Transparent,
                                ProfilesDarkPalette.CardSurfaceAlt
                            ),
                            focusedBorderColor = yamlAccent,
                            unfocusedBorderColor = yamlBorderColor,
                            cursorColor = yamlAccent
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                editingYamlFilePath = null
                            }
                        ) {
                            Text(strings.cancel, color = yamlAccent)
                        }

                        Spacer(Modifier.width(8.dp))

                        Button(
                            onClick = {
                                ProfileFileManager.writeText(
                                    yamlFilePathToEdit,
                                    yamlText
                                )

                                val matched = profiles.firstOrNull {
                                    it.filePath == yamlFilePathToEdit
                                }

                                if (
                                    matched != null &&
                                    selectedProfileId == matched.id
                                ) {
                                    ProfileFileManager.activateProfile(
                                        yamlFilePathToEdit
                                    )

                                    onActiveProfileChanged?.invoke(
                                        matched.name,
                                        yamlFilePathToEdit
                                    )
                                }

                                editingYamlFilePath = null
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = profilesColor(
                                    MaterialTheme.colorScheme.primary,
                                    ProfilesDarkPalette.ActiveBlue
                                ),
                                contentColor = Color.White
                            )
                        ) {
                            Text(strings.saveConfig)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(
    profile: ProfileCardData,
    isActive: Boolean,
    moreContentDescription: String,
    onClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    val activeBg = profilesColor(Color(0xFF28528A), ProfilesDarkPalette.ActiveBlue)
    val inactiveBg = profilesColor(MaterialTheme.colorScheme.surface, ProfilesDarkPalette.CardSurface)

    val backgroundColor by animateColorAsState(
        targetValue = if (isActive) activeBg else inactiveBg,
        label = "profile-background"
    )

    val contentColor by animateColorAsState(
        targetValue = if (isActive) {
            Color.White
        } else {
            profilesColor(MaterialTheme.colorScheme.onSurface, ProfilesDarkPalette.TextPrimary)
        },
        label = "profile-content"
    )

    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(shape)
            .background(backgroundColor)
            .then(
                if (isActive) {
                    Modifier
                } else {
                    Modifier.border(
                        width = 1.dp,
                        color = profilesColor(
                            MaterialTheme.colorScheme.outlineVariant,
                            ProfilesDarkPalette.BorderMuted
                        ),
                        shape = shape
                    )
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Top
        ) {
            Text(
                text = profile.updatedText,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = profile.name,
                modifier = Modifier.height(
                    MaterialTheme.typography.titleMedium.lineHeight.value.dp * 2 + 2.dp
                ),
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (profile.progress != null && profile.trafficText != null) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { profile.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = contentColor
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = profile.trafficText,
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor
                    )
                    Text(
                        text = profile.expireText.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor
                    )
                }
            }
        }

        Spacer(Modifier.width(8.dp))

        IconButton(
            onClick = onMenuClick,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
        ) {
            Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = moreContentDescription,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun NewProfileCard(
    label: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(shape)
            .background(profilesColor(MaterialTheme.colorScheme.surface, ProfilesDarkPalette.CardSurface))
            .border(
                width = 1.dp,
                color = profilesColor(MaterialTheme.colorScheme.outlineVariant, ProfilesDarkPalette.BorderMuted),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = null,
            tint = profilesColor(MaterialTheme.colorScheme.primary, ProfilesDarkPalette.AccentLink),
            modifier = Modifier.size(24.dp)
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = profilesColor(MaterialTheme.colorScheme.onSurface, ProfilesDarkPalette.TextPrimary)
        )
    }
}

@Composable
private fun CreateProfileDialog(
    strings: ProfilesStrings,
    onDismiss: () -> Unit,
    onImportLocal: (String) -> Unit,
    onImportRemote: (name: String, url: String, onResult: (Boolean, String?) -> Unit) -> Unit
) {
    var selectedType by remember { mutableStateOf(ProfileSourceType.Local) }
    var selectedLocalFilePath by remember { mutableStateOf<String?>(null) }
    var profileName by remember { mutableStateOf("") }
    var profileUrl by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    val selectedFileName = selectedLocalFilePath
        ?.substringAfterLast('/')
        ?.substringAfterLast('\\')

    val canSubmit = !isLoading && when (selectedType) {
        ProfileSourceType.Local -> !selectedLocalFilePath.isNullOrBlank()
        ProfileSourceType.Remote -> profileUrl.isNotBlank()
    }

    val dialogAccent = profilesColor(MaterialTheme.colorScheme.primary, ProfilesDarkPalette.AccentLink)
    val dialogTextPrimary = profilesColor(Color(0xFF0E2647), ProfilesDarkPalette.TextPrimary)
    val dialogTextSecondary =
        profilesColor(MaterialTheme.colorScheme.onSurfaceVariant, ProfilesDarkPalette.TextSecondary)
    val dialogBorder = profilesColor(MaterialTheme.colorScheme.outlineVariant, ProfilesDarkPalette.BorderMuted)

    Dialog(onDismissRequest = { if (!isLoading) onDismiss() }) {
        Surface(
            modifier = Modifier
                .widthIn(min = 380.dp, max = 460.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = profilesColor(Color.White, ProfilesDarkPalette.CardSurface),
            border = BorderStroke(1.dp, profilesColor(Color.Transparent, ProfilesDarkPalette.BorderMuted)),
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = strings.createProfileTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = dialogAccent,
                    fontWeight = FontWeight.Normal
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SourceOptionItem(
                        title = strings.localSource,
                        selected = selectedType == ProfileSourceType.Local,
                        isLocal = true,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            selectedType = ProfileSourceType.Local
                            errorMessage = null
                        }
                    )

                    SourceOptionItem(
                        title = strings.remoteSource,
                        selected = selectedType == ProfileSourceType.Remote,
                        isLocal = false,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            selectedType = ProfileSourceType.Remote
                            errorMessage = null
                        }
                    )
                }

                if (selectedType == ProfileSourceType.Local) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(profilesColor(Color(0xFFD8E5FA), ProfilesDarkPalette.CardSurfaceAlt))
                            .border(
                                width = 1.dp,
                                color = profilesColor(Color.Transparent, ProfilesDarkPalette.BorderMuted),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                coroutineScope.launch {
                                    val pickedPath = pickYamlFileFromSystem(
                                        strings.fileDialogTitle
                                    )

                                    if (pickedPath != null) {
                                        selectedLocalFilePath = pickedPath
                                        errorMessage = null
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selectedLocalFilePath == null) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = strings.pickFileDesc,
                                tint = profilesColor(Color(0xFF0E2647), ProfilesDarkPalette.AccentSky),
                                modifier = Modifier.size(32.dp)
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = dialogAccent,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = selectedFileName.orEmpty(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = dialogTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = strings.reselectFileHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = profilesColor(Color(0xFF28528A), ProfilesDarkPalette.AccentSky)
                                )
                            }
                        }
                    }

                    Text(
                        text = strings.localRequirementHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = dialogTextSecondary
                    )
                } else {
                    OutlinedTextField(
                        value = profileName,
                        onValueChange = { profileName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(strings.profileNameLabel) },
                        placeholder = { Text(strings.profileNamePlaceholder) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = profilesColor(
                                Color.Transparent,
                                ProfilesDarkPalette.CardSurfaceAlt
                            ),
                            unfocusedContainerColor = profilesColor(
                                Color.Transparent,
                                ProfilesDarkPalette.CardSurfaceAlt
                            ),
                            focusedTextColor = dialogTextPrimary,
                            unfocusedTextColor = dialogTextPrimary,
                            focusedLabelColor = dialogAccent,
                            unfocusedLabelColor = dialogTextSecondary,
                            focusedBorderColor = dialogAccent,
                            unfocusedBorderColor = dialogBorder,
                            cursorColor = dialogAccent
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = profileUrl,
                        onValueChange = {
                            profileUrl = it
                            errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(strings.profileUrlLabel) },
                        placeholder = { Text(strings.profileUrlPlaceholder) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = profilesColor(
                                Color.Transparent,
                                ProfilesDarkPalette.CardSurfaceAlt
                            ),
                            unfocusedContainerColor = profilesColor(
                                Color.Transparent,
                                ProfilesDarkPalette.CardSurfaceAlt
                            ),
                            focusedTextColor = dialogTextPrimary,
                            unfocusedTextColor = dialogTextPrimary,
                            focusedLabelColor = dialogAccent,
                            unfocusedLabelColor = dialogTextSecondary,
                            focusedBorderColor = dialogAccent,
                            unfocusedBorderColor = dialogBorder,
                            cursorColor = dialogAccent
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Text(
                        text = strings.remoteRequirementHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = dialogTextSecondary
                    )
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = profilesColor(MaterialTheme.colorScheme.error, ProfilesDarkPalette.DangerText)
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isLoading
                    ) {
                        Text(
                            text = strings.cancel,
                            color = dialogAccent
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            if (selectedType == ProfileSourceType.Local) {
                                selectedLocalFilePath?.let { path ->
                                    onImportLocal(path)
                                }
                            } else {
                                isLoading = true
                                errorMessage = null
                                onImportRemote(profileName, profileUrl) { ok, err ->
                                    isLoading = false
                                    if (!ok) errorMessage = err
                                }
                            }
                        },
                        enabled = canSubmit,
                        shape = CircleShape,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (canSubmit) {
                                dialogAccent
                            } else {
                                dialogBorder
                            }
                        )
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = strings.submit,
                            color = if (canSubmit) dialogAccent else dialogTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceOptionItem(
    title: String,
    selected: Boolean,
    isLocal: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val activeColor = profilesColor(MaterialTheme.colorScheme.primary, ProfilesDarkPalette.AccentLink)
    val tintColor = if (selected) activeColor else activeColor.copy(alpha = 0.85f)
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(profilesColor(Color.White, ProfilesDarkPalette.CardSurfaceAlt))
            .then(
                if (selected) {
                    Modifier.border(
                        width = 1.dp,
                        color = activeColor.copy(alpha = 0.55f),
                        shape = shape
                    )
                } else {
                    Modifier.border(
                        width = 1.dp,
                        color = profilesColor(Color.Transparent, ProfilesDarkPalette.BorderMuted),
                        shape = shape
                    )
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(modifier = Modifier.size(30.dp)) {
            val stroke = Stroke(width = size.minDimension * 0.085f, cap = StrokeCap.Round)
            if (isLocal) {
                val docPath = Path().apply {
                    moveTo(size.width * 0.22f, size.height * 0.12f)
                    lineTo(size.width * 0.56f, size.height * 0.12f)
                    lineTo(size.width * 0.78f, size.height * 0.34f)
                    lineTo(size.width * 0.78f, size.height * 0.88f)
                    lineTo(size.width * 0.22f, size.height * 0.88f)
                    close()
                }
                drawPath(docPath, color = tintColor, style = stroke)
                drawLine(
                    color = tintColor,
                    start = Offset(size.width * 0.56f, size.height * 0.12f),
                    end = Offset(size.width * 0.56f, size.height * 0.34f),
                    strokeWidth = size.minDimension * 0.075f
                )
                drawLine(
                    color = tintColor,
                    start = Offset(size.width * 0.56f, size.height * 0.34f),
                    end = Offset(size.width * 0.78f, size.height * 0.34f),
                    strokeWidth = size.minDimension * 0.075f
                )
                val arrowX = size.width * 0.76f
                val arrowY = size.height * 0.72f
                drawLine(
                    color = tintColor,
                    start = Offset(arrowX, arrowY + size.height * 0.14f),
                    end = Offset(arrowX, arrowY - size.height * 0.06f),
                    strokeWidth = size.minDimension * 0.08f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = tintColor,
                    start = Offset(arrowX - size.width * 0.09f, arrowY + size.height * 0.02f),
                    end = Offset(arrowX, arrowY - size.height * 0.06f),
                    strokeWidth = size.minDimension * 0.08f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = tintColor,
                    start = Offset(arrowX + size.width * 0.09f, arrowY + size.height * 0.02f),
                    end = Offset(arrowX, arrowY - size.height * 0.06f),
                    strokeWidth = size.minDimension * 0.08f,
                    cap = StrokeCap.Round
                )
            } else {
                val pillW = size.width * 0.44f
                val pillH = size.height * 0.26f
                val topY = size.height * 0.37f
                drawRoundRect(
                    color = tintColor,
                    topLeft = Offset(size.width * 0.14f, topY),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
                    style = stroke
                )
                drawRoundRect(
                    color = tintColor,
                    topLeft = Offset(size.width * 0.42f, topY),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
                    style = stroke
                )
            }
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = tintColor,
            fontWeight = FontWeight.Normal
        )
    }
}