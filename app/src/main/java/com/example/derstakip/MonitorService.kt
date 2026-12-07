
package com.example.derstakip

import android.app.*
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat

class MonitorService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var awaySince = 0L
    private var warned = false
    private val channelId = "study_monitor"

    private val monitor = object : Runnable {
        override fun run() {
            val prefs = getSharedPreferences("study", MODE_PRIVATE)

            if (!prefs.getBoolean("running", false)) {
                stopSelf()
                return
            }

            val target = prefs.getString("target_package", null)
            val foreground = currentForegroundPackage()

            if (target != null && foreground != null &&
                foreground != target && foreground != packageName
            ) {
                if (awaySince == 0L) {
                    awaySince = System.currentTimeMillis()
                }

                if (!warned &&
                    System.currentTimeMillis() - awaySince >= 10_000L
                ) {
                    sendWarning(
                        prefs.getString("target_name", "Ders uygulaması")
                            ?: "Ders uygulaması"
                    )
                    warned = true
                }
            } else {
                awaySince = 0L
                warned = false
            }

            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()

        startForeground(
            1,
            NotificationCompat.Builder(this, channelId)
                .setContentTitle("Ders Takip aktif")
                .setContentText("Ders uygulamandan ayrıldığında seni uyaracağım.")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setOngoing(true)
                .build()
        )

        handler.post(monitor)
    }

    private fun currentForegroundPackage(): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE)
                as UsageStatsManager

        val end = System.currentTimeMillis()

        // Son 24 saatteki uygulama geçişlerini kontrol et.
        val events = usm.queryEvents(end - 86_400_000L, end)

        val event = UsageEvents.Event()
        var latestTime = 0L
        var latestPackage: String? = null

        while (events.hasNextEvent()) {
            events.getNextEvent(event)

            if (
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                (Build.VERSION.SDK_INT >= 29 &&
                 event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
            ) {
                if (event.timeStamp >= latestTime) {
                    latestTime = event.timeStamp
                    latestPackage = event.packageName
                }
            }
        }

        return latestPackage
    }

    private fun sendWarning(appName: String) {
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Derse geri dön!")
            .setContentText(
                "$appName dışında 10 saniyeden uzun süredir başka bir uygulamadasın."
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(2, notification)

        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

        if (vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(
                        450,
                        VibrationEffect.DEFAULT_AMPLITUDE
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(450)
            }
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                channelId,
                "Ders Takip",
                NotificationManager.IMPORTANCE_HIGH
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int = START_STICKY

    override fun onDestroy() {
        handler.removeCallbacks(monitor)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
