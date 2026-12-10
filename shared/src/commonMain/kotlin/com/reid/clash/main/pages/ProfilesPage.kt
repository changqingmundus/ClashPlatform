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
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

private fun resolveCoreCfgDir(): File {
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
fun ProfilesPage() {
    val profiles = remember { mutableStateListOf<ProfileCardData>() }
    val coroutineScope = rememberCoroutineScope()

    var selectedProfileId by remember { mutableStateOf<Int?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showMenuFor by remember { mutableStateOf<Int?>(null) }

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
            if (profiles.isNotEmpty()) {
                selectedProfileId = profiles.first().id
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
                            activateProfileFile(File(profile.filePath))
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
                profiles.add(
                    ProfileCardData(
                        id = newId,
                        name = selectedFile.nameWithoutExtension,
                        filePath = targetFile.absolutePath,
                        updatedText = "刚刚导入 · 本地",
                        isRemote = false
                    )
                )
                selectedProfileId = newId
                activateProfileFile(targetFile)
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
                        profiles.add(
                            ProfileCardData(
                                id = newId,
                                name = name.trim().ifBlank { savedFile.nameWithoutExtension },
                                filePath = savedFile.absolutePath,
                                updatedText = "刚刚更新 · 远程",
                                isRemote = true,
                                sourceUrl = url.trim()
                            )
                        )
                        selectedProfileId = newId
                        activateProfileFile(savedFile)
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

    if (menuProfile != null) {
        AlertDialog(
            onDismissRequest = { showMenuFor = null },
            title = { Text(menuProfile.name) },
            text = { Text("确定要删除此配置文件吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        File(menuProfile.filePath).delete()
                        profiles.removeAll { it.id == menuProfile.id }
                        if (selectedProfileId == menuProfile.id) {
                            val next = profiles.firstOrNull()
                            selectedProfileId = next?.id
                            if (next != null) activateProfileFile(File(next.filePath))
                        }
                        showMenuFor = null
                    }
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMenuFor = null }) {
                    Text("取消")
                }
            }
        )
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

                // 顶部“本地 / 远程”选择项（对齐右侧白底细边框卡片风格）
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
                    // 大号浅蓝圆角上传卡片（复刻右侧 + 号拖拽/点击区）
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