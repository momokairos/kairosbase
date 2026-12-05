plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.kairos.base"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.kairos.base"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "0.3.0"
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

    composeOptions {
        // Kotlin 1.9.24 berpasangan dengan Compose Compiler 1.5.14
        // (versi 1.9.24 untuk compiler TIDAK ADA — itu nomor versi Kotlin).
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    // Ikon-ikon extended (Chat, Mail, AttachFile, Group, PhotoCamera, Logout, Task, ...)
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    // kotlinx-serialization 1.6.3 = versi terakhir yang cocok dengan Kotlin 1.9.24
    // (1.7.x butuh Kotlin 2.0+).
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    // Firebase (v0.3.0) — papan pesan + berkas + auth tersinkron antar perangkat.
    // Butuh google-services.json di app/ (di-.gitignore; di CI dipulihkan dari
    // secret GOOGLE_SERVICES_JSON_B64). Tanpa file itu, build gagal — sengaja,
    // supaya tidak ada build yang jalan tanpa konfigurasi Firebase.
    implementation(platform("com.google.firebase:firebase-bom:33.2.0"))
    implementation("com.google.firebase:firebase-database-ktx")
    implementation("com.google.firebase:firebase-storage-ktx")
    implementation("com.google.firebase:firebase-auth-ktx")
    // .await() untuk Task Firebase (dipakai FirebaseMessageBoard/AuthManager).
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
}
