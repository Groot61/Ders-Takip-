package com.example.derstakip

import android.app.Activity
import android.app.AppOpsManager
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.concurrent.TimeUnit
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {

    private enum class Tab { HOME, PLAN, POMODORO, STATS }

    private val prefs by lazy { getSharedPreferences("study", MODE_PRIVATE) }
    private var currentTab = Tab.HOME
    private var apps: List<Pair<String, String>> = emptyList()
    private var pomodoroTimer: CountDownTimer? = null
    private var pomodoroRemaining = 0L
    private var pomodoroRunning = false
    private var pomodoroIsBreak = false
    private var pomodoroPhaseLabel: TextView? = null
    private var pomodoroDescription: TextView? = null
    private var pomodoroTimerText: TextView? = null

    private val bg = Color.rgb(16, 28, 45)
    private val card = Color.rgb(27, 45, 69)
    private val card2 = Color.rgb(32, 54, 80)
    private val accent = Color.rgb(71, 125, 187)
    private val textColor = Color.rgb(234, 242, 252)
    private val muted = Color.rgb(168, 188, 211)
    private val green = Color.rgb(165, 198, 176)

    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var selectedAppView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadApps()
        buildShell()
        renderTab()
        scheduleWeeklyReviewReminder()
        if (prefs.getBoolean("daily_reminder_enabled", false)) scheduleDailyReminder()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int = 18): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun label(value: String, size: Float = 14f, color: Int = textColor, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
        }

    private fun addGap(parent: LinearLayout, height: Int) {
        parent.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
    }

    private fun makeButton(caption: String, primary: Boolean = false, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = caption
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(textColor)
            typeface = Typeface.DEFAULT_BOLD
            background = rounded(if (primary) accent else card2, 15)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setOnClickListener { onClick() }
        }

    private fun buildShell() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(18), dp(12), dp(18), dp(8))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_study_logo)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        brand.addView(logo, LinearLayout.LayoutParams(dp(42), dp(42)))
        val brandText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(11), 0, 0, 0)
        }
        titleView = label("Ders Takip", 21f, textColor, true)
        brandText.addView(titleView)
        brandText.addView(label("PLANLA  •  ODAKLAN  •  GELİŞ", 9f, muted, true))
        brand.addView(brandText)
        header.addView(brand, LinearLayout.LayoutParams(0, dp(54), 1f))
        val settings = TextView(this).apply {
            text = "⚙"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(143, 196, 245))
            background = rounded(card2, 16)
            setOnClickListener { renderSettingsDialog() }
        }
        header.addView(settings, LinearLayout.LayoutParams(dp(46), dp(46)))
        root.addView(header)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, dp(18))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = rounded(card2, 18)
            setPadding(dp(4), dp(5), dp(4), dp(5))
        }
        addNavItem(nav, "⌂", "Ana Sayfa", Tab.HOME)
        addNavItem(nav, "▦", "Program", Tab.PLAN)
        addNavItem(nav, "◷", "Pomodoro", Tab.POMODORO)
        addNavItem(nav, "▥", "İstatistik", Tab.STATS)
        root.addView(nav, LinearLayout.LayoutParams(-1, dp(64)))
        setContentView(root)
    }

    private fun addNavItem(nav: LinearLayout, symbol: String, caption: String, tab: Tab) {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(2), dp(5), dp(2), dp(5))
            setOnClickListener {
                currentTab = tab
                renderTab()
            }
        }
        val active = currentTab == tab
        item.addView(label(symbol, 20f, if (active) Color.rgb(143, 196, 245) else muted, true).apply {
            gravity = Gravity.CENTER
        })
        item.addView(label(caption, 10f, if (active) textColor else muted, active).apply {
            gravity = Gravity.CENTER
        })
        nav.addView(item, LinearLayout.LayoutParams(0, -1, 1f))
    }

    private fun renderTab() {
        content.removeAllViews()
        titleView.text = when (currentTab) {
            Tab.HOME -> "Ders Takip"
            Tab.PLAN -> "Program"
            Tab.POMODORO -> "Pomodoro"
            Tab.STATS -> "İstatistik"
        }
        when (currentTab) {
            Tab.HOME -> renderHome()
            Tab.PLAN -> renderPlan()
            Tab.POMODORO -> renderPomodoro()
            Tab.STATS -> renderStats()
        }
        rebuildNavigation()
    }

    private fun rebuildNavigation() {
        val nav = root.getChildAt(2) as? LinearLayout ?: return
        nav.removeAllViews()
        addNavItem(nav, "⌂", "Ana Sayfa", Tab.HOME)
        addNavItem(nav, "▦", "Program", Tab.PLAN)
        addNavItem(nav, "◷", "Pomodoro", Tab.POMODORO)
        addNavItem(nav, "▥", "İstatistik", Tab.STATS)
    }

    private fun addCard(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(card)
        setPadding(dp(18), dp(18), dp(18), dp(18))
    }

    private fun renderHome() {
        val running = prefs.getBoolean("running", false)
        val targetName = prefs.getString("target_name", "Henüz seçilmedi") ?: "Henüz seçilmedi"
        val goals = getGoals()
        val done = goals.count { it.startsWith("1|") }
        val progress = if (goals.isEmpty()) 0 else (done * 100 / goals.size)

        content.addView(label("BUGÜN", 12f, Color.rgb(143, 196, 245), true))
        addGap(content, 5)
        content.addView(label("Bugün neyi başaracaksın?", 25f, textColor, true))
        addGap(content, 14)

        val hero = addCard().apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(38, 91, 145), Color.rgb(27, 53, 83))
            ).apply { cornerRadius = dp(22).toFloat() }
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val statusDot = TextView(this).apply {
            text = "●"
            textSize = 12f
            setTextColor(if (running) Color.rgb(151, 224, 181) else Color.rgb(183, 207, 232))
        }
        statusRow.addView(statusDot)
        val statusText = label(if (running) "  TAKİP AKTİF" else "  ODAKLANMAYA HAZIR", 11f, textColor, true)
        statusRow.addView(statusText)
        hero.addView(statusRow)
        addGap(hero, 15)
        hero.addView(label(if (running) "Dersine devam et." else "Küçük adımlar, büyük sonuçlar.", 21f, textColor, true))
        addGap(hero, 7)
        hero.addView(label(if (running) "Seçtiğin uygulama takip ediliyor." else "Bugünkü hedeflerini tamamlamak için ilk adımı at.", 13f, Color.rgb(211, 228, 246)))
        addGap(hero, 18)
        hero.addView(makeButton(if (running) "TAKİP DEVAM EDİYOR" else "DERSE BAŞLA", true) {
            startMonitoring()
        }.apply {
            setTextColor(Color.WHITE)
            background = rounded(Color.rgb(71, 125, 187), 14)
        })
        content.addView(hero)
        addGap(content, 14)

        val overview = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val goalCard = addCard().apply {
            addView(label("HEDEFLER", 11f, muted, true))
            addGap(this, 7)
            addView(label("$done / ${goals.size}", 25f, textColor, true))
            addView(label("tamamlandı", 11f, muted))
        }
        val progressCard = addCard().apply {
            addView(label("İLERLEME", 11f, muted, true))
            addGap(this, 7)
            addView(label("$progress%", 25f, Color.rgb(143, 196, 245), true))
            addView(label("günlük hedef", 11f, muted))
        }
        overview.addView(goalCard, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(7) })
        overview.addView(progressCard, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(7) })
        content.addView(overview)
        addGap(content, 14)

        val appCard = addCard()
        val appHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        appHeader.addView(label("DERS UYGULAMAN", 11f, muted, true), LinearLayout.LayoutParams(0, -2, 1f))
        appHeader.addView(label("DEĞİŞTİR  ›", 11f, Color.rgb(143, 196, 245), true).apply {
            setOnClickListener { openAppPicker() }
        })
        appCard.addView(appHeader)
        addGap(appCard, 10)
        appCard.addView(label(targetName, 18f, textColor, true))
        addGap(appCard, 4)
        appCard.addView(label("Takip edilecek uygulamanı buradan seçebilirsin.", 12f, muted))
        content.addView(appCard)
        addGap(content, 14)

        val goalSummary = addCard()
        val goalHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        goalHeader.addView(label("GÜNLÜK HEDEFLER", 11f, muted, true), LinearLayout.LayoutParams(0, -2, 1f))
        goalHeader.addView(label("TÜMÜ  ›", 11f, Color.rgb(143, 196, 245), true).apply {
            setOnClickListener { currentTab = Tab.PLAN; renderTab() }
        })
        goalSummary.addView(goalHeader)
        addGap(goalSummary, 10)
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            this.progress = progress
            progressTintList = ColorStateList.valueOf(Color.rgb(105, 166, 225))
            progressBackgroundTintList = ColorStateList.valueOf(Color.rgb(48, 70, 96))
        }
        goalSummary.addView(bar, LinearLayout.LayoutParams(-1, dp(7)))
        addGap(goalSummary, 10)
        goalSummary.addView(label(
            if (goals.isEmpty()) "Henüz hedef eklemedin. İlk hedefini oluştur." else if (done == goals.size) "Harika! Bugünkü tüm hedeflerin tamamlandı." else "${goals.size - done} hedef seni bekliyor. Devam et!",
            13f, if (done == goals.size && goals.isNotEmpty()) green else muted
        ))
        addGap(goalSummary, 12)
        goalSummary.addView(makeButton("+ Hedef ekle", false) { currentTab = Tab.PLAN; renderTab() })
        content.addView(goalSummary)
        addGap(content, 12)
        content.addView(makeButton("DERSİ BİTİR", false) { stopMonitoring() })
    }

    private fun renderPlan() {
        val goals = getGoals()
        val done = goals.count { it.startsWith("1|") }
        val remaining = goals.size - done
        val percent = if (goals.isEmpty()) 0 else done * 100 / goals.size

        content.addView(label("BUGÜNÜN PLANI", 12f, Color.rgb(143, 196, 245), true))
        addGap(content, 5)
        content.addView(label("Hedeflerini yönet.", 25f, textColor, true))
        addGap(content, 14)

        val overview = addCard().apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(38, 91, 145), Color.rgb(27, 53, 83))
            ).apply { cornerRadius = dp(22).toFloat() }
        }
        overview.addView(label("GÜNLÜK TAMAMLANMA", 11f, Color.rgb(211, 228, 246), true))
        addGap(overview, 8)
        val countRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        countRow.addView(label("$done", 32f, Color.WHITE, true))
        countRow.addView(label(" / ${goals.size} hedef tamamlandı", 14f, Color.rgb(211, 228, 246)))
        overview.addView(countRow)
        addGap(overview, 10)
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = percent
            progressTintList = ColorStateList.valueOf(Color.rgb(143, 196, 245))
            progressBackgroundTintList = ColorStateList.valueOf(Color.rgb(48, 70, 96))
        }
        overview.addView(bar, LinearLayout.LayoutParams(-1, dp(7)))
        addGap(overview, 7)
        overview.addView(label(if (goals.isEmpty()) "İlk hedefini ekleyerek güne başla." else if (remaining == 0) "Harika! Bugünkü hedeflerinin hepsi tamam." else "$remaining hedef daha seni bekliyor.", 12f, Color.rgb(211, 228, 246)))
        content.addView(overview)
        addGap(content, 14)

        renderWeeklySchedule()

        val heading = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        heading.addView(label("HEDEFLERİN", 12f, muted, true), LinearLayout.LayoutParams(0, -2, 1f))
        heading.addView(label("${goals.size} KAYIT", 10f, muted, true))
        content.addView(heading)
        addGap(content, 9)

        if (goals.isEmpty()) {
            val empty = addCard()
            empty.gravity = Gravity.CENTER
            empty.addView(label("✦", 30f, Color.rgb(143, 196, 245), true).apply { gravity = Gravity.CENTER })
            addGap(empty, 8)
            empty.addView(label("Henüz hedef eklemedin", 17f, textColor, true).apply { gravity = Gravity.CENTER })
            addGap(empty, 5)
            empty.addView(label("Bugün çalışmak istediğin konuları buraya ekle.", 12f, muted).apply { gravity = Gravity.CENTER })
            content.addView(empty)
        } else {
            goals.forEachIndexed { index, item ->
                val parts = item.split("|", limit = 2)
                val isDone = parts.getOrNull(0) == "1"
                val goalText = parts.getOrNull(1) ?: item
                val row = addCard()
                val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                val check = CheckBox(this).apply {
                    buttonTintList = ColorStateList.valueOf(if (isDone) green else accent)
                    isChecked = isDone
                    setOnCheckedChangeListener { _, checked ->
                        val updated = getGoals().toMutableList()
                        if (index in updated.indices) updated[index] = (if (checked) "1|" else "0|") + goalText
                        saveGoals(updated)
                        if (checked) SoundEffects.play(this@MainActivity, "goal_done")
                        renderTab()
                    }
                }
                line.addView(check)
                line.addView(label(goalText, 15f, if (isDone) green else textColor, !isDone), LinearLayout.LayoutParams(0, -2, 1f))
                val remove = TextView(this).apply {
                    text = "×"; textSize = 23f; setTextColor(muted)
                    setPadding(dp(10), dp(4), 0, dp(4))
                    setOnClickListener {
                        AlertDialog.Builder(this@MainActivity)
                            .setMessage("Bu hedef silinsin mi?")
                            .setNegativeButton("Vazgeç", null)
                            .setPositiveButton("Sil") { _, _ ->
                                val updated = getGoals().toMutableList()
                                if (index in updated.indices) updated.removeAt(index)
                                saveGoals(updated)
                                renderTab()
                            }.show()
                    }
                }
                line.addView(remove)
                row.addView(line)
                content.addView(row)
                addGap(content, 8)
            }
        }
        renderCarryOverGoals()
        addGap(content, 5)
        content.addView(makeButton("+ Yeni hedef ekle", true) { showAddGoalDialog() })
        addGap(content, 10)
        content.addView(label("Hedefleri tamamladıkça yanlarındaki kutucuğu işaretleyebilirsin.", 12f, muted))
    }

    private fun renderWeeklySchedule() {
        content.addView(label("HAFTALIK PROGRAM", 12f, Color.rgb(143, 196, 245), true))
        addGap(content, 8)
        val scheduleCard = addCard()
        val days = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")
        days.forEachIndexed { index, day ->
            val key = "weekly_plan_" + (index + 1)
            val plan = prefs.getString(key, "")?.trim().orEmpty()
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(9), 0, dp(9))
                setOnClickListener { showWeeklyPlanEditor(index, day) }
            }
            val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            details.addView(label(day, 14f, textColor, true))
            addGap(details, 3)
            details.addView(label(if (plan.isBlank()) "Henüz plan eklenmedi" else plan.replace("\n", " · "), 12f, if (plan.isBlank()) muted else Color.rgb(211, 228, 246)))
            row.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(label("DÜZENLE  ›", 10f, Color.rgb(143, 196, 245), true))
            scheduleCard.addView(row)
            if (index != days.lastIndex) {
                val divider = View(this).apply { setBackgroundColor(Color.rgb(48, 70, 96)) }
                scheduleCard.addView(divider, LinearLayout.LayoutParams(-1, dp(1)))
            }
        }
        content.addView(scheduleCard)
        addGap(content, 14)
    }

    private fun showWeeklyPlanEditor(index: Int, day: String) {
        val key = "weekly_plan_" + (index + 1)
        val input = EditText(this).apply {
            setText(prefs.getString(key, "") ?: "")
            hint = "Örn. 09.00 Matematik\n11.00 Fizik\n14.00 Deneme"
            setTextColor(textColor)
            setHintTextColor(muted)
            textSize = 15f
            minLines = 4
            gravity = Gravity.TOP or Gravity.START
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            background = rounded(card2, 12)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        AlertDialog.Builder(this)
            .setTitle("$day programı")
            .setView(input)
            .setNegativeButton("İptal", null)
            .setNeutralButton("Temizle") { _, _ ->
                prefs.edit().remove(key).apply()
                renderTab()
            }
            .setPositiveButton("Kaydet") { _, _ ->
                val value = input.text.toString().trim()
                if (value.isBlank()) prefs.edit().remove(key).apply()
                else prefs.edit().putString(key, value).apply()
                renderTab()
            }
            .show()
    }

    private fun renderPomodoro() {
        val work = prefs.getInt("work_minutes", 45)
        val rest = prefs.getInt("break_minutes", 10)
        if (pomodoroRemaining <= 0L) pomodoroRemaining = work * 60_000L

        content.addView(label("ODAK MODU", 12f, Color.rgb(143, 196, 245), true))
        addGap(content, 5)
        content.addView(label("Zamanını yönet.", 25f, textColor, true))
        addGap(content, 14)

        val timerCard = addCard().apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(38, 91, 145), Color.rgb(22, 42, 66))
            ).apply { cornerRadius = dp(24).toFloat() }
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(26), dp(22), dp(24))
        }
        val phaseLabel = label(if (pomodoroIsBreak) "MOLA ZAMANI" else if (pomodoroRunning) "ODAKLANMAYA DEVAM ET" else "ÇALIŞMA SEANSI", 11f, Color.rgb(211, 228, 246), true)
        pomodoroPhaseLabel = phaseLabel
        timerCard.addView(phaseLabel)
        addGap(timerCard, 18)
        val timerText = label(formatTime(pomodoroRemaining), 48f, Color.WHITE, true).apply { gravity = Gravity.CENTER }
        pomodoroTimerText = timerText
        timerCard.addView(timerText)
        addGap(timerCard, 6)
        val phaseDescription = label(if (pomodoroIsBreak) "Mola süresi" else "Çalışma süresi", 13f, Color.rgb(211, 228, 246)).apply { gravity = Gravity.CENTER }
        pomodoroDescription = phaseDescription
        timerCard.addView(phaseDescription)
        addGap(timerCard, 22)
        timerCard.addView(makeButton(if (pomodoroRunning) "DURAKLAT" else "BAŞLAT", true) {
            if (pomodoroRunning) {
                pomodoroTimer?.cancel()
                pomodoroRunning = false
                renderTab()
            } else startPomodoro(timerText)
        }.apply { background = rounded(Color.rgb(71, 125, 187), 15) })
        addGap(timerCard, 9)
        timerCard.addView(makeButton("SIFIRLA", false) {
            pomodoroTimer?.cancel()
            pomodoroRunning = false
            pomodoroIsBreak = false
            pomodoroRemaining = prefs.getInt("work_minutes", 45) * 60_000L
            renderTab()
        })
        content.addView(timerCard)
        addGap(content, 14)

        val cycle = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val workCard = addCard()
        workCard.addView(label("ODAK SÜRESİ", 10f, muted, true))
        addGap(workCard, 5)
        workCard.addView(label("$work dk", 22f, textColor, true))
        val breakCard = addCard()
        breakCard.addView(label("MOLA SÜRESİ", 10f, muted, true))
        addGap(breakCard, 5)
        breakCard.addView(label("$rest dk", 22f, Color.rgb(143, 196, 245), true))
        cycle.addView(workCard, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
        cycle.addView(breakCard, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) })
        content.addView(cycle)
        addGap(content, 14)

        val settingsCard = addCard()
        settingsCard.addView(label("SÜRELERİ KİŞİSELLEŞTİR", 12f, muted, true))
        addGap(settingsCard, 12)
        settingsCard.addView(label("Çalışma süresi (1–240 dakika)", 13f, textColor))
        addGap(settingsCard, 4)
        val workInput = numberInput(work)
        settingsCard.addView(workInput)
        addGap(settingsCard, 12)
        settingsCard.addView(label("Mola süresi (1–90 dakika)", 13f, textColor))
        addGap(settingsCard, 4)
        val restInput = numberInput(rest)
        settingsCard.addView(restInput)
        addGap(settingsCard, 12)
        settingsCard.addView(makeButton("Süreleri kaydet", false) {
            val w = workInput.text.toString().toIntOrNull()?.coerceIn(1, 240) ?: 45
            val r = restInput.text.toString().toIntOrNull()?.coerceIn(1, 90) ?: 10
            prefs.edit().putInt("work_minutes", w).putInt("break_minutes", r).apply()
            pomodoroTimer?.cancel()
            pomodoroRunning = false
            pomodoroIsBreak = false
            pomodoroRemaining = w * 60_000L
            renderTab()
            Toast.makeText(this, "Süreler kaydedildi.", Toast.LENGTH_SHORT).show()
        })
        content.addView(settingsCard)
        addGap(content, 10)
        content.addView(label("Pomodoro sayacı, ders uygulaması takip süresinden bağımsız çalışır.", 12f, muted))
    }

    private fun renderStats() {
        val goals = getGoals()
        val done = goals.count { it.startsWith("1|") }
        val remaining = goals.size - done
        val percent = if (goals.isEmpty()) 0 else done * 100 / goals.size
        val todayTracked = getTrackedMillis(Date())
        val weekTracked = getWeeklyTrackedMillis()
        val todayFocus = getPomodoroFocusMillis(Date())
        val weekFocus = getWeeklyPomodoroFocusMillis()
        val completedSessions = prefs.getInt("pomodoro_completed_sessions", 0)
        val todaySessions = prefs.getInt("pomodoro_sessions_" + dayKey(), 0)

        content.addView(label("GELİŞİMİN", 12f, Color.rgb(143, 196, 245), true))
        addGap(content, 5)
        content.addView(label("İlerlemeni gör.", 25f, textColor, true))
        addGap(content, 14)

        val hero = addCard().apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(38, 91, 145), Color.rgb(27, 53, 83))
            ).apply { cornerRadius = dp(22).toFloat() }
        }
        hero.addView(label("BUGÜN DERS UYGULAMASINDA", 11f, Color.rgb(211, 228, 246), true))
        addGap(hero, 8)
        hero.addView(label(formatDuration(todayTracked), 38f, Color.WHITE, true))
        addGap(hero, 7)
        hero.addView(label("Seçtiğin ders uygulamasında geçirilen toplam süre", 12f, Color.rgb(211, 228, 246)))
        content.addView(hero)
        addGap(content, 12)

        val timeCard = addCard()
        timeCard.addView(label("SON 7 GÜN", 11f, muted, true))
        addGap(timeCard, 7)
        timeCard.addView(label(formatDuration(weekTracked), 28f, Color.rgb(143, 196, 245), true))
        timeCard.addView(label("Ders uygulamasında toplam takip süresi", 12f, muted))
        content.addView(timeCard)
        addGap(content, 12)
        val focusCard = addCard()
        focusCard.addView(label("POMODORO ODAK İSTATİSTİKLERİ", 11f, muted, true))
        addGap(focusCard, 8)
        val focusRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val todayFocusCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        todayFocusCard.addView(label(formatDuration(todayFocus), 24f, Color.rgb(143, 196, 245), true))
        todayFocusCard.addView(label("Bugünkü odak süresi", 11f, muted))
        val sessionsCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sessionsCard.addView(label("$todaySessions", 24f, textColor, true))
        sessionsCard.addView(label("Bugünkü seans", 11f, muted))
        focusRow.addView(todayFocusCard, LinearLayout.LayoutParams(0, -2, 1f))
        focusRow.addView(sessionsCard, LinearLayout.LayoutParams(0, -2, 1f))
        focusCard.addView(focusRow)
        addGap(focusCard, 8)
        focusCard.addView(label("Son 7 gün: " + formatDuration(weekFocus), 12f, muted))
        focusCard.addView(label("Toplam tamamlanan seans: $completedSessions", 12f, muted))
        content.addView(focusCard)
        addGap(content, 12)
        renderWeeklyActivityChart()
        addGap(content, 14)
        val goalCard = addCard()
        goalCard.addView(label("BUGÜNÜN HEDEF BAŞARISI", 11f, muted, true))
        addGap(goalCard, 8)
        goalCard.addView(label("$percent%", 34f, green, true))
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            this.progress = percent
            progressTintList = ColorStateList.valueOf(Color.rgb(143, 196, 245))
            progressBackgroundTintList = ColorStateList.valueOf(Color.rgb(48, 70, 96))
        }
        goalCard.addView(progress, LinearLayout.LayoutParams(-1, dp(7)))
        addGap(goalCard, 8)
        goalCard.addView(label("$done hedef tamamlandı · $remaining hedef bekliyor", 12f, muted))
        content.addView(goalCard)
        addGap(content, 14)
        renderGoalHistory()
        addGap(content, 14)
        val note = addCard()
        note.addView(label("SÜRE TAKİBİ NASIL ÇALIŞIR?", 12f, muted, true))
        addGap(note, 7)
        note.addView(label("Süre yalnızca seçtiğin ders uygulaması ekrandayken artar. Başka uygulamaya geçtiğinde 30 saniyelik dönüş süresi başlar; geri dönmezsen takip durur.", 13f, muted))
        content.addView(note)
        addGap(content, 14)

        val reviewCard = addCard()
        reviewCard.addView(label("HAFTALIK DEĞERLENDİRME", 11f, muted, true))
        addGap(reviewCard, 6)
        reviewCard.addView(label("Hedeflerini, tamamladıklarını ve ders süreni haftalık olarak gözden geçir.", 13f, muted))
        addGap(reviewCard, 10)
        reviewCard.addView(makeButton("Haftalık özeti aç", true) { showWeeklyReview() })
        content.addView(reviewCard)
        addGap(content, 14)
        content.addView(makeButton("Günlük hedeflerime git", false) { currentTab = Tab.PLAN; renderTab() })
    }

    private fun getReviewSunday(): Calendar {
        val now = Calendar.getInstance()
        val sunday = (now.clone() as Calendar).apply {
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            set(Calendar.HOUR_OF_DAY, 19)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis > now.timeInMillis) add(Calendar.WEEK_OF_YEAR, -1)
        }
        return sunday
    }

    private fun showWeeklyReview() {
        val sunday = getReviewSunday()
        val start = (sunday.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -6)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dateLabel = SimpleDateFormat("d MMM", Locale("tr", "TR"))
        val dayLabel = SimpleDateFormat("EEE", Locale("tr", "TR"))
        var planned = 0
        var completed = 0
        var tracked = 0L
        val dailyLines = mutableListOf<String>()

        repeat(7) {
            val date = start.time
            val dayGoals = getGoalsForDate(date)
            val dayDone = dayGoals.count { it.startsWith("1|") }
            planned += dayGoals.size
            completed += dayDone
            tracked += getTrackedMillis(date)
            dailyLines.add(dayLabel.format(date).replaceFirstChar { it.uppercase(Locale("tr", "TR")) } +
                ": " + dayDone + "/" + dayGoals.size + " hedef")
            start.add(Calendar.DAY_OF_YEAR, 1)
        }

        val unfinished = planned - completed
        val percent = if (planned == 0) 0 else completed * 100 / planned
        val periodStart = (sunday.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }.time
        val period = dateLabel.format(periodStart) + " – " + dateLabel.format(sunday.time)
        val summary = "HAFTA: " + period +
            "\n\nPlanlanan hedef: " + planned +
            "\nTamamlanan hedef: " + completed +
            "\nTamamlanmayan hedef: " + unfinished +
            "\nBaşarı oranı: " + percent + "%" +
            "\nDers uygulamasında geçirilen süre: " + formatDuration(tracked) +
            "\n\nGÜNLÜK ÖZET\n" + dailyLines.joinToString("\n") +
            "\n\nTamamlanmayan hedeflerini yeni haftaya aktarabilir veya planını güncelleyebilirsin."

        AlertDialog.Builder(this)
            .setTitle("Haftalık değerlendirmen")
            .setMessage(summary)
            .setPositiveButton("Tamam", null)
            .show()
    }

    private fun maybeShowWeeklyReview() {
        val now = Calendar.getInstance()
        val sunday = getReviewSunday()
        if (now.timeInMillis < sunday.timeInMillis) return
        val key = "weekly_review_shown_" + dayKey(sunday.time)
        if (prefs.getBoolean(key, false)) return
        prefs.edit().putBoolean(key, true).apply()
        showWeeklyReview()
    }

    private fun getTrackedMillis(date: Date): Long {
        val day = SimpleDateFormat("yyyyMMdd", Locale.US).format(date)
        return prefs.getLong("tracked_ms_$day", 0L)
    }

    private fun getPomodoroFocusMillis(date: Date): Long =
        prefs.getLong("pomodoro_focus_ms_" + dayKey(date), 0L)

    private fun getWeeklyPomodoroFocusMillis(): Long {
        val calendar = Calendar.getInstance()
        var total = 0L
        repeat(7) {
            total += getPomodoroFocusMillis(calendar.time)
            calendar.add(Calendar.DAY_OF_YEAR, -1)
        }
        return total
    }

    private fun recordPomodoroCompletion() {
        val day = dayKey()
        val duration = prefs.getInt("work_minutes", 45) * 60_000L
        prefs.edit()
            .putInt("pomodoro_completed_sessions", prefs.getInt("pomodoro_completed_sessions", 0) + 1)
            .putInt("pomodoro_sessions_" + day, prefs.getInt("pomodoro_sessions_" + day, 0) + 1)
            .putLong("pomodoro_focus_ms_" + day, getPomodoroFocusMillis(Date()) + duration)
            .apply()
    }

    private fun renderWeeklyActivityChart() {
        val card = addCard()
        card.addView(label("SON 7 GÜNÜN ÇALIŞMA GRAFİĞİ", 11f, muted, true))
        addGap(card, 10)
        val dates = (6 downTo 0).map { offset ->
            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }.time
        }
        val maxValue = dates.maxOfOrNull { maxOf(getTrackedMillis(it), getPomodoroFocusMillis(it)) }?.coerceAtLeast(1L) ?: 1L
        val dayFormat = SimpleDateFormat("EE", Locale("tr", "TR"))
        dates.forEach { date ->
            val dayRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            dayRow.addView(label(dayFormat.format(date).replaceFirstChar { it.uppercase(Locale("tr", "TR")) }, 11f, muted), LinearLayout.LayoutParams(dp(34), -2))
            val bars = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val tracked = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 1000
                progress = ((getTrackedMillis(date).toDouble() / maxValue) * 1000).toInt()
                progressTintList = ColorStateList.valueOf(Color.rgb(105, 166, 225))
                progressBackgroundTintList = ColorStateList.valueOf(Color.rgb(48, 70, 96))
            }
            val focus = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 1000
                progress = ((getPomodoroFocusMillis(date).toDouble() / maxValue) * 1000).toInt()
                progressTintList = ColorStateList.valueOf(green)
                progressBackgroundTintList = ColorStateList.valueOf(Color.rgb(48, 70, 96))
            }
            bars.addView(tracked, LinearLayout.LayoutParams(-1, dp(5)))
            bars.addView(View(this), LinearLayout.LayoutParams(1, dp(3)))
            bars.addView(focus, LinearLayout.LayoutParams(-1, dp(5)))
            dayRow.addView(bars, LinearLayout.LayoutParams(0, dp(16), 1f))
            card.addView(dayRow)
            addGap(card, 7)
        }
        card.addView(label("Mavi: ders uygulaması takibi   Yeşil: Pomodoro odağı", 10f, muted))
        content.addView(card)
    }

    private fun renderGoalHistory() {
        val card = addCard()
        card.addView(label("SON 7 GÜNÜN HEDEF GEÇMİŞİ", 11f, muted, true))
        addGap(card, 8)
        val calendar = Calendar.getInstance()
        val dayFormat = SimpleDateFormat("EEE, d MMM", Locale("tr", "TR"))
        repeat(7) {
            val date = calendar.time
            val items = getGoalsForDate(date)
            val done = items.count { it.startsWith("1|") }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(label(dayFormat.format(date).replaceFirstChar { it.uppercase(Locale("tr", "TR")) }, 13f, textColor), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(label(done.toString() + "/" + items.size.toString(), 13f, if (items.isNotEmpty() && done == items.size) green else muted, true))
            card.addView(row)
            if (it != 6) addGap(card, 8)
            calendar.add(Calendar.DAY_OF_YEAR, -1)
        }
        content.addView(card)
    }

    private fun getWeeklyTrackedMillis(): Long {
        val calendar = Calendar.getInstance()
        var total = 0L
        repeat(7) {
            total += getTrackedMillis(calendar.time)
            calendar.add(Calendar.DAY_OF_YEAR, -1)
        }
        return total
    }

    private fun formatDuration(milliseconds: Long): String {
        val minutes = TimeUnit.MILLISECONDS.toMinutes(milliseconds).coerceAtLeast(0L)
        val hours = minutes / 60L
        val remainder = minutes % 60L
        return if (hours > 0L) "${hours} sa ${remainder} dk" else "${remainder} dk"
    }

    private fun numberInput(value: Int): EditText = EditText(this).apply {
        setText(value.toString())
        setTextColor(textColor)
        textSize = 18f
        inputType = android.text.InputType.TYPE_CLASS_NUMBER
        setSingleLine(true)
        background = rounded(card2, 12)
        setPadding(dp(12), dp(8), dp(12), dp(8))
    }

    private fun startPomodoro(view: TextView) {
        if (pomodoroRemaining <= 0L) {
            pomodoroRemaining = (if (pomodoroIsBreak) prefs.getInt("break_minutes", 10) else prefs.getInt("work_minutes", 45)) * 60_000L
        }
        pomodoroRunning = true
        SoundEffects.play(this, if (pomodoroIsBreak) "break_start" else "work_start")
        pomodoroPhaseLabel?.text = if (pomodoroIsBreak) "MOLA ZAMANI" else "ODAKLANMAYA DEVAM ET"
        pomodoroDescription?.text = if (pomodoroIsBreak) "Mola süresi" else "Çalışma süresi"
        pomodoroTimer = object : CountDownTimer(pomodoroRemaining, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                pomodoroRemaining = millisUntilFinished
                pomodoroTimerText?.text = formatTime(millisUntilFinished)
            }
            override fun onFinish() {
                pomodoroRunning = false
                if (!pomodoroIsBreak) {
                    recordPomodoroCompletion()
                    pomodoroIsBreak = true
                    pomodoroRemaining = prefs.getInt("break_minutes", 10) * 60_000L
                    pomodoroPhaseLabel?.text = "MOLA ZAMANI"
                    pomodoroDescription?.text = "Biraz dinlen."
                    Toast.makeText(this@MainActivity, "Çalışma tamamlandı. Mola başladı.", Toast.LENGTH_LONG).show()
                    startPomodoro(view)
                } else {
                    pomodoroIsBreak = false
                    pomodoroRemaining = prefs.getInt("work_minutes", 45) * 60_000L
                    pomodoroTimerText?.text = formatTime(pomodoroRemaining)
                    pomodoroPhaseLabel?.text = "MOLA TAMAMLANDI"
                    pomodoroDescription?.text = "Yeni çalışma seansına hazırsın."
                    SoundEffects.play(this@MainActivity, "break_end")
                    Toast.makeText(this@MainActivity, "Mola tamamlandı. Hazır olduğunda yeni seansa başla.", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun renderSettingsDialog() {
        val options = arrayOf(
            "Ders uygulamasını seç",
            "Kullanım erişimi izni",
            "Ekran üzerinde gösterme izni",
            "Uyarı sesi",
            "Günlük çalışma hatırlatıcısı",
            "Günlük hatırlatıcıyı kapat",
            "Verileri dışa aktar (yedekle)",
            "Yedekten geri yükle"
        )
        AlertDialog.Builder(this)
            .setTitle("Ayarlar")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> openAppPicker()
                    1 -> startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    2 -> openOverlaySettings()
                    3 -> showSoundSettings()
                    4 -> showDailyReminderPicker()
                    5 -> cancelDailyReminder()
                    6 -> exportBackup()
                    7 -> importBackup()
                }
            }.show()
    }

    private fun scheduleWeeklyReviewReminder() {
        val alarm = getSystemService(ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_WEEKLY)
        val pending = PendingIntent.getBroadcast(this, 7102, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val next = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            set(Calendar.HOUR_OF_DAY, 19)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.WEEK_OF_YEAR, 1)
        }
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending)
    }

    private fun notificationsAllowed(): Boolean {
        return Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    private fun showDailyReminderPicker() {
        val hour = prefs.getInt("daily_reminder_hour", 18)
        val minute = prefs.getInt("daily_reminder_minute", 0)
        TimePickerDialog(this, { _, selectedHour, selectedMinute ->
            if (!notificationsAllowed()) {
                if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 902)
                Toast.makeText(this, "Bildirim iznini verdikten sonra hatırlatıcıyı yeniden ayarla.", Toast.LENGTH_LONG).show()
                return@TimePickerDialog
            }
            prefs.edit().putInt("daily_reminder_hour", selectedHour)
                .putInt("daily_reminder_minute", selectedMinute).putBoolean("daily_reminder_enabled", true).apply()
            scheduleDailyReminder()
            Toast.makeText(this, String.format(Locale("tr", "TR"), "Hatırlatıcı her gün %02d:%02d için ayarlandı.", selectedHour, selectedMinute), Toast.LENGTH_LONG).show()
        }, hour, minute, true).show()
    }

    private fun cancelDailyReminder() {
        prefs.edit().putBoolean("daily_reminder_enabled", false).apply()
        val intent = Intent(this, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_DAILY)
        val pending = PendingIntent.getBroadcast(this, 7101, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        (getSystemService(ALARM_SERVICE) as AlarmManager).cancel(pending)
        pending.cancel()
        Toast.makeText(this, "Günlük hatırlatıcı kapatıldı.", Toast.LENGTH_SHORT).show()
    }

    private fun scheduleDailyReminder() {
        val alarm = getSystemService(ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_DAILY)
        val pending = PendingIntent.getBroadcast(this, 7101, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, prefs.getInt("daily_reminder_hour", 18))
            set(Calendar.MINUTE, prefs.getInt("daily_reminder_minute", 0))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending)
    }

    private fun exportBackup() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "DersTakip_yedek.json")
        }
        startActivityForResult(intent, 9101)
    }

    private fun importBackup() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
        }
        startActivityForResult(intent, 9102)
    }

    private fun backupJson(): JSONObject {
        val root = JSONObject()
        val values = JSONObject()
        prefs.all.forEach { (key, value) ->
            val item = JSONObject()
            when (value) {
                is String -> item.put("type", "string").put("value", value)
                is Boolean -> item.put("type", "boolean").put("value", value)
                is Int -> item.put("type", "int").put("value", value)
                is Long -> item.put("type", "long").put("value", value)
                is Float -> item.put("type", "float").put("value", value.toDouble())
                is Set<*> -> {
                    item.put("type", "set")
                    val array = JSONArray()
                    value.filterIsInstance<String>().forEach { array.put(it) }
                    item.put("value", array)
                }
                else -> return@forEach
            }
            values.put(key, item)
        }
        root.put("format", "ders-takip-backup-v1")
        root.put("createdAt", System.currentTimeMillis())
        root.put("preferences", values)
        return root
    }

    private fun restoreBackup(json: String) {
        val root = JSONObject(json)
        require(root.optString("format") == "ders-takip-backup-v1") { "Yedek dosyası tanınmadı." }
        val values = root.getJSONObject("preferences")
        val editor = prefs.edit().clear()
        val keys = values.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val item = values.getJSONObject(key)
            val value = item.opt("value")
            when (item.optString("type")) {
                "string" -> editor.putString(key, value as? String ?: "")
                "boolean" -> editor.putBoolean(key, value as? Boolean ?: false)
                "int" -> editor.putInt(key, (value as? Number)?.toInt() ?: 0)
                "long" -> editor.putLong(key, (value as? Number)?.toLong() ?: 0L)
                "float" -> editor.putFloat(key, (value as? Number)?.toFloat() ?: 0f)
                "set" -> {
                    val array = item.optJSONArray("value") ?: JSONArray()
                    val set = mutableSetOf<String>()
                    for (i in 0 until array.length()) set.add(array.optString(i))
                    editor.putStringSet(key, set)
                }
            }
        }
        editor.putBoolean("running", false).apply()
        stopService(Intent(this, MonitorService::class.java))
        scheduleWeeklyReviewReminder()
        if (prefs.getBoolean("daily_reminder_enabled", false)) scheduleDailyReminder()
        renderTab()
        Toast.makeText(this, "Yedek başarıyla geri yüklendi.", Toast.LENGTH_LONG).show()
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data ?: return
        try {
            when (requestCode) {
                9101 -> {
                    val output = contentResolver.openOutputStream(uri) ?: throw IllegalStateException("Dosya açılamadı.")
                    output.use { it.write(backupJson().toString(2).toByteArray(Charsets.UTF_8)) }
                    Toast.makeText(this, "Yedek dosyası oluşturuldu.", Toast.LENGTH_LONG).show()
                }
                9102 -> {
                    val input = contentResolver.openInputStream(uri) ?: throw IllegalStateException("Dosya açılamadı.")
                    val json = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    AlertDialog.Builder(this)
                        .setTitle("Yedekten geri yükle")
                        .setMessage("Mevcut uygulama verileri seçtiğin yedekle değiştirilecek. Devam edilsin mi?")
                        .setNegativeButton("Vazgeç", null)
                        .setPositiveButton("Geri yükle") { _, _ ->
                            try { restoreBackup(json) }
                            catch (error: Exception) { Toast.makeText(this, "Yedek okunamadı: " + (error.message ?: "Geçersiz dosya"), Toast.LENGTH_LONG).show() }
                        }.show()
                }
            }
        } catch (error: Exception) {
            Toast.makeText(this, "İşlem başarısız: " + (error.message ?: "Bilinmeyen hata"), Toast.LENGTH_LONG).show()
        }
    }

    private fun showSoundSettings() {
        val scroll = ScrollView(this)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(12))
        }
        scroll.addView(panel)

        panel.addView(label("BİLDİRİM SESLERİ", 12f, muted, true))
        addGap(panel, 6)
        panel.addView(label("Ders akışındaki önemli anlar için sesleri ayrı ayrı ayarla.", 13f, muted))
        addGap(panel, 14)

        val master = Switch(this).apply {
            text = "Sesleri etkinleştir"
            setTextColor(textColor)
            isChecked = prefs.getBoolean("sound_enabled", true)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("sound_enabled", checked).apply()
            }
        }
        panel.addView(master)
        addGap(panel, 8)

        panel.addView(label("GENEL SES SEVİYESİ", 12f, muted, true))
        val volumeText = label("${prefs.getInt("sound_volume", 65)}%", 13f, textColor, true)
        panel.addView(volumeText)
        val volume = SeekBar(this).apply {
            max = 100
            progress = prefs.getInt("sound_volume", 65)
            progressTintList = ColorStateList.valueOf(Color.rgb(105, 166, 225))
            thumbTintList = ColorStateList.valueOf(Color.rgb(143, 196, 245))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    volumeText.text = "$value%"
                    if (fromUser) prefs.edit().putInt("sound_volume", value).apply()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        panel.addView(volume)
        addGap(panel, 12)

        val events = listOf(
            "warning" to "30 saniyelik derse dön uyarısı",
            "work_start" to "Çalışma başlayınca",
            "break_start" to "Mola başlayınca",
            "break_end" to "Mola bitince",
            "goal_done" to "Günlük hedef tamamlanınca",
            "tracking_stopped" to "Takip durunca"
        )
        val tones = arrayOf("Yumuşak çift ton", "Yükselen ton", "Kısa ve net ton")
        events.forEach { (key, title) ->
            val eventCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(card, 14)
                setPadding(dp(14), dp(10), dp(14), dp(10))
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(label(title, 14f, textColor, true), LinearLayout.LayoutParams(0, -2, 1f))
            val enabled = Switch(this).apply {
                isChecked = prefs.getBoolean("sound_$key", true)
                setOnCheckedChangeListener { _, checked ->
                    prefs.edit().putBoolean("sound_$key", checked).apply()
                }
            }
            row.addView(enabled)
            eventCard.addView(row)

            val spinner = Spinner(this).apply {
                adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, tones)
                setSelection(prefs.getInt("tone_$key", 0).coerceIn(0, tones.lastIndex))
                onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                    override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
                    override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                        prefs.edit().putInt("tone_$key", position).apply()
                    }
                }
            }
            eventCard.addView(spinner)
            val preview = makeButton("Sesi dene", false) { SoundEffects.preview(this, key) }
            eventCard.addView(preview)
            panel.addView(eventCard)
            addGap(panel, 8)
        }

        AlertDialog.Builder(this)
            .setTitle("Ses ayarları")
            .setView(scroll)
            .setPositiveButton("Tamam", null)
            .setNeutralButton("Varsayılana dön") { _, _ ->
                val editor = prefs.edit().putBoolean("sound_enabled", true).putInt("sound_volume", 65)
                events.forEach { (key, _) ->
                    editor.putBoolean("sound_$key", true).putInt("tone_$key", 0)
                }
                editor.apply()
                showSoundSettings()
            }
            .show()
    }

    private fun openAppPicker() {
        if (apps.isEmpty()) loadApps()
        if (apps.isEmpty()) {
            Toast.makeText(this, "Cihazda seçilebilir uygulama bulunamadı.", Toast.LENGTH_LONG).show()
            return
        }
        val names = apps.map { it.first }.toTypedArray()
        val current = prefs.getString("target_package", null)
        val checked = apps.indexOfFirst { it.second == current }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("Ders uygulamanı seç")
            .setSingleChoiceItems(names, checked) { dialog, which ->
                val chosen = apps[which]
                prefs.edit().putString("target_package", chosen.second).putString("target_name", chosen.first).apply()
                dialog.dismiss()
                renderTab()
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun loadApps() {
        val pm = packageManager
        apps = pm.getInstalledApplications(0)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null && it.packageName != packageName }
            .map { pm.getApplicationLabel(it).toString() to it.packageName }
            .sortedBy { it.first.lowercase() }
    }

    private fun startMonitoring() {
        if (prefs.getString("target_package", null).isNullOrBlank()) {
            openAppPicker()
            Toast.makeText(this, "Önce ders uygulaması seç.", Toast.LENGTH_SHORT).show()
            return
        }
        if (!hasUsagePermission()) {
            AlertDialog.Builder(this)
                .setMessage("Ders takibi için Kullanım Erişimi iznini açmalısın.")
                .setPositiveButton("Ayarları aç") { _, _ -> startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                .setNegativeButton("İptal", null).show()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            AlertDialog.Builder(this)
                .setMessage("30 saniyelik uyarı penceresi için ekran üzerinde gösterme izni gerekli.")
                .setPositiveButton("İzin ver") { _, _ -> openOverlaySettings() }
                .setNegativeButton("İptal", null).show()
            return
        }
        prefs.edit().putBoolean("running", true).apply()
        SoundEffects.play(this, "work_start")
        val intent = Intent(this, MonitorService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        renderTab()
        Toast.makeText(this, "Ders takibi başlatıldı.", Toast.LENGTH_SHORT).show()
    }

    private fun stopMonitoring() {
        prefs.edit().putBoolean("running", false).apply()
        SoundEffects.play(this, "tracking_stopped")
        stopService(Intent(this, MonitorService::class.java))
        renderTab()
        Toast.makeText(this, "Ders takibi durduruldu.", Toast.LENGTH_SHORT).show()
    }

    private fun hasUsagePermission(): Boolean {
        val ops = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName) == AppOpsManager.MODE_ALLOWED
    }

    private fun openOverlaySettings() {
        if (Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Ekran üzerinde gösterme izni açık.", Toast.LENGTH_SHORT).show()
        } else {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
    }

    private fun dayKey(date: Date = Date()): String =
        SimpleDateFormat("yyyyMMdd", Locale.US).format(date)

    private fun goalsPreferenceKey(date: Date = Date()): String =
        "daily_goals_json_${dayKey(date)}"

    private fun getGoalsForDate(date: Date): List<String> {
        val key = goalsPreferenceKey(date)
        val stored = prefs.all[key]
        if (stored is String) {
            return try {
                val array = JSONArray(stored)
                (0 until array.length()).map { array.getString(it) }
            } catch (_: Exception) { emptyList() }
        }
        val legacyKey = "daily_goals_${dayKey(date)}"
        val legacy = (prefs.all[legacyKey] as? Set<*>)?.filterIsInstance<String>() ?: emptyList()
        if (legacy.isNotEmpty()) prefs.edit().putString(key, JSONArray(legacy).toString()).apply()
        return legacy.sorted()
    }

    private fun getGoals(): List<String> {
        val today = getGoalsForDate(Date())
        if (today.isEmpty() && prefs.contains("daily_goals")) {
            val legacy = (prefs.all["daily_goals"] as? Set<*>)?.filterIsInstance<String>() ?: emptyList()
            if (legacy.isNotEmpty()) saveGoals(legacy)
            prefs.edit().remove("daily_goals").apply()
            return legacy.sorted()
        }
        return today
    }

    private fun saveGoals(goals: List<String>) {
        prefs.edit().putString(goalsPreferenceKey(), JSONArray(goals).toString()).apply()
    }

    private fun getPreviousDay(): Date =
        Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.time

    private fun getPreviousDayGoals(): List<String> {
        val previous = getPreviousDay()
        val key = goalsPreferenceKey(previous)
        val handledKey = "carry_handled_${dayKey(previous)}"
        val handled = prefs.getStringSet(handledKey, emptySet()) ?: emptySet()
        return getGoalsForDate(previous)
            .filter { it.startsWith("0|") && it !in handled }
            .sorted()
    }

    private fun handlePreviousGoal(goal: String, action: String) {
        val previous = getPreviousDay()
        val handledKey = "carry_handled_${dayKey(previous)}"
        val handled = (prefs.getStringSet(handledKey, emptySet()) ?: emptySet()).toMutableSet()
        handled.add(goal)
        prefs.edit().putStringSet(handledKey, handled).apply()

        when (action) {
            "carry" -> {
                val text = goal.substringAfter("|")
                saveGoals(getGoals() + "0|$text")
                Toast.makeText(this, "Hedef bugüne aktarıldı.", Toast.LENGTH_SHORT).show()
            }
            "delete" -> {
                val oldGoals = getGoalsForDate(previous).toMutableList()
                oldGoals.remove(goal)
                prefs.edit().putString(goalsPreferenceKey(previous), JSONArray(oldGoals).toString()).apply()
                Toast.makeText(this, "Eski hedef silindi.", Toast.LENGTH_SHORT).show()
            }
            "leave" -> Toast.makeText(this, "Hedef önceki günde bırakıldı.", Toast.LENGTH_SHORT).show()
        }
        renderTab()
    }

    private fun renderCarryOverGoals() {
        val pending = getPreviousDayGoals()
        if (pending.isEmpty()) return

        addGap(content, 14)
        val carryCard = addCard()
        carryCard.addView(label("DÜNDEN KALAN HEDEFLER", 11f, Color.rgb(143, 196, 245), true))
        addGap(carryCard, 5)
        carryCard.addView(label("Tamamlanmamış hedeflerin için bir karar ver.", 12f, muted))
        pending.forEach { goal ->
            addGap(carryCard, 10)
            carryCard.addView(label(goal.substringAfter("|"), 14f, textColor, true))
            addGap(carryCard, 6)
            val actions = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            actions.addView(makeButton("Yarına aktar", true) {
                handlePreviousGoal(goal, "carry")
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(4) })
            actions.addView(makeButton("Bugün bırak", false) {
                handlePreviousGoal(goal, "leave")
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(4); marginEnd = dp(4) })
            actions.addView(makeButton("Sil", false) {
                AlertDialog.Builder(this)
                    .setMessage("Bu eski hedef silinsin mi?")
                    .setNegativeButton("Vazgeç", null)
                    .setPositiveButton("Sil") { _, _ -> handlePreviousGoal(goal, "delete") }
                    .show()
            }, LinearLayout.LayoutParams(0, -2, 0.65f).apply { marginStart = dp(4) })
            carryCard.addView(actions)
        }
        content.addView(carryCard)
    }

    private fun showAddGoalDialog() {
        val input = EditText(this).apply {
            hint = "Örn. Fonksiyonlar - 4 saat"
            setTextColor(textColor)
            setHintTextColor(muted)
        }
        AlertDialog.Builder(this)
            .setTitle("Yeni günlük hedef")
            .setView(input)
            .setNegativeButton("İptal", null)
            .setPositiveButton("Ekle") { _, _ ->
                val value = input.text.toString().trim()
                if (value.isNotEmpty()) {
                    saveGoals(getGoals() + "0|$value")
                    renderTab()
                }
            }.show()
    }

    private fun formatTime(ms: Long): String {
        val total = TimeUnit.MILLISECONDS.toSeconds(ms).coerceAtLeast(0)
        return String.format("%02d:%02d", total / 60, total % 60)
    }

    override fun onResume() {
        super.onResume()
        if (::content.isInitialized) {
            renderTab()
            maybeShowWeeklyReview()
        }
    }

    override fun onDestroy() {
        pomodoroTimer?.cancel()
        super.onDestroy()
    }
}
