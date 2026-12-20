package com.reid.clash.platform

import androidx.compose.runtime.Composable

/**
 * Windows / macOS 桌面端返回处理。
 * 桌面端不需要 Android 系统返回手势，因此暂时不执行操作。
 */
@Composable
actual fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit
) {
    // Desktop: no system back gesture.
}