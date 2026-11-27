package ru.timsoid.mxautorun

import android.view.WindowManager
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
        // 1. Получаем все нужные размеры из ресурсов
        val titleSizePx = resources.getDimension(R.dimen.title_text_size)
        val optionSizePx = resources.getDimension(R.dimen.option_text_size)
        // Твоя новая переменная для кнопки закрыть
        val sharedSizePx = resources.getDimension(R.dimen.sharedSizePx)

        // Узнаем ширину экрана магнитолы/планшета/телефона
        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels

        // Считаем ширину ВИДИМОГО темного окна (50% для широких экранов, 90% для телефонов)
        val boxWidth = if (screenWidth > 1200) {
            (screenWidth * 0.5f).toInt()
        } else {
            (screenWidth * 0.9f).toInt()
        }

        // 2. Создаем чистый Dialog без системного заголовка
        val dialog = android.app.Dialog(this)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)

        // --- МАТРЕШКА: УРОВЕНЬ 1 (Невидимый прозрачный слой на весь экран) ---
        val fullScreenLayer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER // Центрирует наше будущее окно
            layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.TRANSPARENT) // Абсолютно прозрачный

            // Закрываем диалог, если тапнуть мимо темного окна (как в стандартном Android)
            setOnClickListener { dialog.dismiss() }
        }

        // --- МАТРЕШКА: УРОВЕНЬ 2 (Наше видимое темное окно с контентом) ---
        val dialogBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 40, 60, 40)
            setBackgroundColor(Color.parseColor("#1E1E1E")) // Твой темный фон
            gravity = android.view.Gravity.CENTER_HORIZONTAL

            // ЖЕСТКО ЗАДАЕМ ШИРИНУ ИМЕННО ЭТОМУ БЛОКУ!
            layoutParams = LinearLayout.LayoutParams(boxWidth, LinearLayout.LayoutParams.WRAP_CONTENT)

            // Перехватываем клики внутри окна, чтобы оно случайно не закрылось
            setOnClickListener { }
        }

        // --- НАПОЛНЯЕМ ОКНО ---

        // 1. Заголовок
        dialogBox.addView(TextView(this).apply {
            text = "Спасибо за поддержку!"
            setTextColor(Color.WHITE)
            gravity = android.view.Gravity.CENTER
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, titleSizePx)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setPadding(0, 0, 0, 30)
        })

        // 2. Описание
        dialogBox.addView(TextView(this).apply {
            text = "Если вам нравится mxAutoRun, вы можете поддержать его развитие. Вы можете отправить донат и угостить автора кофе \uD83D\uDE00"
            setTextColor(Color.LTGRAY)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, optionSizePx)
            gravity = android.view.Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setPadding(0, 0, 0, 40)
        })

        // Читаем размер QR-кода.
        // Android сам подставит 250dp для land и 350dp для обычного экрана!
        val qrSizePx = resources.getDimensionPixelSize(R.dimen.qr_code_size)

        // 3. Адаптивный QR-код
        val qrView = ImageView(this).apply {
            // Подставляем полученный размер в ширину и высоту
            layoutParams = LinearLayout.LayoutParams(qrSizePx, qrSizePx)

            setImageResource(R.drawable.qr_support)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(0, 0, 0, 40)
        }
        dialogBox.addView(qrView)

        // 4. Кнопка оплаты (бирюзовая)
        val btnPay = Button(this).apply {
            text = "Перейти к оплате СБП или картой"
            setTextColor(Color.BLACK)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, optionSizePx)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#03DAC5"))
            setPadding(20, 20, 20, 20)

            setOnClickListener {
                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://pay.cloudtips.ru/p/01e79f24"))
                startActivity(browserIntent)
            }
        }
        dialogBox.addView(btnPay)

        // 5. Кнопка "ЗАКРЫТЬ" (с твоим новым размером sharedSizePx)
        val btnClose = Button(this).apply {
            text = "ЗАКРЫТЬ"
            setTextColor(Color.parseColor("#BB86FC")) // Фиолетовый акцент
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, sharedSizePx) // Твоя переменная
            typeface = Typeface.DEFAULT_BOLD
            setBackgroundColor(Color.TRANSPARENT)

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.topMargin = 40
            layoutParams = params

            setOnClickListener { dialog.dismiss() }
        }
        dialogBox.addView(btnClose)

        // --- ФИНАЛЬНАЯ СБОРКА ---

        // Кладем видимое окно в прозрачный центрирующий слой
        fullScreenLayer.addView(dialogBox)

        // Отдаем эту конструкцию диалогу и показываем
        dialog.setContentView(fullScreenLayer)
        dialog.show()

        // Разрешаем системному окну занять весь экран (иначе прошивка обидится),
        // но делаем его фон полностью прозрачным!
        dialog.window?.let { window ->
            window.setLayout(
                android.view.WindowManager.LayoutParams.MATCH_PARENT,
                android.view.WindowManager.LayoutParams.MATCH_PARENT
            )
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        }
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
                } else if (item.action == "SPECIAL_ACTION_GENERIC_PLAY") { // Добавляем это
                    setImageResource(android.R.drawable.ic_media_play)
                    setColorFilter(Color.parseColor("#03DAC5"))
                } else {
                    setImageDrawable(packageManager.getApplicationIcon(item.packageName))
                }
            } catch (e: Exception) {
                // Если приложение не установлено, ставим стандартного андроида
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
            // Меняем на это:
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.task_title_size))
            typeface = Typeface.DEFAULT_BOLD
        })

        fun addDetail(str: String, col: Int) {
            textLayout.addView(TextView(this).apply {
                text = str
                setTextColor(col)
                // Меняем на это:
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.task_detail_size))
                setPadding(0, 4, 0, 0)
            })
        }

        if (item.action == "SPECIAL_ACTION_WAIT_INTERNET") {
            addDetail("⚙️ Ожидание сети: ${item.timeout} сек", Color.parseColor("#FF9800"))
        } else if (item.action == "SPECIAL_ACTION_RESUME_MUSIC") {
            addDetail("Воспроизведение плейлиста продолжится с того места, где оно было остановлено. Например, если вы слушаете «Мне нравится» по порядку.", Color.parseColor("#03DAC5"))
        } else if (item.action == "SPECIAL_ACTION_GENERIC_PLAY") { // Добавляем это
            addDetail("Перед выполнением данной задачи добавьте предварительный шаг — запуск вашего плеера.", Color.parseColor("#03DAC5"))
        } else {
            // Стандартный вывод для обычных приложений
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
            AppItem("ru.yandex.music", "⏯️ Я.Музыка: Продолжить слушать", "", "SPECIAL_ACTION_RESUME_MUSIC") ,
            AppItem("ru.yandex.music", "🎵 Я.Музыка: Моя волна", "yandexmusic://radio/user/onyourwave?play=true", ""),
            AppItem("ru.yandex.music", "❤️ Я.Музыка: Моя коллекция", "yandexmusic://play-vibe?seeds=settingDiversity:favorite", ""),
            AppItem("ru.yandex.yandexnavi", "🏠 Я.Навигатор: Домой", "", "ru.yandex.yandexmaps.action.ROUTE_TO_HOME_SHORTCUT"),
            AppItem("ru.yandex.yandexnavi", "💼 Я.Навигатор: На работу", "", "ru.yandex.yandexmaps.action.ROUTE_TO_WORK_SHORTCUT"),
            AppItem("", "⏯️ Нажать Play в активном плеере", "", "SPECIAL_ACTION_GENERIC_PLAY")
        )

        val installedApps = pm.queryIntentActivities(intent, 0)
            .map { AppItem(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .sortedBy { it.name }

        val fullList = presets + installedApps
        val namesArray = fullList.map { it.name }.toTypedArray()

        // 1. Достаем наши размеры
        val titleSizePx = resources.getDimension(R.dimen.add_app_title_size)
        val bodySizePx = resources.getDimension(R.dimen.add_app_body_size)
        val btnSizePx = resources.getDimension(R.dimen.bottom_btn_size)

        // ВЫСЧИТЫВАЕМ РАЗМЕР ИКОНКИ: делаем ее в 1.8 раза больше текста, чтобы смотрелось гармонично
        val iconSizePx = (bodySizePx * 1.8f).toInt()

        val customTitleView = TextView(this).apply {
            text = "Выберите приложение или команду"
            setTextColor(Color.parseColor("#BB86FC"))
            setBackgroundColor(Color.parseColor("#424242"))
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, titleSizePx)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(20, 10, 20, 10) // Немного увеличил отступы сверху и снизу для симметрии с кнопкой
            gravity = Gravity.CENTER
        }

        // Твой адаптер остается БЕЗ ИЗМЕНЕНИЙ
        val adapter = object : android.widget.ArrayAdapter<String>(this, android.R.layout.select_dialog_item, namesArray) {
            override fun getView(position: Int, convertView: android.view.View?, parent: android.view.ViewGroup): android.view.View {
                val view = super.getView(position, convertView, parent) as TextView

                view.setTextColor(Color.WHITE)
                view.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, bodySizePx)
                view.setPadding(50, 20, 10, 20) // Сделал отступы чуть ровнее
                view.gravity = Gravity.CENTER_VERTICAL
                view.compoundDrawablePadding = 40

                val item = fullList[position]
                var icon: android.graphics.drawable.Drawable? = null

                if (item.packageName.isNotEmpty()) {
                    try {
                        icon = pm.getApplicationIcon(item.packageName)
                    } catch (e: Exception) {}
                }

                if (icon != null) {
                    icon.setBounds(0, 0, iconSizePx, iconSizePx)
                    view.setCompoundDrawables(icon, null, null, null)
                } else {
                    view.setCompoundDrawables(null, null, null, null)
                }

                return view
            }
        }

        // --- 1. СОЗДАЕМ СВОЙ СПИСОК ---
        val customListView = android.widget.ListView(this).apply {
            this.adapter = adapter
            setBackgroundColor(Color.parseColor("#1E1E1E")) // Темный фон списка
            divider = android.graphics.drawable.ColorDrawable(Color.DKGRAY) // Аккуратные разделители
            dividerHeight = 1
        }

        // --- 2. СОЗДАЕМ НАШУ КНОПКУ ОТМЕНА ---
        val btnCancel = TextView(this).apply {
            text = "ОТМЕНА"
            setTextColor(Color.parseColor("#BB86FC"))
            setBackgroundColor(Color.parseColor("#424242")) // Серый фон
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, titleSizePx) // Размер как у заголовка
            typeface = Typeface.DEFAULT_BOLD
            setPadding(40, 10, 40, 10)
            gravity = Gravity.CENTER
            isClickable = true
        }

        // --- 3. СОБИРАЕМ СПИСОК И КНОПКУ В ОДИН БЛОК ---
        val dialogContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1E1E1E"))

            // Список забирает всё свободное место (weight = 1f)
            val listParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            addView(customListView, listParams)

            // Кнопка ложится в самый низ
            addView(btnCancel, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
        }

        // --- 4. СОЗДАЕМ ДИАЛОГ ---
        var dialog: AlertDialog? = null

        dialog = AlertDialog.Builder(this)
            .setCustomTitle(customTitleView)
            .setView(dialogContent) // Передаем нашу сборку
            // Вырезали .setAdapter и .setNegativeButton
            .create()

        // --- 5. ВЕШАЕМ КЛИКИ ---

        // Обработка клика по элементу списка (то, что раньше делал setAdapter)
        customListView.setOnItemClickListener { _, _, position, _ ->
            showCustomParamsDialog(fullList[position])
            dialog?.dismiss() // Закрываем окно выбора
        }

        // Обработка клика по нашей кнопке Отмена
        btnCancel.setOnClickListener {
            dialog?.dismiss()
        }

        // --- 6. ПОКАЗЫВАЕМ ---
        dialog.show()
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.parseColor("#424242")))
        dialog.show()

        dialog.listView?.setBackgroundColor(Color.parseColor("#1E1E1E"))
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.parseColor("#424242")))

        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.apply {
            setTextColor(Color.parseColor("#BB86FC"))
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, btnSizePx)

            // --- БЕЗОПАСНЫЙ СПОСОБ ПОДНЯТЬ ТЕКСТ ---
            // Увеличиваем внутренний отступ снизу на 40 пикселей (можешь менять цифру).
            // Текст поднимется, а кнопка останется на месте и станет больше для нажатия.
            setPadding(paddingLeft, paddingTop, paddingRight, paddingBottom + 20)
        }
    }

    private fun setupTimePicker(editText: EditText) {
        editText.isFocusable = false
        editText.setOnClickListener {
            val parts = editText.text.toString().split(":")
            val h = if (parts.size == 2) parts[0].toIntOrNull() ?: 0 else 0
            val m = if (parts.size == 2) parts[1].toIntOrNull() ?: 0 else 0

            // 1. Создаем чистый Dialog (не AlertDialog!)
            val dialog = android.app.Dialog(this)
            dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)

            // 2. Часы (TimePicker)
            val contextWrapper = android.view.ContextThemeWrapper(this, android.R.style.Theme_Holo_Dialog)
            val timePicker = android.widget.TimePicker(contextWrapper).apply {
                setIs24HourView(true)
                if (android.os.Build.VERSION.SDK_INT >= 23) {
                    hour = h
                    minute = m
                } else {
                    @Suppress("DEPRECATION")
                    currentHour = h
                    @Suppress("DEPRECATION")
                    currentMinute = m
                }
            }

            // Масштаб
            val outValue = android.util.TypedValue()
            resources.getValue(R.dimen.time_picker_scale, outValue, true)
            val scaleFactor = outValue.float

            timePicker.scaleX = scaleFactor
            timePicker.scaleY = scaleFactor

            // 3. Главный макет (Вертикальный)
            val root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.parseColor("#424242"))
                gravity = Gravity.CENTER_HORIZONTAL
            }

            // 4. Заголовок
            val sharedSizePx = resources.getDimension(R.dimen.add_app_title_size)
            val titleView = TextView(this).apply {
                text = "Выберите время"
                setTextColor(Color.parseColor("#BB86FC"))
                setBackgroundColor(Color.parseColor("#333333"))
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, sharedSizePx)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(50, 10, 50, 10)
                gravity = Gravity.CENTER
            }
            root.addView(titleView, LinearLayout.LayoutParams(-1, -2))

            // 5. Контейнер для часов с ОГРОМНЫМИ отступами (чтобы scale не резал цифры)
            val containerHeight = (300 * scaleFactor).toInt()
            val pickerContainer = FrameLayout(this).apply {
                clipChildren = false
                clipToPadding = false
                addView(timePicker, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
            }
            root.addView(pickerContainer, LinearLayout.LayoutParams(-1, containerHeight))

            // 6. Панель кнопок (ОК / Отмена)
            val buttonBar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END
                setPadding(20, 10, 20, 10)
            }

            val btnSizePx = resources.getDimension(R.dimen.bottom_btn_size)
            val btnStyle = { btn: Button, txt: String ->
                btn.apply {
                    text = txt
                    setTextColor(Color.parseColor("#BB86FC"))
                    setBackgroundColor(Color.TRANSPARENT)
                    setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, btnSizePx)
                }
            }

            val btnCancel = Button(this).also { btnStyle(it, "ОТМЕНА      ") }
            val btnOk = Button(this).also { btnStyle(it, "СОХРАНИТЬ") }

            btnCancel.setOnClickListener { dialog.dismiss() }
            btnOk.setOnClickListener {
                val selectedH = if (android.os.Build.VERSION.SDK_INT >= 23) timePicker.hour else timePicker.currentHour
                val selectedM = if (android.os.Build.VERSION.SDK_INT >= 23) timePicker.minute else timePicker.currentMinute
                editText.setText(String.format("%02d:%02d", selectedH, selectedM))
                dialog.dismiss()
            }

            buttonBar.addView(btnCancel)
            buttonBar.addView(btnOk)
            root.addView(buttonBar, LinearLayout.LayoutParams(-1, -2))

            // 7. Установка макета в диалог
            dialog.setContentView(root)

            // 8. Настройка окна (чтобы не было рамок и лишних отступов)
            dialog.window?.let { window ->
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))

                // Вычисляем ширину. Высота подберется автоматически (WRAP_CONTENT)
                val windowWidth = (650 * scaleFactor).toInt()
                window.setLayout(windowWidth, WindowManager.LayoutParams.WRAP_CONTENT)

                // Фикс для планшетов: разрешаем окну быть большим
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            }

            dialog.show()
        }
    }
    private fun showCustomParamsDialog(item: AppItem, editIdx: Int = -1) {
        // 1. Загружаем размеры из ресурсов один раз
        val titleSizePx = resources.getDimension(R.dimen.add_app_title_size)
        val bodySizePx = resources.getDimension(R.dimen.add_app_body_size)
        val hintSizePx =
            resources.getDimension(R.dimen.add_app_hint_size) // Убедись, что добавил это в dimens.xml
        val btnSizePx = resources.getDimension(R.dimen.bottom_btn_size)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
            setBackgroundColor(Color.parseColor("#1E1E1E"))
        }

        // Заголовок приложения
        root.addView(TextView(this).apply {
            text = item.name
            setTextColor(Color.WHITE)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, titleSizePx)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, 20)
        })

        // Функция addLabel (теперь с адаптивным размером)
        fun addLabel(s: String, col: Int = Color.CYAN) = root.addView(TextView(this).apply {
            text = s
            setTextColor(col)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, bodySizePx)
            setPadding(0, 20, 0, 5)
        })

        val weekDays = ArrayList(item.weekDays)
        val btnDays = Button(this).apply {
            text = "Дни недели: " + if (weekDays.all { it }) "Все" else "Выбрать..."
            setTextColor(Color.BLACK)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, bodySizePx)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#03DAC5"))
            setOnClickListener {
                val names = arrayOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

                // 1. Создаем кастомный заголовок
                val customTitleView = TextView(this@MainActivity).apply {
                    text = "Дни запуска"
                    setTextColor(Color.parseColor("#BB86FC"))
                    setBackgroundColor(Color.parseColor("#424242"))
                    setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, titleSizePx)
                    typeface = Typeface.DEFAULT_BOLD
                    setPadding(50, 15, 50, 15) // Сделал отступы симметричными
                    gravity = Gravity.CENTER
                }

                // 2. Читаем масштаб
                val outValue = android.util.TypedValue()
                resources.getValue(R.dimen.checkbox_scale, outValue, true)
                val scaleFactor = outValue.float

                // 3. Создаем контейнер для списка
                val listLayout = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundColor(Color.parseColor("#1E1E1E"))
                    setPadding(60, 40, 60, 40)
                }

                // 4. Вручную создаем 7 чекбоксов
                val checkBoxes = Array(7) { i ->
                    CheckBox(this@MainActivity).apply {
                        text = names[i]
                        setTextColor(Color.WHITE)
                        setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, bodySizePx)
                        isChecked = weekDays[i]
                        scaleX = scaleFactor
                        scaleY = scaleFactor
                        pivotX = 0f
                        buttonTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#03DAC5"))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply {
                            setMargins(0, (15 * scaleFactor).toInt(), 0, (15 * scaleFactor).toInt())
                        }
                    }
                }
                checkBoxes.forEach { listLayout.addView(it) }

                val scrollView = ScrollView(this@MainActivity).apply {
                    addView(listLayout)
                }

                // --- МАГИЯ ЗДЕСЬ ---

                // 5. Создаем свою кнопку СОХРАНИТЬ, которая выглядит 1 в 1 как заголовок
                val customSaveBtn = TextView(this@MainActivity).apply {
                    text = "СОХРАНИТЬ"
                    setTextColor(Color.parseColor("#BB86FC"))
                    setBackgroundColor(Color.parseColor("#424242")) // Серый фон
                    setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, titleSizePx) // Размер как у заголовка
                    typeface = Typeface.DEFAULT_BOLD
                    setPadding(50, 10, 50, 10)
                    gravity = Gravity.CENTER
                    isClickable = true // Делаем её кликабельной
                }

                // 6. Собираем список и нашу кнопку в один общий контейнер
                val dialogContent = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL

                    // Список забирает всё свободное место (weight = 1f)
                    val scrollParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    scrollParams.weight = 1f
                    addView(scrollView, scrollParams)

                    // Наша кнопка прилипает к низу
                    addView(customSaveBtn, LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ))
                }

                // 7. Собираем окно БЕЗ системной кнопки setPositiveButton
                var daysDialog: AlertDialog? = null

                daysDialog = AlertDialog.Builder(this@MainActivity)
                    .setCustomTitle(customTitleView)
                    .setView(dialogContent)
                    // .setPositiveButton УДАЛЕН
                    .create()

                // 8. Вешаем логику сохранения на нашу новую красивую кнопку
                customSaveBtn.setOnClickListener {
                    for (i in 0..6) {
                        weekDays[i] = checkBoxes[i].isChecked
                    }
                    text = "Дни недели: " + if (weekDays.all { it }) "Все" else "Выбрано"

                    daysDialog?.dismiss() // Закрываем окно руками
                }

                daysDialog.show()
                daysDialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.parseColor("#424242")))
            }
        }
        root.addView(btnDays)

        addLabel("Интервал времени (нажмите для выбора):")
        val timeLayout = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        val inputStartTime = EditText(this).apply {
            setText(item.startTime)
            setTextColor(Color.WHITE)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, bodySizePx)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val inputEndTime = EditText(this).apply {
            setText(item.endTime)
            setTextColor(Color.WHITE)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, bodySizePx)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        setupTimePicker(inputStartTime)
        setupTimePicker(inputEndTime)

        timeLayout.addView(inputStartTime)
        timeLayout.addView(TextView(this).apply {
            text = " — "
            setTextColor(Color.WHITE)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, bodySizePx)
            gravity = Gravity.CENTER
        })
        timeLayout.addView(inputEndTime)
        root.addView(timeLayout)

        // Текст-подсказка
        root.addView(TextView(this).apply {
            text = "Пример: 07:00 — 09:00. Всегда: 00:00 — 23:59"
            setTextColor(Color.GRAY)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, hintSizePx)
        })

        val isWaitInternet = (item.action == "SPECIAL_ACTION_WAIT_INTERNET")
        val editTimeout = EditText(this).apply {
            setText(item.timeout.toString())
            inputType = InputType.TYPE_CLASS_NUMBER
            setTextColor(Color.WHITE)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, bodySizePx)
        }
        val editUri = EditText(this).apply {
            setText(item.dataUri)
            hint = "Data URI"
            setTextColor(Color.WHITE)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, bodySizePx)
        }
        val editAction = EditText(this).apply {
            setText(item.action)
            hint = "Action"
            setTextColor(Color.WHITE)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, bodySizePx)
        }
        // 1. Читаем масштаб
        val outValue = android.util.TypedValue()
        resources.getValue(R.dimen.checkbox_scale, outValue, true)
        val switchScale = outValue.float

        // 2. Создаем ТОЛЬКО сам переключатель
        val switchMin = SwitchMaterial(this).apply {
            isChecked = item.minimize
            scaleX = switchScale
            scaleY = switchScale
        }

        // 3. Создаем контейнер (ИСПРАВЛЕННЫЙ)
        val switchContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            // Высчитываем нужный отступ справа в зависимости от масштаба (примерно 20-40 пикселей)
            val rightPadding = (20 * switchScale).toInt()

            // Добавляем этот отступ третьим параметром (right):
            setPadding(0, 10, rightPadding, 10)

            // Запрещаем обрезать всё, что визуально вылезает за границы
            clipChildren = false
            clipToPadding = false

            // Добавляем адаптивный текст
            addView(TextView(this@MainActivity).apply {
                text = "Свернуть после запуска"
                setTextColor(Color.WHITE)
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, bodySizePx)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })

            // Добавляем наш ползунок
            addView(switchMin)
        }

        if (isWaitInternet) {
            addLabel("Таймаут ожидания (сек):")
            root.addView(editTimeout)
        } else {
            addLabel("URI / Ссылка (необязательно):"); root.addView(editUri)
            addLabel("Action (необязательно):"); root.addView(editAction)
            root.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, 20) })
            root.addView(switchContainer)
        }

        // 1. Создаем кастомный заголовок для окна
        // В качестве переменной можешь взять add_app_title_size или любую другую из твоих dimens.xml
        // 1. Создаем кастомный заголовок для окна
        val sharedSizePx = resources.getDimension(R.dimen.add_app_title_size)

        val customTitleView = TextView(this).apply {
            text = "Настройка параметров"
            // Фиолетовый текст заголовка
            setTextColor(Color.parseColor("#BB86FC"))
            // Серая полоска сверху
            setBackgroundColor(Color.parseColor("#424242"))
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, sharedSizePx)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(20, 10, 20, 10) // Сделал отступы чуть больше для симметрии с подвалом
            gravity = Gravity.CENTER
        }

        // --- 1. СОЗДАЕМ СВОЙ ПОДВАЛ С КНОПКАМИ ---

        // Горизонтальный контейнер для двух кнопок
        val buttonsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#424242")) // Серый фон подвала
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Кнопка ОТМЕНА (левая половина)
        val btnCancel = TextView(this).apply {
            text = "ОТМЕНА"
            setTextColor(Color.parseColor("#BB86FC"))
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, sharedSizePx)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(40, 10, 40, 10)
            gravity = Gravity.CENTER
            isClickable = true
            // Забирает 50% ширины (weight = 1f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        // Кнопка СОХРАНИТЬ (правая половина)
        val btnSave = TextView(this).apply {
            text = "СОХРАНИТЬ"
            setTextColor(Color.parseColor("#BB86FC"))
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, sharedSizePx)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(40, 10, 40, 10)
            gravity = Gravity.CENTER
            isClickable = true
            // Забирает 50% ширины (weight = 1f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        // Кладем кнопки в контейнер
        buttonsContainer.addView(btnCancel)
        buttonsContainer.addView(btnSave)

        // --- 2. СОБИРАЕМ ВЕСЬ КОНТЕНТ ВМЕСТЕ ---

        val dialogContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            // Кладем твой существующий root (настройки)
            // Даем ему weight = 1f, чтобы он занял всё пространство между заголовком и кнопками
            val rootParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            addView(root, rootParams)

            // Кладем наш кастомный подвал с кнопками
            addView(buttonsContainer)
        }

        // --- 3. СОЗДАЕМ ДИАЛОГ ---

        // Объявляем переменную заранее, чтобы можно было закрыть диалог изнутри кнопок
        var dialog: AlertDialog? = null

        dialog = AlertDialog.Builder(this)
            .setCustomTitle(customTitleView)
            .setView(dialogContent) // Отдаем диалогу нашу сборку
            // Системные кнопки полностью вырезаны!
            .create()

        // --- 4. ВЕШАЕМ ЛОГИКУ НА НАШИ КНОПКИ ---

        btnCancel.setOnClickListener {
            dialog?.dismiss() // Просто закрываем
        }

        btnSave.setOnClickListener {
            // Твоя логика сохранения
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

            dialog?.dismiss() // Закрываем окно после сохранения
        }

        // --- 5. ПОКАЗЫВАЕМ ---
        dialog.show()
        // Закрашиваем системный фон, чтобы не торчали белые углы
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.parseColor("#424242")))}}