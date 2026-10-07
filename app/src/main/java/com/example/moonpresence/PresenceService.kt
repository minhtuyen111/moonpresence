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

class PresenceService : Service() {

    companion object {

        private const val CHANNEL_ID =
            "moonpresence_presence"

        private const val NOTIFICATION_ID =
            10001

        private const val TICK_INTERVAL =
            50L

        init {
            System.loadLibrary("moonpresence")
        }
    }

    private external fun nativeStart(
        appId: Long,
        activityName: String,
        details: String,
        state: String,
        imageKey: String
    )

    private external fun nativeTick()

    private external fun nativeStop()

    private val handler =
        Handler(Looper.getMainLooper())

    private var running = false

    private val ticker =
        object : Runnable {

            override fun run() {

                if (!running) {
                    return
                }

                try {
                    nativeTick()
                } catch (_: Throwable) {
                }

                if (running) {
                    handler.postDelayed(
                        this,
                        TICK_INTERVAL
                    )
                }
            }
        }

    override fun onCreate() {
        super.onCreate()

        createNotificationChannel()

        val notification =
            createNotification()

        try {

            if (Build.VERSION.SDK_INT >= 29) {

                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo
                        .FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )

            } else {

                startForeground(
                    NOTIFICATION_ID,
                    notification
                )
            }

        } catch (_: Throwable) {
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        try {

            val appId =
                intent?.getLongExtra(
                    "app_id",
                    0L
                ) ?: 0L

            val activityName =
                intent?.getStringExtra(
                    "activity_name"
                ) ?: ""

            val details =
                intent?.getStringExtra(
                    "details"
                ) ?: ""

            val state =
                intent?.getStringExtra(
                    "state"
                ) ?: ""

            val imageKey =
                intent?.getStringExtra(
                    "image_key"
                ) ?: ""

            if (
                appId > 0L &&
                activityName.isNotBlank()
            ) {

                stopTicker()

                nativeStart(
                    appId,
                    activityName,
                    details,
                    state,
                    imageKey
                )

                startTicker()

            } else {

                restoreSavedPresence()
            }

        } catch (_: Throwable) {
        }

        return START_STICKY
    }

    private fun restoreSavedPresence() {

        try {

            val prefs =
                getSharedPreferences(
                    "moonpresence",
                    MODE_PRIVATE
                )

            val appIdText =
                prefs.getString(
                    "app_id",
                    ""
                ) ?: ""

            val appId =
                appIdText.toLongOrNull()
                    ?: return

            val activityName =
                prefs.getString(
                    "activity_name",
                    ""
                ) ?: ""

            if (activityName.isBlank()) {
                return
            }

            val details =
                prefs.getString(
                    "details",
                    ""
                ) ?: ""

            val state =
                prefs.getString(
                    "state",
                    ""
                ) ?: ""

            val imageKey =
                prefs.getString(
                    "image_key",
                    ""
                ) ?: ""

            stopTicker()

            nativeStart(
                appId,
                activityName,
                details,
                state,
                imageKey
            )

            startTicker()

        } catch (_: Throwable) {
        }
    }

    private fun startTicker() {

        if (running) {
            return
        }

        running = true

        handler.removeCallbacks(ticker)

        handler.post(ticker)
    }

    private fun stopTicker() {

        running = false

        handler.removeCallbacks(ticker)
    }

    private fun createNotificationChannel() {

        if (
            Build.VERSION.SDK_INT <
            Build.VERSION_CODES.O
        ) {
            return
        }

        val manager =
            getSystemService(
                NotificationManager::class.java
            )

        val channel =
            NotificationChannel(
                CHANNEL_ID,
                "MoonPresence",
                NotificationManager.IMPORTANCE_LOW
            ).apply {

                description =
                    "Discord Rich Presence background service"

                setShowBadge(false)
            }

        manager.createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {

        return if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.O
        ) {

            Notification.Builder(
                this,
                CHANNEL_ID
            )
                .setContentTitle(
                    "MoonPresence"
                )
                .setContentText(
                    "Discord Rich Presence đang chạy"
                )
                .setSmallIcon(
                    android.R.drawable.ic_media_play
                )
                .setOngoing(true)
                .setShowWhen(false)
                .build()

        } else {

            Notification.Builder(this)
                .setContentTitle(
                    "MoonPresence"
                )
                .setContentText(
                    "Discord Rich Presence đang chạy"
                )
                .setSmallIcon(
                    android.R.drawable.ic_media_play
                )
                .setOngoing(true)
                .setShowWhen(false)
                .build()
        }
    }

    override fun onDestroy() {

        stopTicker()

        try {
            nativeStop()
        } catch (_: Throwable) {
        }

        super.onDestroy()
    }

    override fun onBind(
        intent: Intent?
    ): IBinder? {
        return null
    }
}