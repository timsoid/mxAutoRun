package ru.timsoid.mxautorun

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class RunScenarioActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. Создаем интент для сервиса
        val serviceIntent = Intent(this, AutorunService::class.java)

        // 2. ДАЕМ ПРАВИЛЬНУЮ КОМАНДУ, которую ждет сервис!
        serviceIntent.action = "ACTION_AUTOLAUNCH"

        // 3. Запускаем сервис
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }

        // 4. Уведомляем водителя
        Toast.makeText(this, "Запуск mxAutoRun...", Toast.LENGTH_SHORT).show()

        // 5. Закрываем окно ярлыка
        finish()
    }
}