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
    private var overlayDismissed = false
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

            if (target != null && foreground != null && foreground != target && foreground != packageName) {
                if (awaySince == 0L) {
                    awaySince = System.currentTimeMillis()
                    overlayDismissed = false
                }
                val elapsed = (System.currentTimeMillis() - awaySince) / 1000L
                val remaining = (30L - elapsed).coerceAtLeast(0L)
                if (!overlayDismissed && overlayView == null) showOverlay()
                countdownText?.text = remaining.toString()

                if (remaining <= 0L) {
                    stopTracking()
                    return
                }
            } else if (foreground == target) {
                awaySince = 0L
                overlayDismissed = false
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
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val events = usm.queryEvents(lastQueryTime, end)
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                (Build.VERSION.SDK_INT >= 29 && event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)) {
                latestPackage = event.packageName
            }
        }
        lastQueryTime = end
        return latestPackage
    }

    private fun showOverlay() {
        if (overlayView != null || !SettingsCompat.canDraw(this)) return
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val prefs = getSharedPreferences("study", MODE_PRIVATE)
        val targetName = prefs.getString("target_name", "ders uygulaman") ?: "ders uygulaman"

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(18), dp(20), dp(20))
            background = GradientDrawable().apply {
                setColor(Color.rgb(35, 38, 44))
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.rgb(100, 76, 81))
            }
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "DERS TAKİP"
            textSize = 17f
            setTextColor(Color.rgb(235, 236, 238))
            setTypeface(null, Typeface.BOLD)
        }
        top.addView(title, LinearLayout.LayoutParams(0, dp(40), 1f))
        val close = TextView(this).apply {
            text = "×"
            textSize = 28f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(185, 188, 194))
            setOnClickListener {
                overlayDismissed = true
                removeOverlay()
            }
        }
        top.addView(close, LinearLayout.LayoutParams(dp(42), dp(42)))
        layout.addView(top)

        val message = TextView(this).apply {
            text = "DERSE DÖN!"
            textSize = 26f
            setTextColor(Color.rgb(205, 125, 132))
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(8))
        }
        val description = TextView(this).apply {
            text = "$targetName uygulamasına dönmek için kalan süre:"
            textSize = 13f
            setTextColor(Color.rgb(190, 194, 201))
            gravity = Gravity.CENTER
        }
        val timer = TextView(this).apply {
            text = "30"
            textSize = 54f
            setTextColor(Color.rgb(235, 236, 238))
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(10))
        }
        val button = TextView(this).apply {
            text = "DERS UYGULAMASINA DÖN"
            textSize = 14f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setColor(Color.rgb(139, 69, 77))
                cornerRadius = dp(14).toFloat()
            }
            setOnClickListener {
                val target = getSharedPreferences("study", MODE_PRIVATE).getString("target_package", null)
                val launch = target?.let { packageManager.getLaunchIntentForPackage(it) }
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(launch)
                }
            }
        }

        layout.addView(message)
        layout.addView(description)
        layout.addView(timer)
        val buttonParams = LinearLayout.LayoutParams(-1, -2)
        buttonParams.topMargin = dp(8)
        layout.addView(button, buttonParams)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            width = dp(320)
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
            overlayView?.let { windowManager?.removeView(it) }
        } catch (_: Exception) { }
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
                vibrator.vibrate(VibrationEffect.createOneShot(450, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(450)
            }
        }
    }

    private fun stopTracking() {
        getSharedPreferences("study", MODE_PRIVATE).edit().putBoolean("running", false).apply()
        removeOverlay()
        handler.removeCallbacks(monitor)
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE)
        else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "Ders Takip", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        handler.removeCallbacks(monitor)
        removeOverlay()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private object SettingsCompat {
        fun canDraw(context: Context): Boolean =
            if (Build.VERSION.SDK_INT >= 23) android.provider.Settings.canDrawOverlays(context) else true
    }
}
