
package com.example.derstakip

import android.app.Activity
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import android.net.Uri

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var appSpinner: Spinner
    private lateinit var soundSpinner: Spinner
    private lateinit var soundCheck: CheckBox

    private var apps: List<Pair<String, String>> = emptyList()

    private val bgColor = Color.rgb(12, 12, 15)
    private val cardColor = Color.rgb(27, 27, 33)
    private val redColor = Color.rgb(235, 30, 50)
    private val whiteColor = Color.WHITE
    private val grayColor = Color.rgb(175, 175, 185)

    private val prefs by lazy {
        getSharedPreferences("study", MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        loadApps()
        updateStatus()
    }

    private fun rounded(color: Int, radius: Float = 22f) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius * resources.displayMetrics.density
        }

    private fun makeText(
        value: String,
        size: Float,
        color: Int = whiteColor,
        bold: Boolean = false
    ) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(null, Typeface.BOLD)
    }

    private fun addSpace(layout: LinearLayout, height: Int) {
        layout.addView(View(this), LinearLayout.LayoutParams(1, height))
    }

    private fun buildUi() {

        val scroll = ScrollView(this).apply {
            setBackgroundColor(bgColor)
            isFillViewport = true
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 35, 24, 30)
        }

        val logo = makeText("◉", 48f, redColor, true).apply {
            gravity = Gravity.CENTER
        }

        val title = makeText("DERS TAKİP", 30f, whiteColor, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.08f
        }

        val subtitle = makeText(
            "Hedefine odaklan, başarını artır.",
            14f,
            grayColor
        ).apply {
            gravity = Gravity.CENTER
        }

        layout.addView(logo)
        layout.addView(title)
        layout.addView(subtitle)

        addSpace(layout, 28)

        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 22, 22, 22)
            background = rounded(cardColor)
        }

        statusCard.addView(
            makeText("ÇALIŞMA DURUMU", 12f, grayColor, true)
        )

        status = makeText("Takip kapalı", 23f, grayColor, true)
        statusCard.addView(status)

        statusCard.addView(
            makeText(
                "Ders uygulamandan ayrıldığında seni uyaracağım.",
                14f,
                grayColor
            )
        )

        layout.addView(
            statusCard,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addSpace(layout, 25)

        layout.addView(
            makeText("DERS UYGULAMASI", 15f, whiteColor, true)
        )

        addSpace(layout, 8)

        appSpinner = Spinner(this).apply {
            background = rounded(cardColor, 14f)
            setPadding(12, 8, 12, 8)
        }

        layout.addView(
            appSpinner,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                55
            )
        )

        addSpace(layout, 22)

        // UYARI SESİ

        layout.addView(
            makeText("UYARI SESİ", 15f, whiteColor, true)
        )

        addSpace(layout, 8)

        soundSpinner = Spinner(this).apply {
            background = rounded(cardColor, 14f)
            setPadding(12, 8, 12, 8)
        }

        soundSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            listOf(
                "Ses 1 - Kısa Bip",
                "Ses 2 - Çift Bip",
                "Ses 3 - Uzun Ton"
            )
        )

        soundSpinner.setSelection(
            prefs.getInt("warning_sound", 0).coerceIn(0, 2)
        )

        soundSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {

                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    prefs.edit()
                        .putInt("warning_sound", position)
                        .apply()
                }

                override fun onNothingSelected(
                    parent: AdapterView<*>?
                ) {}
            }

        layout.addView(
            soundSpinner,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                55
            )
        )

        soundCheck = CheckBox(this).apply {
            text = "Uyarı sesini etkinleştir"
            setTextColor(whiteColor)
            buttonTintList = android.content.res.ColorStateList.valueOf(redColor)

            isChecked = prefs.getBoolean("sound_enabled", true)

            setOnCheckedChangeListener { _, checked ->
                prefs.edit()
                    .putBoolean("sound_enabled", checked)
                    .apply()
            }
        }

        layout.addView(soundCheck)

        addSpace(layout, 20)

        // BAŞLAT

        val start = Button(this).apply {
            text = "▶   DERSE BAŞLA"
            textSize = 16f
            setTextColor(whiteColor)
            isAllCaps = false
            background = rounded(redColor, 18f)

            setOnClickListener {
                startMonitoring()
            }
        }

        layout.addView(
            start,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                60
            )
        )

        addSpace(layout, 10)

        // DURDUR

        val stop = Button(this).apply {
            text = "■   DERSİ BİTİR"
            textSize = 15f
            setTextColor(whiteColor)
            isAllCaps = false
            background = rounded(cardColor, 18f)

            setOnClickListener {
                prefs.edit()
                    .putBoolean("running", false)
                    .apply()

                stopService(
                    Intent(this@MainActivity, MonitorService::class.java)
                )

                updateStatus()

                Toast.makeText(
                    this@MainActivity,
                    "Ders takibi bitirildi.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        layout.addView(
            stop,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                55
            )
        )

        addSpace(layout, 20)

        // İZİN AYARLARI

        val permission = Button(this).apply {
            text = "⚙   KULLANIM İZNİ AYARLARI"
            textSize = 13f
            setTextColor(whiteColor)
            isAllCaps = false
            background = rounded(cardColor, 16f)

            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                )
            }
        }

        layout.addView(
            permission,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                52
            )
        )

        addSpace(layout, 28)

        layout.addView(
            makeText(
                "DERS TAKİP  •  ODAKLAN VE BAŞAR",
                11f,
                grayColor
            ).apply {
                gravity = Gravity.CENTER
            }
        )

        scroll.addView(layout)
        setContentView(scroll)
    }

    private fun loadApps() {
        val pm = packageManager

        apps = pm.getInstalledApplications(
            PackageManager.GET_META_DATA
        )
            .filter {
                pm.getLaunchIntentForPackage(it.packageName) != null &&
                    it.packageName != packageName
            }
            .map {
                pm.getApplicationLabel(it).toString() to it.packageName
            }
            .sortedBy { it.first.lowercase() }

        val labels = if (apps.isEmpty()) {
            listOf("Uygulama bulunamadı")
        } else {
            apps.map { it.first }
        }

        appSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            labels
        )
    }

    private fun hasUsagePermission(): Boolean {
        val ops = getSystemService(Context.APP_OPS_SERVICE)
                as AppOpsManager

        return ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            packageName
        ) == AppOpsManager.MODE_ALLOWED
    }

    private fun startMonitoring() {
        if (apps.isEmpty()) {
            Toast.makeText(
                this,
                "Uygulama bulunamadı.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (!hasUsagePermission()) {
            Toast.makeText(
                this,
                "Önce kullanım iznini açmalısın.",
                Toast.LENGTH_LONG
            ).show()

            startActivity(
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            )
            return
        }

        val selected = apps[appSpinner.selectedItemPosition]

        prefs.edit()
            .putString("target_package", selected.second)
            .putString("target_name", selected.first)
            .putBoolean("running", true)
            .apply()

        val intent = Intent(this, MonitorService::class.java)

        if (android.os.Build.VERSION.SDK_INT >= 26) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }

        updateStatus()

        Toast.makeText(
            this,
            "${selected.first} için takip başladı.",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun updateStatus() {
        val running = prefs.getBoolean("running", false)
        val target = prefs.getString("target_name", "Ders uygulaması")

        status.text = if (running) {
            "● TAKİP AKTİF\n$target"
        } else {
            "● TAKİP KAPALI"
        }

        status.setTextColor(
            if (running) Color.rgb(70, 220, 140)
            else grayColor
        )
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }
}
