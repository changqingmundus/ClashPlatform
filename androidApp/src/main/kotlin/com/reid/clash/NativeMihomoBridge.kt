
package com.reid.clash

import android.Android as MihomoAndroid
import java.io.File

object NativeMihomoBridge {

    fun start(configFile: File, tunFd: Int) {
        require(configFile.exists() && configFile.isFile) {
            "运行配置不存在：${configFile.absolutePath}"
        }

        require(tunFd >= 0) {
            "无效的 TUN fd：$tunFd"
        }

        val homeDir = configFile.parentFile
            ?: error("无法获取 Mihomo HomeDir")

        require(homeDir.exists() || homeDir.mkdirs()) {
            "无法创建 Mihomo 运行目录：${homeDir.absolutePath}"
        }

        MihomoAndroid.startMihomo(
            configFile.readBytes(),
            tunFd.toLong(),
            homeDir.absolutePath
        )
    }

    fun stop() {
        MihomoAndroid.stopMihomo()
    }
}
