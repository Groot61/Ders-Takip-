package com.example.derstakip

import android.app.Activity
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var appSpinner: Spinner
    private var apps: List<Pair<String, String>> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        loadApps()
        updateStatus()
    }

    private fun buildUi() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 48, 28, 24)
        }
        val title = TextView(this).apply {
            text = "Ders Takip"
            textSize = 30f
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 24)
        }
        appSpinner = Spinner(this)
        val permission = Button(this).apply {
            text = "Kullanım iznini aç"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        }
        val start = Button(this).apply {
            text = "Derse Başla"
            setOnClickListener { startMonitoring() }
        }
        val stop = Button(this).apply {
            text = "Dersi Bitir"
            setOnClickListener {
                stopService(Intent(this@MainActivity, MonitorService::class.java))
                getSharedPreferences("study", MODE_PRIVATE).edit().putBoolean("running", false).apply()
                updateStatus()
            }
        }
        layout.addView(title)
        layout.addView(status)
        layout.addView(TextView(this).apply {
            text = "Ders uygulamanı seç:"
            textSize = 16f
            setPadding(0, 12, 0, 8)
        })
        layout.addView(appSpinner)
        layout.addView(permission)
        layout.addView(start)
        layout.addView(stop)
        setContentView(layout)
    }

    private fun loadApps() {
        val pm = packageManager
        apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null && it.packageName != packageName }
            .map { pm.getApplicationLabel(it).toString() to it.packageName }
            .sortedBy { it.first.lowercase() }
        val labels = apps.map { it.first }
        appSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
    }

    private fun hasUsagePermission(): Boolean {
        val ops = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(), packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun startMonitoring() {
        if (apps.isEmpty()) {
            Toast.makeText(this, "Yüklü uygulama listesi alınamadı.", Toast.LENGTH_LONG).show()
            return
        }
        if (!hasUsagePermission()) {
            Toast.makeText(this, "Önce kullanım iznini açmalısın.", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            return
        }
        val selected = apps[appSpinner.selectedItemPosition]
        getSharedPreferences("study", MODE_PRIVATE).edit()
            .putString("target_package", selected.second)
            .putString("target_name", selected.first)
            .putBoolean("running", true)
            .apply()
        val intent = Intent(this, MonitorService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        updateStatus()
        Toast.makeText(this, "${selected.first} için takip başladı.", Toast.LENGTH_SHORT).show()
    }

    private fun updateStatus() {
        val prefs = getSharedPreferences("study", MODE_PRIVATE)
        status.text = if (prefs.getBoolean("running", false))
            "Takip açık: ${prefs.getString("target_name", "Ders uygulaması")}"
        else "Takip kapalı"
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }
}
