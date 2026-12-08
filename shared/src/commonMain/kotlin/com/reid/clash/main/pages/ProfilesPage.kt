
package com.reid.clash.main.pages

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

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
                columns = GridCells.Adaptive(minSize = 215.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 5.dp,
                    top = 5.dp,
                    end = 5.dp,
                    bottom = 5.dp
                ),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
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

    val shape = MaterialTheme.shapes.medium

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(2.dp)
            .clip(shape)
            .background(backgroundColor)
            .then(
                if (isActive) {
                    Modifier
                } else {
                    Modifier.border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = shape
                    )
                }
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Top
        ) {
            Text(
                text = profile.updatedText,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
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
            modifier = Modifier.size(32.dp)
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
    val shape = MaterialTheme.shapes.medium

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(2.dp)
            .height(110.dp)
            .clip(shape)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primaryContainer,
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("创建配置")
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("选择配置类型。")

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SourceTypeCard(
                        title = "本地",
                        description = "从本地导入配置",
                        selected = selectedType == ProfileSourceType.Local,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            selectedType = ProfileSourceType.Local
                        }
                    )

                    SourceTypeCard(
                        title = "远程",
                        description = "通过 URL 获取配置",
                        selected = selectedType == ProfileSourceType.Remote,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            selectedType = ProfileSourceType.Remote
                        }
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
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onCreate(selectedType, profileName, profileUrl)
                },
                enabled = selectedType != ProfileSourceType.Remote ||
                    profileUrl.isNotBlank()
            ) {
                Text("创建")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun SourceTypeCard(
    title: String,
    description: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = MaterialTheme.shapes.medium

    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = shape,
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
