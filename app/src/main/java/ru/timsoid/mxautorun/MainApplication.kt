package ru.timsoid.mxautorun

import android.app.Application
import io.appmetrica.analytics.AppMetrica
import io.appmetrica.analytics.AppMetricaConfig

class MainApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // Твой API_KEY, который мы видели в логах
        val API_KEY = "4c496899-3b54-4df1-b63c-159f85f2ad13"

        // Создаем конфигурацию
        val config = AppMetricaConfig.newConfigBuilder(API_KEY)
            .withLogs() // Полезно оставить, пока мы отлаживаем
            .build()

        // Активируем SDK
        AppMetrica.activate(this, config)
    }
}