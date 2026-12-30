package com.ai2sh.hidbt.core.bluetooth

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.ai2sh.hidbt.MainActivity
import com.ai2sh.hidbt.R

/**
 * Keeps the connection while another app is on screen. Android unregisters a HID app that is neither visible nor
 * running a foreground service. [HidConnection] starts and stops it.
 */
class HidService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_DISCONNECT) {
            HidConnection.disconnect() // Stops this service once the host is gone.
            return START_NOT_STICKY
        }
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            } else startForeground(NOTIFICATION_ID, notification())
        } catch (_: IllegalStateException) {
            stopSelf() // The app left the screen first. The connection then ends as it would without this service.
        }
        return START_NOT_STICKY
    }

    /** Swiping the app away from the recent apps closes the connection. */
    override fun onTaskRemoved(rootIntent: Intent?) = HidConnection.disconnect()

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Connection", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        val disconnect = PendingIntent.getService(this, 0,
            Intent(this, HidService::class.java).setAction(ACTION_DISCONNECT), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_keyboard)
            .setContentTitle(HidConnection.hostName?.let { "Connected to $it" } ?: "Bluetooth keyboard active")
            .setContentText("This phone is a keyboard and touchpad.")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Disconnect", disconnect).build())
            .setOngoing(true)
            .apply { if (Build.VERSION.SDK_INT >= 31) setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE) }
            .build()
    }

    companion object {
        private const val ACTION_DISCONNECT = "com.ai2sh.hidbt.DISCONNECT"
        private const val CHANNEL_ID = "connection"
        private const val NOTIFICATION_ID = 1

        /** Starts the service or refreshes its notification when [needed], and stops it otherwise. */
        fun sync(context: Context, needed: Boolean) {
            val intent = Intent(context, HidService::class.java)
            if (!needed) {
                context.stopService(intent)
                return
            }
            try {
                // Not startForegroundService: stopping before startForeground runs would then crash the app.
                context.startService(intent)
            } catch (_: IllegalStateException) {
                // Not allowed from the background.
            }
        }
    }
}
