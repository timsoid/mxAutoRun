package ru.timsoid.mxautorun

import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.switchmaterial.SwitchMaterial
import io.appmetrica.analytics.AppMetrica
import org.json.JSONArray
import org.json.JSONObject
import java.util.*
import android.content.res.Configuration

class MainActivity : AppCompatActivity() {

    private lateinit var mainContentWrapper: View
    private lateinit var permissionBlock: View
    private lateinit var btnGrantPermission: Button

    private lateinit var switchOverlayAutoStart: SwitchMaterial
    private lateinit var seekLaunchDelay: SeekBar
    private lateinit var txtDelayLabel: TextView
    private lateinit var appsContainer: LinearLayout
    private lateinit var btnAddApp: ExtendedFloatingActionButton
    private lateinit var btnTestRun: ExtendedFloatingActionButton
    private lateinit var btnSupport: ExtendedFloatingActionButton

    data class AppItem(
        val packageName: String,
        val name: String,
        val dataUri: String = "",
        val action: String = "",
        val minimize: Boolean = false,
        val timeout: Int = 60,
        val startTime: String = "00:00",
        val endTime: String = "23:59",
        val weekDays: ArrayList<Boolean> = arrayListOf(true, true, true, true, true, true, true)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)


            // --- НАЧАЛО НОВОГО КОДА ДЛЯ АДАПТАЦИИ ЭКРАНА ---
            val appContainer = findViewById<FrameLayout>(R.id.appContainer)
            val emptyRightSpace = findViewById<View>(R.id.emptyRightSpace)

            if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                // АЛЬБОМНАЯ: Приложение 1/3, Пустота 2/3
                (appContainer.layoutParams as LinearLayout.LayoutParams).weight = 1f
                emptyRightSpace.visibility = View.VISIBLE
                (emptyRightSpace.layoutParams as LinearLayout.LayoutParams).weight = 2f
            } else {
                // ПОРТРЕТНАЯ: Приложение на весь экран, Пустота скрыта
                (appContainer.layoutParams as LinearLayout.LayoutParams).weight = 3f
                emptyRightSpace.visibility = View.GONE
                (emptyRightSpace.layoutParams as LinearLayout.LayoutParams).weight = 0f
            }


            // Инициализация контейнеров для проверки разрешений
            mainContentWrapper = findViewById(R.id.mainContentWrapper)
// ... дальше идет твой старый код ...
        // Инициализация контейнеров для проверки разрешений
        mainContentWrapper = findViewById(R.id.mainContentWrapper)
        permissionBlock = findViewById(R.id.permissionBlock)
        btnGrantPermission = findViewById(R.id.btnGrantPermission)

        // Инициализация элементов управления
        switchOverlayAutoStart = findViewById(R.id.switchOverlayAutoStart)
        seekLaunchDelay = findViewById(R.id.seekLaunchDelay)
        txtDelayLabel = findViewById(R.id.txtDelayLabel)
        appsContainer = findViewById(R.id.appsContainer)
        btnAddApp = findViewById(R.id.btnAddApp)
        btnTestRun = findViewById(R.id.btnTestRun)
        btnSupport = findViewById(R.id.btnSupport)

        // Кнопка выдачи разрешений
        btnGrantPermission.setOnClickListener {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivity(intent)
        }

        // Кнопка поддержки проекта
        btnSupport.setOnClickListener {
            AppMetrica.reportEvent("support_developer_clicked")
            AppMetrica.sendEventsBuffer()
            showSupportDialog()
        }

        loadSettings()
        refreshAppsList()

        // Слушатели настроек
        switchOverlayAutoStart.setOnCheckedChangeListener { _, isChecked ->
            getSharedPreferences("OverlayPrefs", Context.MODE_PRIVATE)
                .edit().putBoolean("autoStart", isChecked).apply()
        }

        seekLaunchDelay.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val value = if (progress < 1) 1 else progress
                txtDelayLabel.text = "Пауза между запусками: $value сек"
                if (fromUser) {
                    getSharedPreferences("OverlayPrefs", Context.MODE_PRIVATE)
                        .edit().putInt("launchDelay", value).apply()
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        btnAddApp.setOnClickListener { showAppPicker() }

        btnTestRun.setOnClickListener {
            val intent = Intent(this, AutorunService::class.java).apply { action = "ACTION_AUTOLAUNCH" }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        }

        checkPermissionAndToggleUI()
    }

    override fun onResume() {
        super.onResume()
        checkPermissionAndToggleUI()
    }

    private fun checkPermissionAndToggleUI() {
        if (Settings.canDrawOverlays(this)) {
            mainContentWrapper.visibility = View.VISIBLE
            permissionBlock.visibility = View.GONE
        } else {
            mainContentWrapper.visibility = View.GONE
            permissionBlock.visibility = View.VISIBLE
        }
    }

    private fun showSupportDialog() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 40, 60, 40)
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            gravity = Gravity.CENTER_HORIZONTAL
        }

        root.addView(TextView(this).apply {
            text = "Поддержка проекта"
            setTextColor(Color.WHITE)
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, 30)
        })

        root.addView(TextView(this).apply {
            text = "Если вам нравится mxAutoRun, вы можете поддержать его развитие. Вы можете отправить донат и угостить автора кофе \uD83D\uDE00"
            setTextColor(Color.LTGRAY)
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 40)
        })

        val qrView = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(500, 500)
            setImageResource(R.drawable.qr_support) // Изображение QR-кода
            setPadding(0, 0, 0, 40)
        }
        root.addView(qrView)

        val btnPay = Button(this).apply {
            text = "Перейти к оплате СБП или картой"
            setTextColor(Color.BLACK)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#03DAC5"))
            setOnClickListener {
                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://pay.cloudtips.ru/p/01e79f24"))
                startActivity(browserIntent)
            }
        }
        root.addView(btnPay)

        AlertDialog.Builder(this)
            .setView(root)
            .setPositiveButton("Закрыть", null)
            .show()
    }

    private fun loadSettings() {
        val prefs = getSharedPreferences("OverlayPrefs", Context.MODE_PRIVATE)
        switchOverlayAutoStart.isChecked = prefs.getBoolean("autoStart", false)
        val delay = prefs.getInt("launchDelay", 5)
        seekLaunchDelay.progress = delay
        txtDelayLabel.text = "Пауза между запусками: $delay сек"
    }

    private fun refreshAppsList() {
        appsContainer.removeAllViews()
        val list = getSavedApps()

        if (list.isEmpty()) {
            val tv = TextView(this).apply {
                text = "Список пуст"
                setTextColor(Color.GRAY)
                textSize = 18f
                gravity = Gravity.CENTER
                setPadding(0, 40, 0, 40)
            }
            appsContainer.addView(tv)
            return
        }

        list.forEachIndexed { index, item ->
            appsContainer.addView(createInfoCard(item, index, list.size))
        }
    }

    private fun createInfoCard(item: AppItem, index: Int, listSize: Int): CardView {
        val card = CardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, 0, 0, 20)
            }
            radius = 16f
            setCardBackgroundColor(Color.parseColor("#252525"))
            setContentPadding(20, 20, 20, 20)
        }

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val top = LinearLayout(this).apply { gravity = Gravity.TOP }

        val icon = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(100, 100)
            try {
                if (item.action == "SPECIAL_ACTION_WAIT_INTERNET") {
                    setImageResource(android.R.drawable.ic_popup_sync)
                    setColorFilter(Color.parseColor("#FF9800"))
                } else {
                    setImageDrawable(packageManager.getApplicationIcon(item.packageName))
                }
            } catch (e: Exception) {
                setImageResource(android.R.drawable.sym_def_app_icon)
            }
        }

        val textLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = 20 }
        }

        textLayout.addView(TextView(this).apply {
            text = item.name
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
        })

        fun addDetail(str: String, col: Int) {
            textLayout.addView(TextView(this).apply {
                text = str
                setTextColor(col)
                textSize = 13f
                setPadding(0, 4, 0, 0)
            })
        }

        if (item.action == "SPECIAL_ACTION_WAIT_INTERNET") {
            addDetail("⚙️ Ожидание сети: ${item.timeout} сек", Color.parseColor("#FF9800"))
        } else {
            if (item.packageName.isNotEmpty()) addDetail("📦 ${item.packageName}", Color.LTGRAY)
            if (item.dataUri.isNotEmpty()) addDetail("🔗 URI: ${item.dataUri}", Color.parseColor("#03DAC5"))
            if (item.action.isNotEmpty()) addDetail("🎬 Action: ${item.action}", Color.parseColor("#03DAC5"))
            if (item.minimize) addDetail("📉 Свернуть после запуска", Color.parseColor("#FF9800"))
        }

        val daysText = getWeekDaysString(item.weekDays)
        val timeText = if (item.startTime == "00:00" && item.endTime == "23:59") "⏰ Всегда" else "⏰ ${item.startTime} - ${item.endTime}"
        addDetail("$timeText\n$daysText", Color.CYAN)

        top.addView(icon)
        top.addView(textLayout)
        root.addView(top)

        val btns = LinearLayout(this).apply {
            gravity = Gravity.END
            setPadding(0, 10, 0, 0)
        }

        fun createBtn(iconRes: Int, col: Int, action: () -> Unit) = ImageView(this).apply {
            setImageResource(iconRes)
            setColorFilter(col)
            setPadding(15, 15, 15, 15)
            layoutParams = LinearLayout.LayoutParams(100, 100).apply { marginStart = 10 }
            setOnClickListener { action() }
            val out = TypedValue()
            theme.resolveAttribute(android.R.attr.selectableItemBackground, out, true)
            setBackgroundResource(out.resourceId)
        }

        val up = createBtn(android.R.drawable.ic_media_play, Color.GRAY) { moveApp(index, -1) }.apply { rotation = -90f }
        if (index == 0) up.visibility = View.INVISIBLE

        val down = createBtn(android.R.drawable.ic_media_play, Color.GRAY) { moveApp(index, 1) }.apply { rotation = 90f }
        if (index == listSize - 1) down.visibility = View.INVISIBLE

        btns.addView(up)
        btns.addView(down)
        btns.addView(createBtn(android.R.drawable.ic_menu_edit, Color.parseColor("#03DAC5")) { showCustomParamsDialog(item, index) })
        btns.addView(createBtn(android.R.drawable.ic_menu_delete, Color.parseColor("#CF6679")) { removeApp(index) })

        root.addView(btns)
        card.addView(root)

        return card
    }

    private fun getWeekDaysString(days: ArrayList<Boolean>): String {
        if (days.all { it }) return "📅 Каждый день"
        val names = arrayOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
        val sb = StringBuilder("📅 ")
        days.forEachIndexed { i, b -> if (b) sb.append(names[i]).append(" ") }
        return sb.toString().trim()
    }

    private fun getSavedApps(): ArrayList<AppItem> {
        val prefs = getSharedPreferences("OverlayPrefs", Context.MODE_PRIVATE)
        val json = prefs.getString("autoStartList", "[]") ?: "[]"
        val list = ArrayList<AppItem>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val d = ArrayList<Boolean>()
                val dj = o.optJSONArray("weekDays") ?: JSONArray().apply { repeat(7) { put(true) } }
                for (j in 0..6) d.add(dj.getBoolean(j))

                list.add(AppItem(
                    o.getString("pkg"),
                    o.getString("name"),
                    o.optString("data"),
                    o.optString("action"),
                    o.optBoolean("minimize"),
                    o.optInt("timeout", 60),
                    o.optString("startTime", "00:00"),
                    o.optString("endTime", "23:59"),
                    d
                ))
            }
        } catch (e: Exception) { e.printStackTrace() }
        return list
    }

    private fun saveList(list: ArrayList<AppItem>) {
        val arr = JSONArray()
        list.forEach { item ->
            val o = JSONObject().apply {
                put("pkg", item.packageName)
                put("name", item.name)
                put("data", item.dataUri)
                put("action", item.action)
                put("minimize", item.minimize)
                put("timeout", item.timeout)
                put("startTime", item.startTime)
                put("endTime", item.endTime)
                val dj = JSONArray()
                item.weekDays.forEach { dj.put(it) }
                put("weekDays", dj)
            }
            arr.put(o)
        }
        getSharedPreferences("OverlayPrefs", Context.MODE_PRIVATE).edit().putString("autoStartList", arr.toString()).apply()
        refreshAppsList()
    }

    private fun moveApp(idx: Int, dir: Int) {
        val list = getSavedApps()
        val target = idx + dir
        if (target in 0 until list.size) {
            Collections.swap(list, idx, target)
            saveList(list)
        }
    }

    private fun removeApp(idx: Int) {
        val list = getSavedApps()
        if (idx in 0 until list.size) {
            list.removeAt(idx)
            saveList(list)
        }
    }

    private fun showAppPicker() {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val presets = listOf(
            AppItem("", "🌐 Дождаться интернета", "", "SPECIAL_ACTION_WAIT_INTERNET"),
            AppItem("ru.yandex.music", "🎵 Я.Музыка: Моя волна", "yandexmusic://radio/user/onyourwave?play=true", ""),
            AppItem("ru.yandex.music", "❤️ Я.Музыка: Моя коллекция", "yandexmusic://play-vibe?seeds=settingDiversity:favorite", ""),
            AppItem("ru.yandex.yandexnavi", "🏠 Я.Навигатор: Домой", "", "ru.yandex.yandexmaps.action.ROUTE_TO_HOME_SHORTCUT"),
            AppItem("ru.yandex.yandexnavi", "💼 Я.Навигатор: На работу", "", "ru.yandex.yandexmaps.action.ROUTE_TO_WORK_SHORTCUT")
        )

        val installedApps = pm.queryIntentActivities(intent, 0)
            .map { AppItem(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .sortedBy { it.name }

        val fullList = presets + installedApps

        AlertDialog.Builder(this)
            .setTitle("Выберите приложение или команду")
            .setItems(fullList.map { it.name }.toTypedArray()) { _, which ->
                showCustomParamsDialog(fullList[which])
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun setupTimePicker(editText: EditText) {
        editText.isFocusable = false
        editText.isClickable = true
        editText.inputType = InputType.TYPE_NULL
        editText.setOnClickListener {
            val currentText = editText.text.toString()
            val parts = currentText.split(":")
            var hour = 0
            var minute = 0
            if (parts.size == 2) {
                hour = parts[0].toIntOrNull() ?: 0
                minute = parts[1].toIntOrNull() ?: 0
            } else {
                val cal = Calendar.getInstance()
                hour = cal.get(Calendar.HOUR_OF_DAY)
                minute = cal.get(Calendar.MINUTE)
            }
            TimePickerDialog(this, { _, h, m -> editText.setText(String.format("%02d:%02d", h, m)) }, hour, minute, true).show()
        }
    }

    private fun showCustomParamsDialog(item: AppItem, editIdx: Int = -1) {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
            setBackgroundColor(Color.parseColor("#1E1E1E"))
        }

        // Заголовок приложения
        root.addView(TextView(this).apply {
            text = item.name
            setTextColor(Color.WHITE)
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, 20)
        })

        fun addLabel(s: String, col: Int = Color.CYAN) = root.addView(TextView(this).apply {
            text = s
            setTextColor(col)
            setPadding(0, 20, 0, 5)
        })

        val weekDays = ArrayList(item.weekDays)
        val btnDays = Button(this).apply {
            text = "Дни недели: " + if (weekDays.all { it }) "Все" else "Выбрать..."
            setTextColor(Color.BLACK)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#03DAC5"))
            setOnClickListener {
                val names = arrayOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
                AlertDialog.Builder(this@MainActivity).setTitle("Дни запуска")
                    .setMultiChoiceItems(names, BooleanArray(7) { weekDays[it] }) { _, w, c -> weekDays[w] = c }
                    .setPositiveButton("ОК") { _, _ -> text = "Дни недели: " + if (weekDays.all { it }) "Все" else "Выбрано" }
                    .show()
            }
        }
        root.addView(btnDays)

        addLabel("Интервал времени (нажмите для выбора):")
        val timeLayout = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        val inputStartTime = EditText(this).apply {
            setText(item.startTime)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val inputEndTime = EditText(this).apply {
            setText(item.endTime)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        setupTimePicker(inputStartTime)
        setupTimePicker(inputEndTime)

        timeLayout.addView(inputStartTime)
        timeLayout.addView(TextView(this).apply { text = " — "; setTextColor(Color.WHITE); gravity = Gravity.CENTER })
        timeLayout.addView(inputEndTime)
        root.addView(timeLayout)
        root.addView(TextView(this).apply { text = "Пример: 07:00 — 09:00. Всегда: 00:00 — 23:59"; setTextColor(Color.GRAY); textSize = 12f })

        val isWaitInternet = (item.action == "SPECIAL_ACTION_WAIT_INTERNET")
        val editTimeout = EditText(this).apply { setText(item.timeout.toString()); inputType = InputType.TYPE_CLASS_NUMBER; setTextColor(Color.WHITE) }
        val editUri = EditText(this).apply { setText(item.dataUri); hint = "Data URI"; setTextColor(Color.WHITE) }
        val editAction = EditText(this).apply { setText(item.action); hint = "Action"; setTextColor(Color.WHITE) }
        val switchMin = SwitchMaterial(this).apply { text = "Свернуть после запуска"; isChecked = item.minimize; setTextColor(Color.WHITE) }

        if (isWaitInternet) {
            addLabel("Таймаут ожидания (сек):")
            root.addView(editTimeout)
        } else {
            addLabel("URI / Ссылка (необязательно):"); root.addView(editUri)
            addLabel("Action (необязательно):"); root.addView(editAction)
            root.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, 20) })
            root.addView(switchMin)
        }

        AlertDialog.Builder(this).setTitle("Настройка параметров")
            .setView(root)
            .setPositiveButton("Сохранить") { _, _ ->
                val newItem = item.copy(
                    dataUri = editUri.text.toString().trim(),
                    action = editAction.text.toString().trim(),
                    timeout = editTimeout.text.toString().toIntOrNull() ?: 60,
                    minimize = switchMin.isChecked,
                    startTime = inputStartTime.text.toString(),
                    endTime = inputEndTime.text.toString(),
                    weekDays = weekDays
                )
                val list = getSavedApps()
                if (editIdx != -1) list[editIdx] = newItem else list.add(newItem)
                saveList(list)
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
}