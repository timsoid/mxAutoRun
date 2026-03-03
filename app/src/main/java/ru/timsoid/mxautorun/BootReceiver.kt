package ru.timsoid.mxautorun

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        Log.d("BootReceiver", "Сигнал получен: $action")

        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON") {

            // Проверяем ту самую галочку из настроек
            val prefs = context.getSharedPreferences("OverlayPrefs", Context.MODE_PRIVATE)
            val isAutoStartEnabled = prefs.getBoolean("autoStart", false)

            Log.d("BootReceiver", "Настройка автозапуска: $isAutoStartEnabled")

            if (isAutoStartEnabled) {
                val serviceIntent = Intent(context, AutorunService::class.java)
                serviceIntent.action = "ACTION_AUTOLAUNCH"

                try {
                    // Начиная с Android 8 (Oreo) фоновые сервисы нужно запускать как Foreground
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(serviceIntent)
                    } else {
                        context.startService(serviceIntent)
                    }
                    Log.d("BootReceiver", "Сервис автозапуска успешно стартовал")
                } catch (e: Exception) {
                    Log.e("BootReceiver", "Ошибка запуска сервиса: ${e.message}")
                }
            }
        }
    }
}