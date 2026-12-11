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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.FilenameFilter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ProfileSourceType {
    Local,
    Remote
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

fun resolveCoreCfgDir(): File {
    val candidates = listOf(
        File("corecfg"),
        File("../corecfg"),
        File("../../corecfg")
    )
    val dir = candidates.firstOrNull { it.exists() && it.isDirectory } ?: File("corecfg")
    if (!dir.exists()) dir.mkdirs()
    return dir
}

private fun activateProfileFile(sourceFile: File) {
    val coreDir = resolveCoreCfgDir()
    val activeConfig = File(coreDir, "config.yaml")
    if (sourceFile.exists() && sourceFile.canonicalPath != activeConfig.canonicalPath) {
        sourceFile.copyTo(activeConfig, overwrite = true)
    }
}

fun parseProxyGroupsFromYamlFile(yamlFile: File = File(resolveCoreCfgDir(), "config.yaml")): List<ProxyGroupItem> {
    if (!yamlFile.exists() || !yamlFile.isFile) return emptyList()
    val lines = yamlFile.readLines()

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
                    // ✅ 适配最新的 ProxyGroupItem / ProxyNodeItem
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

private fun pickYamlFileFromSystem(): File? {
    val dialog = FileDialog(null as Frame?, "选择 Clash 配置文件", FileDialog.LOAD).apply {
        filenameFilter = FilenameFilter { _, name ->
            name.endsWith(".yaml", ignoreCase = true) || name.endsWith(".yml", ignoreCase = true)
        }
        isVisible = true
    }
    val dir = dialog.directory ?: return null
    val file = dialog.file ?: return null
    return File(dir, file)
}

@Composable
fun ProfilesPage(
    onActiveProfileChanged: ((profileName: String?, configFile: File?) -> Unit)? = null
) {
    val profiles = remember { mutableStateListOf<ProfileCardData>() }
    val coroutineScope = rememberCoroutineScope()

    var selectedProfileId by remember { mutableStateOf<Int?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showMenuFor by remember { mutableStateOf<Int?>(null) }
    var editingProfileId by remember { mutableStateOf<Int?>(null) }
    var editingYamlFile by remember { mutableStateOf<File?>(null) }

    // 启动时自动扫描 corecfg/profiles 下已导入的配置
    LaunchedEffect(Unit) {
        val profilesDir = File(resolveCoreCfgDir(), "profiles")
        if (profilesDir.exists() && profilesDir.isDirectory) {
            val existing = profilesDir.listFiles { f ->
                f.isFile && (f.extension.equals("yaml", true) || f.extension.equals("yml", true))
            }.orEmpty().sortedBy { it.lastModified() }

            existing.forEachIndexed { idx, file ->
                val id = idx + 1
                val timeStr = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
                    .format(Date(file.lastModified()))
                profiles.add(
                    ProfileCardData(
                        id = id,
                        name = file.nameWithoutExtension,
                        filePath = file.absolutePath,
                        updatedText = "更新于 $timeStr",
                        isRemote = false
                    )
                )
            }
            val first = profiles.firstOrNull()
            if (first != null) {
                selectedProfileId = first.id
                val f = File(first.filePath)
                activateProfileFile(f)
                onActiveProfileChanged?.invoke(first.name, f)
            } else {
                onActiveProfileChanged?.invoke(null, null)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (profiles.isEmpty()) {
            Button(
                onClick = { showCreateDialog = true },
                modifier = Modifier.align(Alignment.Center)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text("新配置")
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 220.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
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
                        onClick = {
                            selectedProfileId = profile.id
                            val f = File(profile.filePath)
                            activateProfileFile(f)
                            onActiveProfileChanged?.invoke(profile.name, f)
                        },
                        onMenuClick = {
                            showMenuFor = profile.id
                        }
                    )
                }

                item(key = "new-profile") {
                    NewProfileCard(
                        onClick = { showCreateDialog = true }
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateProfileDialog(
            onDismiss = { showCreateDialog = false },
            onImportLocal = { selectedFile ->
                val profilesDir = File(resolveCoreCfgDir(), "profiles").apply { mkdirs() }
                val targetFile = File(profilesDir, selectedFile.name)
                selectedFile.copyTo(targetFile, overwrite = true)

                val newId = (profiles.maxOfOrNull { it.id } ?: 0) + 1
                val displayName = selectedFile.nameWithoutExtension
                profiles.add(
                    ProfileCardData(
                        id = newId,
                        name = displayName,
                        filePath = targetFile.absolutePath,
                        updatedText = "刚刚导入 · 本地",
                        isRemote = false
                    )
                )
                selectedProfileId = newId
                activateProfileFile(targetFile)
                onActiveProfileChanged?.invoke(displayName, targetFile)
                showCreateDialog = false
            },
            onImportRemote = { name, url, onResult ->
                coroutineScope.launch {
                    val result = withContext(Dispatchers.IO) {
                        try {
                            val conn = (URL(url.trim()).openConnection() as HttpURLConnection).apply {
                                connectTimeout = 10_000
                                readTimeout = 15_000
                                setRequestProperty("User-Agent", "ClashPlatform/1.0")
                            }
                            if (conn.responseCode !in 200..299) {
                                return@withContext Result.failure<File>(
                                    IllegalStateException("下载失败 (HTTP ${conn.responseCode})")
                                )
                            }
                            val content = conn.inputStream.bufferedReader().use { it.readText() }
                            conn.disconnect()

                            if (content.isBlank()) {
                                return@withContext Result.failure<File>(
                                    IllegalStateException("下载的配置内容为空")
                                )
                            }

                            val safeName = name.trim().ifBlank { "remote_${System.currentTimeMillis()}" }
                                .replace(Regex("""[\\/:*?"<>|]"""), "_")
                            val profilesDir = File(resolveCoreCfgDir(), "profiles").apply { mkdirs() }
                            val targetFile = File(profilesDir, "$safeName.yaml")
                            targetFile.writeText(content)
                            Result.success(targetFile)
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                    }

                    result.onSuccess { savedFile ->
                        val newId = (profiles.maxOfOrNull { it.id } ?: 0) + 1
                        val displayName = name.trim().ifBlank { savedFile.nameWithoutExtension }
                        profiles.add(
                            ProfileCardData(
                                id = newId,
                                name = displayName,
                                filePath = savedFile.absolutePath,
                                updatedText = "刚刚更新 · 远程",
                                isRemote = true,
                                sourceUrl = url.trim()
                            )
                        )
                        selectedProfileId = newId
                        activateProfileFile(savedFile)
                        onActiveProfileChanged?.invoke(displayName, savedFile)
                        onResult(true, null)
                        showCreateDialog = false
                    }.onFailure { err ->
                        onResult(false, err.message ?: "导入失败")
                    }
                }
            }
        )
    }

    val menuProfile = profiles.firstOrNull { it.id == showMenuFor }

    // 选项弹窗（编辑 / 删除）
    if (menuProfile != null) {
        Dialog(onDismissRequest = { showMenuFor = null }) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 340.dp, max = 400.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFFE9EFFA),
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Text(
                        text = "选项",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFF28528A),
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
                                contentDescription = "编辑",
                                tint = Color(0xFF28528A),
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = "编辑",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF28528A),
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    File(menuProfile.filePath).delete()
                                    profiles.removeAll { it.id == menuProfile.id }
                                    if (selectedProfileId == menuProfile.id) {
                                        val next = profiles.firstOrNull()
                                        selectedProfileId = next?.id
                                        if (next != null) {
                                            val nf = File(next.filePath)
                                            activateProfileFile(nf)
                                            onActiveProfileChanged?.invoke(next.name, nf)
                                        } else {
                                            File(resolveCoreCfgDir(), "config.yaml").delete()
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
                                contentDescription = "删除",
                                tint = Color(0xFFC62828),
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = "删除",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFC62828),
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
            mutableStateOf(File(editingProfile.filePath).name)
        }
        var replacementFile by remember(editingProfile.id) {
            mutableStateOf<File?>(null)
        }

        Dialog(onDismissRequest = { editingProfileId = null }) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 380.dp, max = 440.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = Color(0xFFF3F6FC),
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "编辑配置",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color(0xFF28528A),
                        fontWeight = FontWeight.Normal
                    )

                    TextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("名称") },
                        singleLine = true,
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFFDFE4EE),
                            unfocusedContainerColor = Color(0xFFDFE4EE),
                            focusedIndicatorColor = Color(0xFF28528A),
                            unfocusedIndicatorColor = Color(0xFF5A6577)
                        )
                    )

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                editingProfileId = null
                                editingYamlFile = File(editingProfile.filePath)
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, Color(0xFF7B8494))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                tint = Color(0xFF3E4859),
                                modifier = Modifier.size(22.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "编辑配置文件",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFF1F2937),
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "编辑 Clash 配置文件。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF4B5563)
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                val picked = pickYamlFileFromSystem()
                                if (picked != null) {
                                    replacementFile = picked
                                }
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, Color(0xFF7B8494))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = Color(0xFF3E4859),
                                modifier = Modifier.size(22.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "上传配置文件",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFF1F2937),
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = replacementFile?.let { "已选择：${it.name}" } ?: "从本地上传 Clash 配置文件。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (replacementFile != null) Color(0xFF28528A) else Color(0xFF4B5563),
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
                        TextButton(onClick = { editingProfileId = null }) {
                            Text(
                                text = "取消",
                                color = Color(0xFF28528A)
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val idx = profiles.indexOfFirst { it.id == editingProfile.id }
                                if (idx >= 0) {
                                    val oldFile = File(editingProfile.filePath)
                                    val cleanBaseName = nameInput.trim()
                                        .removeSuffix(".yaml")
                                        .removeSuffix(".yml")
                                        .ifBlank { editingProfile.name }
                                        .replace(Regex("""[\\/:*?"<>|]"""), "_")

                                    val profilesDir = File(resolveCoreCfgDir(), "profiles").apply { mkdirs() }
                                    val targetFile = File(profilesDir, "$cleanBaseName.yaml")

                                    val rep = replacementFile
                                    if (rep != null && rep.exists()) {
                                        rep.copyTo(targetFile, overwrite = true)
                                        if (oldFile.exists() && oldFile.canonicalPath != targetFile.canonicalPath) {
                                            oldFile.delete()
                                        }
                                    } else if (oldFile.exists() && oldFile.canonicalPath != targetFile.canonicalPath) {
                                        oldFile.copyTo(targetFile, overwrite = true)
                                        oldFile.delete()
                                    }

                                    val updated = editingProfile.copy(
                                        name = cleanBaseName,
                                        filePath = targetFile.absolutePath,
                                        updatedText = "刚刚编辑"
                                    )
                                    profiles[idx] = updated

                                    if (selectedProfileId == updated.id) {
                                        activateProfileFile(targetFile)
                                        onActiveProfileChanged?.invoke(updated.name, targetFile)
                                    }
                                }
                                editingProfileId = null
                            },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color(0xFF7B8494))
                        ) {
                            Text(
                                text = "保存",
                                color = Color(0xFF28528A),
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // YAML 文本编辑器弹窗
    val yamlFileToEdit = editingYamlFile
    if (yamlFileToEdit != null) {
        var yamlText by remember(yamlFileToEdit.absolutePath) {
            mutableStateOf(if (yamlFileToEdit.exists()) yamlFileToEdit.readText() else "")
        }
        Dialog(onDismissRequest = { editingYamlFile = null }) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 520.dp, max = 680.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "编辑配置文件 - ${yamlFileToEdit.name}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFF28528A),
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
                            fontSize = 13.sp
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { editingYamlFile = null }) {
                            Text("取消", color = Color(0xFF28528A))
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                yamlFileToEdit.parentFile?.mkdirs()
                                yamlFileToEdit.writeText(yamlText)
                                val matched = profiles.firstOrNull { it.filePath == yamlFileToEdit.absolutePath }
                                if (matched != null && selectedProfileId == matched.id) {
                                    activateProfileFile(yamlFileToEdit)
                                    onActiveProfileChanged?.invoke(matched.name, yamlFileToEdit)
                                }
                                editingYamlFile = null
                            },
                            shape = CircleShape
                        ) {
                            Text("保存配置")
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
    onClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (isActive) {
            Color(0xFF28528A)
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "profile-background"
    )

    val contentColor by animateColorAsState(
        targetValue = if (isActive) {
            Color.White
        } else {
            MaterialTheme.colorScheme.onSurface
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
                        color = MaterialTheme.colorScheme.outlineVariant,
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
                contentDescription = "更多",
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun NewProfileCard(
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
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
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = "新配置",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CreateProfileDialog(
    onDismiss: () -> Unit,
    onImportLocal: (File) -> Unit,
    onImportRemote: (name: String, url: String, onResult: (Boolean, String?) -> Unit) -> Unit
) {
    var selectedType by remember { mutableStateOf(ProfileSourceType.Local) }
    var selectedLocalFile by remember { mutableStateOf<File?>(null) }
    var profileName by remember { mutableStateOf("") }
    var profileUrl by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val canSubmit = !isLoading && when (selectedType) {
        ProfileSourceType.Local -> selectedLocalFile != null
        ProfileSourceType.Remote -> profileUrl.isNotBlank()
    }

    Dialog(onDismissRequest = { if (!isLoading) onDismiss() }) {
        Surface(
            modifier = Modifier
                .widthIn(min = 380.dp, max = 460.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = Color.White,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "创建配置",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Normal
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SourceOptionItem(
                        title = "本地",
                        selected = selectedType == ProfileSourceType.Local,
                        isLocal = true,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            selectedType = ProfileSourceType.Local
                            errorMessage = null
                        }
                    )

                    SourceOptionItem(
                        title = "远程",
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
                            .background(Color(0xFFD8E5FA))
                            .clickable {
                                val picked = pickYamlFileFromSystem()
                                if (picked != null) {
                                    selectedLocalFile = picked
                                    errorMessage = null
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selectedLocalFile == null) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "选择配置文件",
                                tint = Color(0xFF0E2647),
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
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = selectedLocalFile!!.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFF0E2647),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "点击重新选择文件",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF28528A)
                                )
                            }
                        }
                    }

                    Text(
                        text = "* 本地类型需要您上传一个 Clash 配置。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    OutlinedTextField(
                        value = profileName,
                        onValueChange = { profileName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("配置名称") },
                        placeholder = { Text("例如：主力节点") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = profileUrl,
                        onValueChange = {
                            profileUrl = it
                            errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("配置 URL") },
                        placeholder = { Text("https://example.com/config.yaml") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Text(
                        text = "* 远程类型需要您提供一个 Clash 配置的链接。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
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
                            text = "取消",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            if (selectedType == ProfileSourceType.Local) {
                                selectedLocalFile?.let { onImportLocal(it) }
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
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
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
                        Text("提交")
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
    val activeColor = MaterialTheme.colorScheme.primary
    val tintColor = if (selected) activeColor else activeColor.copy(alpha = 0.85f)
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(Color.White)
            .then(
                if (selected) {
                    Modifier.border(
                        width = 1.dp,
                        color = activeColor.copy(alpha = 0.35f),
                        shape = shape
                    )
                } else {
                    Modifier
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