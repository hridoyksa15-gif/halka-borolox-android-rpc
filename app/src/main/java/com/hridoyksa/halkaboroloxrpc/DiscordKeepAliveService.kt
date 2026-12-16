package com.hridoyksa.halkaboroloxrpc

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log

class DiscordKeepAliveService : Service() {

    companion object {
        const val ACTION_START =
            "com.hridoyksa.halkaboroloxrpc.START"

        const val ACTION_STOP =
            "com.hridoyksa.halkaboroloxrpc.STOP"

        private const val CHANNEL_ID = "discord_keep_alive"
        private const val NOTIFICATION_ID = 1001

        init {
            System.loadLibrary("halka_rpc")
        }
    }

    private external fun nativeRunCallbacksService(): Boolean
    private external fun nativeClearPresenceService(): Boolean

    private val handler = Handler(Looper.getMainLooper())
    private var running = false

    private val callbackPump = object : Runnable {
        override fun run() {
            if (!running) return

            val result = try {
                nativeRunCallbacksService()
            } catch (error: Exception) {
                Log.e(
                    "HalkaBoroloxRPC",
                    "Service callback pump failed.",
                    error
                )
                false
            }

            if (result && running) {
                handler.postDelayed(this, 16L)
            } else {
                Log.e(
                    "HalkaBoroloxRPC",
                    "Discord callback processing stopped in service."
                )
                stopPump()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {
            ACTION_STOP -> {
                try {
                    nativeClearPresenceService()
                } catch (error: Exception) {
                    Log.e(
                        "HalkaBoroloxRPC",
                        "Could not clear Discord presence.",
                        error
                    )
                }

                stopPump()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START, null -> {
                startForegroundSafely()
                startPump()
            }
        }

        return START_STICKY
    }

    private fun startForegroundSafely() {
        val notification = buildNotification()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(
                NOTIFICATION_ID,
                notification
            )
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Discord Activity",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps Discord Rich Presence active."
            }

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)

        val openPendingIntent = PendingIntent.getActivity(
            this,
            1,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, DiscordKeepAliveService::class.java)
            .setAction(ACTION_STOP)

        val stopPendingIntent = PendingIntent.getService(
            this,
            2,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }

        return builder
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Halka Borolox RPC")
            .setContentText("Discord Rich Presence is active")
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop Activity",
                stopPendingIntent
            )
            .build()
    }

    private fun startPump() {
        if (running) return

        running = true
        handler.removeCallbacks(callbackPump)
        handler.post(callbackPump)

        Log.i(
            "HalkaBoroloxRPC",
            "Discord service callback pump started."
        )
    }

    private fun stopPump() {
        running = false
        handler.removeCallbacks(callbackPump)
    }

    override fun onDestroy() {
        stopPump()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
