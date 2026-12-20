package com.reid.clash

import android.content.Intent
import android.net.VpnService
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.util.Log

class MihomoVpnService : VpnService() {

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        when (intent?.action) {
            ACTION_START -> {
                runCatching {
                    startVpn()
                }.onFailure { error ->
                    currentTunFd = -1

                    Log.e(
                        LOG_TAG,
                        "VPN 启动失败",
                        error
                    )

                    stopSelf()
                }
            }

            ACTION_STOP -> {
                stopVpn()
            }
        }

        return START_STICKY
    }

    private fun startVpn() {
        if (currentTunFd >= 0) {
            return
        }

        val builder =
            Builder()
                .setSession("Clash Platform")
                .setMtu(1400)
                .addAddress(
                    "172.19.0.1",
                    30
                )
                .addRoute(
                    "0.0.0.0",
                    0
                )
                .addDnsServer(
                    "172.19.0.2"
                )

        /*
         * 排除当前 App，避免 Mihomo 自己的出站连接
         * 再次进入自己的 VPN，形成回环。
         */
        builder.addDisallowedApplication(
            packageName
        )

        val descriptor =
            builder.establish()
                ?: throw IllegalStateException(
                    "VpnService.Builder.establish() 返回 null"
                )

        /*
         * 将 TUN fd 的所有权交给 native 层。
         * detachFd() 后不能再关闭 descriptor。
         */
        val detachedFd =
            descriptor.detachFd()

        if (detachedFd < 0) {
            throw IllegalStateException(
                "VPN TUN fd 无效：$detachedFd"
            )
        }

        currentTunFd = detachedFd

        Log.i(
            LOG_TAG,
            "VPN TUN 已建立，fd=$detachedFd"
        )
    }

    private fun stopVpn() {
        val fd = currentTunFd

        currentTunFd = -1

        if (fd >= 0) {
            runCatching {
                ParcelFileDescriptor
                    .adoptFd(fd)
                    .close()
            }.onFailure { error ->
                Log.w(
                    LOG_TAG,
                    "关闭 VPN TUN fd 失败",
                    error
                )
            }
        }

        stopSelf()
    }

    override fun onRevoke() {
        stopVpn()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }

    override fun onBind(
        intent: Intent
    ): IBinder? {
        return super.onBind(intent)
    }

    companion object {
        private const val LOG_TAG =
            "MihomoVpnService"

        const val ACTION_START =
            "com.reid.clash.action.START_VPN"

        const val ACTION_STOP =
            "com.reid.clash.action.STOP_VPN"

        @Volatile
        var currentTunFd: Int = -1
            private set
    }
}