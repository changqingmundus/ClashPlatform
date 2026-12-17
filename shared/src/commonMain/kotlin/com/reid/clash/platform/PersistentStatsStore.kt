package com.reid.clash.platform

import com.reid.clash.main.pages.PersistentTrafficStats

expect object PersistentStatsStore {
    fun load(): PersistentTrafficStats

    fun save(stats: PersistentTrafficStats)

    fun clear(): PersistentTrafficStats
}