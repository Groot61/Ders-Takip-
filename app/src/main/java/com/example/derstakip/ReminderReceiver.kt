package com.example.derstakip

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.Calendar

class ReminderReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_DAILY = "com.example.derstakip.DAILY_REMINDER"
        const val ACTION_WEEKLY = "com.example.derstakip.WEEKLY_REVIEW"
        private const val CHANNEL_ID = "study_reminders"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        createChannel(context)
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs = context.getSharedPreferences("study", Context.MODE_PRIVATE)
            if (prefs.getBoolean("daily_reminder_enabled", false)) scheduleDaily(context)
            scheduleWeekly(context)
            return
        }
        val prefs = context.getSharedPreferences("study", Context.MODE_PRIVATE)
        when (intent?.action) {
            ACTION_DAILY -> {
                if (prefs.getBoolean("daily_reminder_enabled", false)) {
                    showNotification(context, 7101, "Ders çalışma zamanı", "Bugünkü hedeflerine göz at ve küçük bir adımla başla.")
                    scheduleDaily(context)
                }
            }
            ACTION_WEEKLY -> {
                showNotification(context, 7102, "Haftalık değerlendirmen hazır", "Bu haftaki hedeflerini ve çalışma sürelerini gözden geçir.")
                scheduleWeekly(context)
            }
        }
    }

    private fun showNotification(context: Context, id: Int, title: String, message: String) {
        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(id, notification)
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Ders hatırlatıcıları", NotificationManager.IMPORTANCE_DEFAULT)
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun scheduleDaily(context: Context) {
        val prefs = context.getSharedPreferences("study", Context.MODE_PRIVATE)
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, prefs.getInt("daily_reminder_hour", 18))
            set(Calendar.MINUTE, prefs.getInt("daily_reminder_minute", 0))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        val pending = PendingIntent.getBroadcast(
            context, 7101, Intent(context, ReminderReceiver::class.java).setAction(ACTION_DAILY),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending)
    }

    private fun scheduleWeekly(context: Context) {
        val next = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            set(Calendar.HOUR_OF_DAY, 19)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.WEEK_OF_YEAR, 1)
        }
        val pending = PendingIntent.getBroadcast(
            context, 7102, Intent(context, ReminderReceiver::class.java).setAction(ACTION_WEEKLY),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending)
    }
}
