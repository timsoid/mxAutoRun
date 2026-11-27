package ru.timsoid.mxautorun

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import java.util.Calendar
import android.view.KeyEvent

class AutorunService : Service() {

    companion object {
        var isRunning = false
    }

    private val CHANNEL_ID = "autorun_service_channel"
    private lateinit var bgThread: HandlerThread
    private lateinit var bgHandler: Handler

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(1338, createNotification())

        bgThread = HandlerThread("AutorunWorker")
        bgThread.start()
        bgHandler = Handler(bgThread.looper)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "ACTION_AUTOLAUNCH") {
            if (isRunning) {
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(applicationContext, "⚠️ Автозапуск уже выполняется, подождите...", Toast.LENGTH_SHORT).show()
                }
            } else {
                isRunning = true
                startAutoLaunchSequence()
            }
        }
        return START_NOT_STICKY
    }

    private fun startAutoLaunchSequence() {
        val prefs = getSharedPreferences("OverlayPrefs", Context.MODE_PRIVATE)
        val jsonString = prefs.getString("autoStartList", "[]") ?: "[]"
        val delaySec = prefs.getInt("launchDelay", 5)

        bgHandler.post {
            try {
                val jsonArray = JSONArray(jsonString)
                val totalApps = jsonArray.length()

                for (i in 0 until totalApps) {
                    val obj = jsonArray.getJSONObject(i)
                    val pkg = obj.optString("pkg", "")
                    val action = obj.optString("action", "")
                    val dataUri = obj.optString("data", "")
                    val timeout = obj.optInt("timeout", 60)
                    val minimize = obj.optBoolean("minimize", false)

                    // Читаем время и дни недели
                    val startTime = obj.optString("startTime", "00:00")
                    val endTime = obj.optString("endTime", "23:59")
                    val weekDays = obj.optJSONArray("weekDays")

                    val stepInfo = "Шаг ${i + 1} из $totalApps"

                    // ПРОВЕРКА ВРЕМЕНИ И ДНЕЙ НЕДЕЛИ
                    if (!isCurrentDayMatching(weekDays) || !isCurrentTimeInRange(startTime, endTime)) {
                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(applicationContext, "⏭️ $stepInfo: Пропуск (не подходит день/время)", Toast.LENGTH_SHORT).show()
                        }
                        // Пропускаем это приложение и идем к следующему
                        continue
                    }

                    // --- НАЧАЛО ИЗМЕНЕНИЙ: ОБРАБОТКА СПЕЦ. КОМАНД ---
                    if (action == "SPECIAL_ACTION_WAIT_INTERNET") {
                        waitForNetwork(timeout, stepInfo)
                    }
                    else if (action == "SPECIAL_ACTION_RESUME_MUSIC") {
                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(applicationContext, "🎵 $stepInfo: Пробуждение Я.Музыки...", Toast.LENGTH_SHORT).show()
                        }

                        try {
                            // 1. БУДИМ ПРИЛОЖЕНИЕ (выводим из сна после перезагрузки)
                            val launchIntent = packageManager.getLaunchIntentForPackage("ru.yandex.music")
                            if (launchIntent != null) {
                                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                startActivity(launchIntent)
                            }

                            // 2. ДАЕМ ВРЕМЯ НА ЗАГРУЗКУ (4 секунды, чтобы плеер успел вспомнить трек)
                            Thread.sleep(4000)

                            // 3. ИМИТИРУЕМ НАЖАТИЕ КНОПКИ PLAY
                            val downIntent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                                setPackage("ru.yandex.music")
                                putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY))
                                addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                            }
                            sendOrderedBroadcast(downIntent, null)

                            val upIntent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                                setPackage("ru.yandex.music")
                                putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY))
                                addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                            }
                            sendOrderedBroadcast(upIntent, null)

                            Log.d("AutorunService", "Музыка запущена после пробуждения")

                            // 4. СВОРАЧИВАЕМ ПРИЛОЖЕНИЕ (если в настройках стоит галочка "Свернуть")
                            if (minimize) {
                                Thread.sleep(1500) // Ждем еще чуть-чуть, чтобы музыка точно заиграла
                                performGoHome()
                            }
                        } catch (e: Exception) {
                            Log.e("AutorunService", "Ошибка запуска музыки: ${e.message}")
                        }
                    }
                    // --- КОНЕЦ ИЗМЕНЕНИЙ ---
                    else if (action == "SPECIAL_ACTION_GENERIC_PLAY") {
                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(applicationContext, "▶️ $stepInfo: Универсальный Play...", Toast.LENGTH_SHORT).show()
                        }

                        try {
                            // Получаем доступ к системному управлению звуком
                            val audioManager = getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager

                            // Создаем события нажатия и отпускания кнопки MEDIA_PLAY
                            val eventDown = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY)
                            val eventUp = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY)

                            // Отправляем события в систему (полетит в активный плеер)
                            audioManager.dispatchMediaKeyEvent(eventDown)
                            audioManager.dispatchMediaKeyEvent(eventUp)

                            Log.d("AutorunService", "Отправлена универсальная команда Play")

                            if (minimize) {
                                Thread.sleep(1500)
                                performGoHome()
                            }
                        } catch (e: Exception) {
                            Log.e("AutorunService", "Ошибка универсального Play: ${e.message}")
                        }
                    }
                    else {
                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(applicationContext, "🚀 $stepInfo: Запуск...", Toast.LENGTH_SHORT).show()
                        }

                        launchAppOrIntent(pkg, dataUri, action)

                        if (minimize) {
                            Thread.sleep(5000)
                            performGoHome()
                        }
                    }

                    if (i < totalApps - 1) {
                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(applicationContext, "⏳ $stepInfo завершен. Пауза $delaySec сек...", Toast.LENGTH_SHORT).show()
                        }
                        Thread.sleep(delaySec * 1000L)
                    }
                }
            } catch (e: Exception) {
                Log.e("AutorunService", "Ошибка выполнения очереди: ${e.message}")
            } finally {
                isRunning = false
                stopSelf()
            }
        }
    }

    private fun isCurrentDayMatching(daysJson: JSONArray?): Boolean {
        if (daysJson == null || daysJson.length() != 7) return true // Если данных нет, разрешаем запуск

        val calendar = Calendar.getInstance()
        // Calendar возвращает дни: Воскресенье = 1, Понедельник = 2 ... Суббота = 7
        val today = calendar.get(Calendar.DAY_OF_WEEK)

        // В нашем JSON дни идут: Пн=0, Вт=1 ... Вс=6. Переводим формат Android в наш формат:
        val mappedIndex = if (today == Calendar.SUNDAY) 6 else today - 2

        return try {
            daysJson.getBoolean(mappedIndex)
        } catch (e: Exception) {
            true
        }
    }

    private fun isCurrentTimeInRange(startTime: String, endTime: String): Boolean {
        if (startTime == "00:00" && endTime == "23:59") return true

        val calendar = Calendar.getInstance()
        val currentHour = calendar.get(Calendar.HOUR_OF_DAY)
        val currentMinute = calendar.get(Calendar.MINUTE)
        val currentTotalMinutes = currentHour * 60 + currentMinute

        val startParts = startTime.split(":")
        val endParts = endTime.split(":")

        if (startParts.size != 2 || endParts.size != 2) return true

        val startTotalMinutes = (startParts[0].toIntOrNull() ?: 0) * 60 + (startParts[1].toIntOrNull() ?: 0)
        val endTotalMinutes = (endParts[0].toIntOrNull() ?: 0) * 60 + (endParts[1].toIntOrNull() ?: 0)

        return if (startTotalMinutes <= endTotalMinutes) {
            // Обычный интервал (например, 09:00 - 18:00)
            currentTotalMinutes in startTotalMinutes..endTotalMinutes
        } else {
            // Интервал через полночь (например, 22:00 - 06:00)
            currentTotalMinutes >= startTotalMinutes || currentTotalMinutes <= endTotalMinutes
        }
    }

    // ------------------------------

    private fun launchAppOrIntent(pkg: String, dataUri: String, action: String) {
        try {
            var intent: Intent? = null
            if (dataUri.isNotEmpty()) {
                intent = Intent(Intent.ACTION_VIEW, Uri.parse(dataUri))
                if (pkg.isNotEmpty()) intent.`package` = pkg
            } else if (action.isNotEmpty()) {
                intent = Intent(action)
                if (pkg.isNotEmpty()) intent.`package` = pkg
            } else {
                intent = packageManager.getLaunchIntentForPackage(pkg)
            }

            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                startActivity(intent)
            }
        } catch (e: Exception) {
            Log.e("AutorunService", "Ошибка запуска: ${e.message}")
        }
    }

    private fun performGoHome() {
        Handler(Looper.getMainLooper()).post {
            try {
                val homeIntent = Intent(Intent.ACTION_MAIN)
                homeIntent.addCategory(Intent.CATEGORY_HOME)
                homeIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                startActivity(homeIntent)
            } catch (e: Exception) {
                Log.e("AutorunService", "Ошибка при сворачивании: ${e.message}")
            }
        }
    }

    private fun waitForNetwork(timeoutSec: Int, stepInfo: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(applicationContext, "⏳ $stepInfo: Ожидание сети ($timeoutSec сек)...", Toast.LENGTH_LONG).show()
        }

        val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        var waited = 0
        while (waited < timeoutSec) {
            val network = connectivityManager.activeNetwork
            val caps = connectivityManager.getNetworkCapabilities(network)
            if (caps != null && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))) {

                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(applicationContext, "🌐 Сеть есть, продолжаем", Toast.LENGTH_SHORT).show()
                }
                return
            }
            Thread.sleep(1000)
            waited++
        }

        Handler(Looper.getMainLooper()).post {
            Toast.makeText(applicationContext, "⚠️ Время вышло, сети нет. Идем дальше", Toast.LENGTH_SHORT).show()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "mxAutorun Service", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("mxAutorun")
            .setContentText("Выполнение автозапуска...")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        bgThread.quit()
    }
}