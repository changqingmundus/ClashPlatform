package com.reid.clash

object NativeMihomoBridge {

    init {
        System.loadLibrary("mihomo_bridge")
    }

    external fun nativeStart(
        executablePath: String,
        workingDirectory: String,
        configPath: String,
        tunFd: Int
    ): Int

    external fun nativeIsAlive(
        pid: Int
    ): Boolean

    external fun nativeStop(
        pid: Int
    )
}