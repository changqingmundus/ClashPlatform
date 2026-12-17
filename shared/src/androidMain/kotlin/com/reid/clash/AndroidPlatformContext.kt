package com.reid.clash

import android.content.Context

/**
 * Android 全局 Context。
 *
 * 由 MainActivity 初始化，供 shared 模块的 Android actual 实现使用。
 */
object AndroidPlatformContext {

    var applicationContext: Context? = null
        private set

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