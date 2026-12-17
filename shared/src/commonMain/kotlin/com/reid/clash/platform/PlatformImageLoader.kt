package com.reid.clash.platform

import androidx.compose.ui.graphics.ImageBitmap

expect fun loadPreferredPngOrIco(
    baseNames: List<String>,
    targetPx: Int
): ImageBitmap?