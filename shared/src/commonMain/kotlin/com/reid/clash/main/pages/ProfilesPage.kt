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
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

private enum class ProfileSourceType {
    Local,
    Remote
}

/**
 * 仅用于当前界面展示的临时数据模型。
 * 后续接入 Profiles.Profile API 时，再替换为真实数据。
 */
private data class ProfileCardData(
    val id: Int,
    val name: String,
    val updatedText: String,
    val isRemote: Boolean,
    val progress: Float? = null,
    val trafficText: String? = null,
    val expireText: String? = null
)

@Composable
fun ProfilesPage() {
    val profiles = remember { mutableStateListOf<ProfileCardData>() }

    var selectedProfileId by remember { mutableStateOf<Int?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showMenuFor by remember { mutableStateOf<Int?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (profiles.isEmpty()) {
            // 原版空配置状态：居中显示新增配置按钮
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
                contentPadding = PaddingValues(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                        },
                        onMenuClick = {
                            showMenuFor = profile.id
                        }
                    )
                }

                // 原版网格中的最后一个项目：新增配置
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
            onCreate = { type, name, url ->
                val newId = (profiles.maxOfOrNull { it.id } ?: 0) + 1

                profiles.add(
                    ProfileCardData(
                        id = newId,
                        name = name.ifBlank {
                            if (type == ProfileSourceType.Local) {
                                "本地配置"
                            } else {
                                "远程配置"
                            }
                        },
                        updatedText = "刚刚更新",
                        isRemote = type == ProfileSourceType.Remote
                    )
                )

                if (selectedProfileId == null) {
                    selectedProfileId = newId
                }

                showCreateDialog = false
            }
        )
    }

    val menuProfile = profiles.firstOrNull { it.id == showMenuFor }

    if (menuProfile != null) {
        AlertDialog(
            onDismissRequest = { showMenuFor = null },
            title = {
                Text(menuProfile.name)
            },
            text = {
                Text("配置操作")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        profiles.removeAll { it.id == menuProfile.id }
                        if (selectedProfileId == menuProfile.id) {
                            selectedProfileId = profiles.firstOrNull()?.id
                        }
                        showMenuFor = null
                    }
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMenuFor = null }) {
                    Text("关闭")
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
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "profile-background"
    )

    val contentColor by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.onSecondary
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
            .padding(horizontal = 12.dp, vertical = 10.dp),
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

            Spacer(Modifier.height(2.dp))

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
            .height(110.dp)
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
    onCreate: (ProfileSourceType, String, String) -> Unit
) {
    var selectedType by remember { mutableStateOf(ProfileSourceType.Local) }
    var profileName by remember { mutableStateOf("") }
    var profileUrl by remember { mutableStateOf("") }

    val canSubmit = selectedType != ProfileSourceType.Remote || profileUrl.isNotBlank()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .widthIn(min = 380.dp, max = 500.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 10.dp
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

                Text(
                    text = "选择配置类型。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SourceOptionItem(
                        title = "本地",
                        selected = selectedType == ProfileSourceType.Local,
                        isLocal = true,
                        onClick = { selectedType = ProfileSourceType.Local }
                    )

                    SourceOptionItem(
                        title = "远程",
                        selected = selectedType == ProfileSourceType.Remote,
                        isLocal = false,
                        onClick = { selectedType = ProfileSourceType.Remote }
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "* 本地类型需要您上传一个 Clash 配置。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "* 远程类型需要您提供一个 Clash 配置的链接。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("配置名称") },
                    singleLine = true
                )

                if (selectedType == ProfileSourceType.Remote) {
                    OutlinedTextField(
                        value = profileUrl,
                        onValueChange = { profileUrl = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("配置 URL") },
                        placeholder = { Text("https://example.com/config.yaml") },
                        singleLine = true
                    )
                } else {
                    Text(
                        text = "本地文件选择功能尚未接入。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "取消",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            onCreate(selectedType, profileName, profileUrl)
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
    onClick: () -> Unit
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val tintColor = if (selected) {
        activeColor
    } else {
        activeColor.copy(alpha = 0.65f)
    }

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                } else {
                    Color.Transparent
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(modifier = Modifier.size(34.dp)) {
            val stroke = Stroke(width = size.minDimension * 0.085f, cap = StrokeCap.Round)
            if (isLocal) {
                // 文档 + 上传箭头矢量图标
                val fold = size.width * 0.22f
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
                // 右下角箭头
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
                // 链条 / 链接图标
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
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
        )
    }
}