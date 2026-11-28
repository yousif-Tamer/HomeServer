package com.homeserver.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.homeserver.app.MainActivity
import com.homeserver.app.server.KtorServerEngine
import com.homeserver.app.system.AssetSyncManager
import com.homeserver.app.system.NetworkManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import java.io.File

enum class ServiceAction { START, STOP }

class ServerForegroundService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private var serverEngine: KtorServerEngine? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private lateinit var networkManager: NetworkManager

    override fun onCreate() {
        super.onCreate()
        networkManager = NetworkManager(this)
        networkManager.startMonitoring()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ServiceAction.START.name

        if (action == ServiceAction.START.name) {
            startServerService()
        } else if (action == ServiceAction.STOP.name) {
            stopServerService()
        }

        return START_STICKY
    }

    private fun startServerService() {
        acquireLocks()
        val baseDir = AssetSyncManager.syncAssetsIfNeeded(this)
        val ip = networkManager.resolveLocalIpAddress()

        startForeground(NOTIFICATION_ID, buildNotification(ip))

        if (serverEngine == null) {
            serverEngine = KtorServerEngine(applicationContext, "0.0.0.0", 8080)
            serverEngine?.start(baseDir)
        }
    }

    private fun stopServerService() {
        serverEngine?.stop()
        serverEngine = null
        releaseLocks()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireLocks() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HomeServer:WakeLock").apply {
            setReferenceCounted(false)
            acquire(24 * 60 * 60 * 1000L) // 24 ساعة أمان
        }

        val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        wifiLock = wifiManager.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "HomeServer:WifiLock").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun releaseLocks() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
            if (wifiLock?.isHeld == true) wifiLock?.release()
        } catch (_: Exception) {}
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "HomeServer Service Channel",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "قناة إشعار تشغيل السيرفر المحلي في الخلفية"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(ip: String): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("HomeServer يعمل الآن")
            .setContentText("العنوان المحلي: http://$ip:8080")
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        networkManager.stopMonitoring()
        releaseLocks()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "home_server_channel"
        const val NOTIFICATION_ID = 1001
    }
}