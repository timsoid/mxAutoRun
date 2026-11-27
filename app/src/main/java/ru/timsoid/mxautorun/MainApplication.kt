package ru.timsoid.mxautorun

import android.app.Application
import io.appmetrica.analytics.AppMetrica
import io.appmetrica.analytics.AppMetricaConfig

class MainApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // API key приходит из BuildConfig (local.properties / env), не хранится в git
        val API_KEY = BuildConfig.APPMETRICA_API_KEY

        // Создаем конфигурацию
        val config = AppMetricaConfig.newConfigBuilder(API_KEY)
            .withLogs() // Полезно оставить, пока мы отлаживаем
            .build()

        // Активируем SDK
        AppMetrica.activate(this, config)
    }
}