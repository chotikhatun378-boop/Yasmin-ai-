package com.example.assistant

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
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

const val SCREEN_CHANNEL_ID = "yesmin_screen_channel"
const val SCREEN_NOTIFICATION_ID = 1002
const val ACTION_STOP_SCREEN_SERVICE = "com.example.action.STOP_SCREEN_SERVICE"

/**
 * Foreground service required by Android 10+ / 14+ before initializing MediaProjection.
 * Keeps screen sharing transparent with a persistent Stop action.
 */
class ScreenCaptureService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_SCREEN_SERVICE) {
            onStopRequested?.invoke()
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                SCREEN_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(SCREEN_NOTIFICATION_ID, notification)
        }
        onServiceReady?.invoke()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        onServiceReady = null
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                SCREEN_CHANNEL_ID,
                getString(R.string.screen_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.screen_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }

        val openPending = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPending = PendingIntent.getService(
            this,
            2,
            Intent(this, ScreenCaptureService::class.java).apply {
                action = ACTION_STOP_SCREEN_SERVICE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, SCREEN_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("YESMIN AI • Screen Vision Active")
            .setContentText("Screen sharing is active only for analysis you request.")
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.action_stop), stopPending)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        var onServiceReady: (() -> Unit)? = null
        var onStopRequested: (() -> Unit)? = null

        fun start(context: Context, onReady: () -> Unit) {
            onServiceReady = onReady
            val intent = Intent(context, ScreenCaptureService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ScreenCaptureService::class.java))
        }
    }
}
