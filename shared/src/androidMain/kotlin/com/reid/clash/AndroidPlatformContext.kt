package com.reid.clash

import android.content.Context
import com.reid.clash.core.TrafficSample

object AndroidPlatformContext {

    var applicationContext: Context? = null
        private set

    /**
     * 由 androidApp 的 MainActivity 注入，
     * 供 shared 的 Android actual 实现读取实时流量。
     */
    var trafficSampleProvider: (suspend (String) -> TrafficSample)? = null

    fun initialize(context: Context) {
        applicationContext = context.applicationContext
    }

    fun requireContext(): Context {
        return applicationContext
            ?: throw IllegalStateException(
                "AndroidPlatformContext has not been initialized."
            )
    }
}