package com.reid.clash.core

import com.reid.clash.main.pages.ActiveConnectionInfo
import com.reid.clash.main.pages.ExternalReferenceInfo
import com.reid.clash.main.pages.PersistentTrafficStats
import com.reid.clash.main.pages.RealtimeTrafficSpeeds

data class TrafficSample(
    val speeds: RealtimeTrafficSpeeds,
    val deltaStats: PersistentTrafficStats,
    val activeConnections: Long = 0L,
    val activeConnectionsList: List<ActiveConnectionInfo> = emptyList(),
    val externalRefsList: List<ExternalReferenceInfo> = emptyList()
)