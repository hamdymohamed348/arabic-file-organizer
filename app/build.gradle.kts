plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.hamdy.fileorganizer"
    compileSdk = 34

    defaultConfig {
        // Same applicationId as the old app: v2 installs over it.
        applicationId = "com.hamdy.fileorganizer"
        minSdk = 26
        targetSdk = 34
        // Old app's last versionCode was 7 (v0.4.2); v2 must be higher.
        versionCode = 8
        versionName = "1.0"

        // Tesseract native libs: ship the two phone ABIs only (keeps the APK lean).
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.5")
    implementation("androidx.documentfile:documentfile:1.0.1")

    // PDF text-layer extraction (on-device) — same library as the old app.
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")

    // Arabic OCR fallback (on-device, Tesseract 5 via Tesseract4Android).
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
