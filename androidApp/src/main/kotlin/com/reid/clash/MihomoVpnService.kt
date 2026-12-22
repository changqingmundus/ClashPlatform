package com.reid.clash

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MihomoVpnService : VpnService() {

    private val mihomoExecutor: ExecutorService =
        Executors.newSingleThreadExecutor()

    @Volatile
    private var stopping = false

    @Volatile
    private var fdOwnedByGo = false

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        Log.i(LOG_TAG, "onStartCommand action=${intent?.action}")

        when (intent?.action) {
            ACTION_START -> {
                runCatching {
                    stopping = false
                    startForegroundNotification()
                    startVpn()
                }.onFailure { error ->
                    Log.e(LOG_TAG, "VPN 启动失败", error)
                    fdOwnedByGo = false
                    closeCurrentTunFd()
                    stopForegroundCompat()
                    stopSelf()
                }
            }

            ACTION_STOP -> stopVpn()

            else -> Log.w(LOG_TAG, "未知 action：${intent?.action}")
        }

        return START_NOT_STICKY
    }

    private fun prepareGeoIpDatabase(): File {
        val geoDirectory = File(filesDir, "corecfg")

        if (!geoDirectory.exists() && !geoDirectory.mkdirs()) {
            throw IllegalStateException("无法创建 GeoIP 目录：${geoDirectory.absolutePath}")
        }

        val databaseFile = File(geoDirectory, "Country.mmdb")

        if (databaseFile.exists() && databaseFile.isFile && databaseFile.length() > 0L) {
            Log.i(LOG_TAG, "GeoIP 数据库已存在：${databaseFile.absolutePath}, size=${databaseFile.length()}")
            return databaseFile
        }

        Log.i(LOG_TAG, "开始从 APK assets 复制 GeoIP 数据库")

        val temporaryFile = File(geoDirectory, "Country.mmdb.tmp")

        try {
            assets.open("geo/country.mmdb").use { input ->
                FileOutputStream(temporaryFile).use { output ->
                    input.copyTo(output)
                    output.fd.sync()
                }
            }

            if (!temporaryFile.exists() || temporaryFile.length() <= 0L) {
                throw IllegalStateException("复制后的 GeoIP 数据库为空")
            }

            if (databaseFile.exists() && !databaseFile.delete()) {
                throw IllegalStateException("无法删除旧 GeoIP 数据库")
            }

            if (!temporaryFile.renameTo(databaseFile)) {
                throw IllegalStateException("GeoIP 数据库重命名失败")
            }

            Log.i(LOG_TAG, "GeoIP 数据库复制成功：${databaseFile.absolutePath}, size=${databaseFile.length()}")
            return databaseFile
        } catch (error: Throwable) {
            temporaryFile.delete()
            throw IllegalStateException(
                "GeoIP 数据库初始化失败，请检查 APK 是否包含 assets/geo/country.mmdb",
                error
            )
        }
    }

    private fun startForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "ClashPlatform",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "ClashPlatform 运行状态"
                setShowBadge(false)
            }

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        val notification =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(this, CHANNEL_ID)
                    .setContentTitle("ClashPlatform")
                    .setContentText("VPN 正在运行")
                    .setSmallIcon(android.R.drawable.stat_sys_warning)
                    .setOngoing(true)
                    .setCategory(Notification.CATEGORY_SERVICE)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(this)
                    .setContentTitle("ClashPlatform")
                    .setContentText("VPN 正在运行")
                    .setSmallIcon(android.R.drawable.stat_sys_warning)
                    .setOngoing(true)
                    .setCategory(Notification.CATEGORY_SERVICE)
                    .build()
            }

        startForeground(NOTIFICATION_ID, notification)
        Log.i(LOG_TAG, "前台通知启动成功")
    }

    private fun startVpn() {
        if (currentTunFd >= 0) {
            Log.i(LOG_TAG, "VPN 已运行，先停止旧内核以应用新配置")
            runCatching { NativeMihomoBridge.stop() }
            closeCurrentTunFd()
        }

        fdOwnedByGo = false

        val geoIpDatabase = prepareGeoIpDatabase()

        val descriptor = Builder()
            .setSession("Clash Platform")
            .setMtu(1400)
            .addAddress("172.19.0.1", 30)
            .addRoute("0.0.0.0", 0)
            .addDnsServer("172.19.0.2")
            .addDisallowedApplication(packageName)
            .establish()
            ?: throw IllegalStateException("VpnService.Builder.establish() 返回 null")

        val detachedFd = descriptor.detachFd()

        if (detachedFd < 0) {
            throw IllegalStateException("VPN TUN fd 无效：$detachedFd")
        }

        currentTunFd = detachedFd

        val runtimeConfigFile = File(
            filesDir,
            "corecfg/runtime.generated.yaml"
        )

        if (!runtimeConfigFile.exists() || !runtimeConfigFile.isFile) {
            closeCurrentTunFd()
            throw IllegalStateException("运行配置不存在：${runtimeConfigFile.absolutePath}")
        }

        Log.i(
            LOG_TAG,
            "VPN TUN 已建立，config=${runtimeConfigFile.absolutePath}, " +
                "GeoIP=${geoIpDatabase.absolutePath}, " +
                "GeoIPSize=${geoIpDatabase.length()}, fd=$detachedFd"
        )

        mihomoExecutor.execute {
            try {
                Log.i(LOG_TAG, "后台线程开始调用 Go，fd=$detachedFd")
                fdOwnedByGo = true
                NativeMihomoBridge.start(
                    configFile = runtimeConfigFile,
                    tunFd = detachedFd
                )
                Log.i(LOG_TAG, "Go startMihomo 已返回")
            } catch (error: Throwable) {
                Log.e(LOG_TAG, "Mihomo Go 引擎启动失败", error)
                fdOwnedByGo = false
                runOnMainThread {
                    closeCurrentTunFd()
                    stopForegroundCompat()
                    stopSelf()
                }
            }
        }
    }

    fun protectSocket(fd: Int): Boolean {
        val result = protect(fd)
        Log.d(LOG_TAG, "protect socket fd=$fd result=$result")
        return result
    }

    private fun stopVpn() {
        if (stopping) return
        stopping = true

        Log.i(LOG_TAG, "开始停止 ClashPlatform")

        runCatching {
            NativeMihomoBridge.stop()
        }.onFailure { error ->
            Log.w(LOG_TAG, "停止 Mihomo Go 引擎失败", error)
        }

        closeCurrentTunFd()
        stopForegroundCompat()
        stopSelf()

        Log.i(LOG_TAG, "ClashPlatform 已停止")
    }

    private fun closeCurrentTunFd() {
        val fd = currentTunFd
        currentTunFd = -1
        if (fd < 0) return

        if (fdOwnedByGo) {
            fdOwnedByGo = false
            Log.i(LOG_TAG, "VPN TUN fd 由 Go 内核关闭：$fd")
            return
        }

        runCatching {
            ParcelFileDescriptor.adoptFd(fd).close()
        }.onFailure { error ->
            Log.w(LOG_TAG, "关闭 VPN TUN fd 失败", error)
        }

        Log.i(LOG_TAG, "VPN TUN fd 已关闭：$fd")
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun runOnMainThread(action: () -> Unit) {
        android.os.Handler(mainLooper).post { action() }
    }

    override fun onRevoke() {
        stopVpn()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopVpn()
        mihomoExecutor.shutdownNow()
        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? = super.onBind(intent)

    companion object {
        private const val LOG_TAG = "MihomoVpnService"
        private const val CHANNEL_ID = "mihomo_vpn_channel"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.reid.clash.action.START_VPN"
        const val ACTION_STOP = "com.reid.clash.action.STOP_VPN"

        @Volatile
        var currentTunFd: Int = -1
            private set
    }
}