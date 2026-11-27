import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// API key AppMetrica не хранится в git: берётся из local.properties (appmetrica.apiKey)
// или из переменной окружения APPMETRICA_API_KEY (для CI). Без ключа сборка работает, аналитика выключена.
val appMetricaApiKey: String = run {
    val props = Properties()
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { props.load(it) }
    props.getProperty("appmetrica.apiKey")?.trim().takeUnless { it.isNullOrEmpty() }
        ?: System.getenv("APPMETRICA_API_KEY")?.trim().orEmpty()
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.isFile) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "ru.timsoid.mxautorun"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        applicationId = "ru.timsoid.mxautorun"
        minSdk = 23
        targetSdk = 36
        versionCode = 11
        versionName = "1.9"

        buildConfigField("String", "APPMETRICA_API_KEY", "\"$appMetricaApiKey\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            keystoreProperties.getProperty("storeFile")?.takeIf { it.isNotBlank() }?.let {
                storeFile = rootProject.file(it)
            }
            storePassword = keystoreProperties.getProperty("storePassword")
            keyAlias = keystoreProperties.getProperty("keyAlias")
            keyPassword = keystoreProperties.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            if (keystorePropertiesFile.isFile) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    implementation("io.appmetrica.analytics:analytics:8.0.0")

}