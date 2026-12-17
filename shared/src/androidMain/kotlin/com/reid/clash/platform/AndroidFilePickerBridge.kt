package com.reid.clash.platform

import android.net.Uri
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Android 文件选择器桥接。
 *
 * shared 模块不直接依赖 androidx.activity。
 * Activity 负责启动文件选择器，并将 Uri 回传给这里。
 */
object AndroidFilePickerBridge {

    private var launcher: ((String) -> Unit)? = null

    private var pending: CancellableContinuation<Uri?>? = null

    /**
     * 注册 Activity 提供的文件选择器启动方法。
     */
    fun register(launcher: (String) -> Unit) {
        this.launcher = launcher
    }

    /**
     * 注销 Activity。
     */
    fun unregister() {
        launcher = null

        pending?.let {
            if (it.isActive) {
                it.resume(null)
            }
        }

        pending = null
    }

    /**
     * Activity 收到文件选择结果后调用。
     */
    fun onResult(uri: Uri?) {
        val continuation = pending
        pending = null

        if (continuation != null && continuation.isActive) {
            continuation.resume(uri)
        }
    }

    /**
     * 请求选择文件。
     */
    suspend fun pick(title: String): Uri? =
        suspendCancellableCoroutine { continuation ->

            val currentLauncher = launcher

            if (currentLauncher == null) {
                continuation.resume(null)
                return@suspendCancellableCoroutine
            }

            if (pending != null) {
                continuation.resume(null)
                return@suspendCancellableCoroutine
            }

            pending = continuation

            continuation.invokeOnCancellation {
                if (pending === continuation) {
                    pending = null
                }
            }

            try {
                currentLauncher.invoke(title)
            } catch (e: Exception) {
                if (pending === continuation) {
                    pending = null
                }

                if (continuation.isActive) {
                    continuation.resume(null)
                }
            }
        }
}