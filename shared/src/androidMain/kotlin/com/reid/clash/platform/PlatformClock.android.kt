package com.reid.clash.platform

actual fun platformCurrentTimeMillis(): Long {
    return System.currentTimeMillis()
}