package com.example.moonpresence

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager

/** Chạy ngầm liên tục cho tới khi bấm Dừng. */
class PresenceService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var wakeLock: PowerManager.WakeLock? = null
    private var tickCount = 0L

    private val ticker = object : Runnable {
        override fun run() {
            Native.nativeTick()
            // ~5 giây lưu refresh token mới (token tự đổi theo thời gian)
            if (++tickCount % 300L == 0L) {
                val t = Native.nativeGetRefreshToken()
                val p = Store.prefs(this@PresenceService)
                if (t.isNotEmpty() && t != p.getString("refresh", "")) {
                    p.edit().putString("refresh", t).apply()
                }
            }
            handler.postDelayed(this, 16)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun goForeground() {
        val channelId = "presence"
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(channelId, "Rich Presence", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channelId)
        else Notification.Builder(this)
        val n = builder
            .setContentTitle("Lê Minh Tuyến")
            .setContentText("Đang giữ Rich Presence • bấm Dừng trong app để tắt")
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(1, n)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground()

        if (wakeLock == null) {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "moonpresence:presence")
                .apply { acquire() }
        }

        if (intent == null) {
            // Hệ thống khởi động lại service sau khi bị kill: nối lại Discord bằng token đã lưu
            val p = Store.prefs(this)
            val appId = p.getString("appId", "")?.toLongOrNull()
            val refresh = p.getString("refresh", "") ?: ""
            if (!p.getBoolean("running", false) || appId == null || refresh.isEmpty()) {
                stopSelf()
                return START_NOT_STICKY
            }
            Native.nativeConnectWithRefresh(appId, refresh.toByteArray(Charsets.UTF_8))
            Store.applyPresence(p)
        }

        handler.removeCallbacks(ticker)
        handler.post(ticker)
        return START_STICKY
    }

    // Vuốt tắt app khỏi đa nhiệm: service vẫn chạy, không làm gì cả
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        super.onDestroy()
    }
}
