package com.example.data.repository

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.AlarmClock
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.ReminderEntity
import com.example.data.local.YesminDao
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

private const val TAG = "ReminderManager"
const val REMINDER_CHANNEL_ID = "yesmin_reminders_channel"
const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
const val EXTRA_REMINDER_ID = "extra_reminder_id"

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_REMINDER_TITLE) ?: "YESMIN AI Reminder"
        val id = intent.getLongExtra(EXTRA_REMINDER_ID, System.currentTimeMillis())

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                REMINDER_CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.reminder_channel_desc)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            id.toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("YESMIN AI Reminder")
            .setContentText(title)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        notificationManager.notify(id.toInt(), notification)
    }
}

class ReminderManager(
    private val context: Context,
    private val dao: YesminDao
) {
    val reminders: Flow<List<ReminderEntity>> = dao.observeReminders()

    suspend fun createReminder(title: String, triggerAtMillis: Long): Long {
        val safeTrigger = maxOf(triggerAtMillis, System.currentTimeMillis() + 60_000L)
        val id = dao.insertReminder(
            ReminderEntity(
                title = title.trim().ifBlank { "Reminder" },
                triggerAtMillis = safeTrigger
            )
        )
        scheduleNotificationAlarm(id, title, safeTrigger)
        return id
    }

    suspend fun setCompleted(id: Long, completed: Boolean) {
        dao.setReminderCompleted(id, completed)
        if (completed) {
            cancelAlarm(id)
        }
    }

    suspend fun deleteReminder(id: Long) {
        cancelAlarm(id)
        dao.deleteReminder(id)
    }

    private fun scheduleNotificationAlarm(id: Long, title: String, triggerAtMillis: Long) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra(EXTRA_REMINDER_TITLE, title)
                putExtra(EXTRA_REMINDER_ID, id)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                id.toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            // Uses setAndAllowWhileIdle (no restricted USE_EXACT_ALARM permission needed)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule local reminder alarm", e)
        }
    }

    private fun cancelAlarm(id: Long) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, ReminderReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                id.toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to cancel reminder alarm", e)
        }
    }

    /** Opens Android Clock app to set a system alarm when requested explicitly. */
    fun openSystemAlarm(label: String, triggerAtMillis: Long): Boolean {
        return try {
            val cal = Calendar.getInstance().apply { timeInMillis = triggerAtMillis }
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_HOUR, cal.get(Calendar.HOUR_OF_DAY))
                putExtra(AlarmClock.EXTRA_MINUTES, cal.get(Calendar.MINUTE))
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Unable to open system alarm intent", e)
            false
        }
    }
}
