package com.reid.clash.platform

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

actual fun formatProfileTime(timestamp: Long): String {
    return SimpleDateFormat(
        "MM-dd HH:mm",
        Locale.getDefault()
    ).format(Date(timestamp))
}