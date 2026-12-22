plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.tua.aqui"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.tua.aqui"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "1.4.1"
    }

    // Llave fija: cada versión nueva se instala encima de la anterior sin perder los puntos.
    signingConfigs {
        create("pablo") {
            storeFile = file("aqui.keystore")
            storePassword = "aquipablo2026"
            keyAlias = "aqui"
            keyPassword = "aquipablo2026"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("pablo")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("pablo")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")

    // Mapa (OpenStreetMap vía OpenFreeMap) y ubicación
    implementation("org.maplibre.gl:android-sdk:11.7.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
}
