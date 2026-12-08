package com.reid.clash.main.overview

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text

@Composable
fun RunningStatus(
    appStatus: AppStatus,
    noProfileTip: String?,
    idleTip: String?,
    statusContent: @Composable () -> Unit
) {
    Column {
        // 原版 FilledBlock 的容器已确认。
        // 内部状态主体尚未从 JADX 成功恢复。
        FilledBlock {
            statusContent()
        }

        val tip = when (appStatus) {
            AppStatus.NoProfile -> noProfileTip
            AppStatus.Idle -> idleTip
            else -> null
        }

        AnimatedVisibility(
            visible = tip != null
        ) {
            Column {
                Spacer(modifier = Modifier.height(10.dp))

                Crossfade(
                    targetState = tip
                ) { message ->
                    if (message != null) {
                        Warning(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(message)
                        }
                    }
                }
            }
        }
    }
}