
package com.example.derstakip

import android.app.*
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.*
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat

class MonitorService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val channelId = "study_monitor"

    private var lastQueryTime = 0L
    private var latestPackage: String? = null
    private var awaySince = 0L

    private var windowManager: WindowManager? = null
    private var overlayView: LinearLayout? = null
    private var countdownText: TextView? = null

    private val monitor = object : Runnable {
        override fun run() {
            val prefs = getSharedPreferences("study", MODE_PRIVATE)

            if (!prefs.getBoolean("running", false)) {
                stopTracking()
                return
            }

            val target = prefs.getString("target_package", null)
            val foreground = currentForegroundPackage()

            if (target != null && foreground != null &&
                foreground != target && foreground != packageName
            ) {
                if (awaySince == 0L) {
                    awaySince = System.currentTimeMillis()
                    showOverlay()
                }

                val elapsed =
                    (System.currentTimeMillis() - awaySince) / 1000L

                val remaining = (30L - elapsed).coerceAtLeast(0L)
                countdownText?.text = remaining.toString()

                if (remaining <= 0L) {
                    stopTracking()
                    return
                }
            } else if (foreground == target) {
                awaySince = 0L
                removeOverlay()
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
                .setContentText("Ders takibi çalışıyor.")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setOngoing(true)
                .build()
        )

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        lastQueryTime = System.currentTimeMillis() - 86_400_000L
        handler.post(monitor)
    }

    private fun currentForegroundPackage(): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE)
            as UsageStatsManager

        val end = System.currentTimeMillis()
        val events = usm.queryEvents(lastQueryTime, end)
        val event = UsageEvents.Event()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)

            if (
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                (Build.VERSION.SDK_INT >= 29 &&
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
            ) {
                latestPackage = event.packageName
            }
        }

        lastQueryTime = end
        return latestPackage
    }

    private fun showOverlay() {
        if (overlayView != null) return

        if (!SettingsCompat.canDraw(this)) return

        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
            background = GradientDrawable().apply {
                setColor(Color.rgb(20, 20, 25))
                cornerRadius = dp(22).toFloat()
                setStroke(dp(2), Color.rgb(235, 30, 50))
            }
        }

        val title = TextView(this).apply {
            text = "DERS TAKİP"
            textSize = 23f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }

        val message = TextView(this).apply {
            text = "DERSE DÖN!"
            textSize = 27f
            setTextColor(Color.rgb(235, 30, 50))
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(12))
        }

        val description = TextView(this).apply {
            text = "All Star'a geri dönmek için kalan süre:"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }

        val timer = TextView(this).apply {
            text = "30"
            textSize = 58f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(12))
        }

        val button = TextView(this).apply {
            text = "ALL STAR'A DÖN"
            textSize = 16f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(15), dp(20), dp(15))
            background = GradientDrawable().apply {
                setColor(Color.rgb(235, 30, 50))
                cornerRadius = dp(14).toFloat()
            }

            setOnClickListener {
                val target = getSharedPreferences("study", MODE_PRIVATE)
                    .getString("target_package", null)

                if (target != null) {
                    val launch = packageManager.getLaunchIntentForPackage(target)

                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(launch)
                    }
                }
            }
        }

        layout.addView(title)
        layout.addView(message)
        layout.addView(description)
        layout.addView(timer)

        val buttonParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

        buttonParams.topMargin = dp(12)
        layout.addView(button, buttonParams)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            width = dp(330)
        }

        try {
            windowManager?.addView(layout, params)
            overlayView = layout
            countdownText = timer

            playWarningSound()
            vibrate()
        } catch (_: Exception) {
            overlayView = null
            countdownText = null
        }
    }

    private fun removeOverlay() {
        try {
            overlayView?.let {
                windowManager?.removeView(it)
            }
        } catch (_: Exception) {
        }

        overlayView = null
        countdownText = null
    }

    private fun playWarningSound() {
        val prefs = getSharedPreferences("study", MODE_PRIVATE)
        if (!prefs.getBoolean("sound_enabled", true)) return

        val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)

        when (prefs.getInt("warning_sound", 0)) {
            0 -> {
                tone.startTone(ToneGenerator.TONE_PROP_BEEP, 300)
                handler.postDelayed({ tone.release() }, 500)
            }

            1 -> {
                tone.startTone(ToneGenerator.TONE_PROP_ACK, 150)
                handler.postDelayed({
                    tone.startTone(ToneGenerator.TONE_PROP_ACK, 150)
                    handler.postDelayed({ tone.release() }, 300)
                }, 250)
            }

            2 -> {
                tone.startTone(ToneGenerator.TONE_PROP_PROMPT, 500)
                handler.postDelayed({ tone.release() }, 700)
            }

            else -> tone.release()
        }
    }

    private fun vibrate() {
        val vibrator = getSystemService(VIBRATOR_SERVICE) as Vibrator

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

    private fun stopTracking() {
        getSharedPreferences("study", MODE_PRIVATE)
            .edit()
            .putBoolean("running", false)
            .apply()

        removeOverlay()
        handler.removeCallbacks(monitor)

        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }

        stopSelf()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                channelId,
                "Ders Takip",
                NotificationManager.IMPORTANCE_LOW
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
        removeOverlay()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private object SettingsCompat {
        fun canDraw(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= 23) {
                android.provider.Settings.canDrawOverlays(context)
            } else true
        }
    }
}
