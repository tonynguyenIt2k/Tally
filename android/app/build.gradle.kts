import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val versionProps = Properties().apply {
    val file = rootProject.file("version.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

val computedVersionName: String = System.getenv("APP_VERSION_NAME")
    ?: "${versionProps.getProperty("VERSION_MAJOR", "1")}.${versionProps.getProperty("VERSION_MINOR", "0")}.${versionProps.getProperty("VERSION_PATCH", "0")}"
val computedVersionCode: Int = System.getenv("APP_VERSION_CODE")?.toIntOrNull()
    ?: versionProps.getProperty("VERSION_CODE", "1").toInt()

android {
    namespace = "com.monii.moneycalendar"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.tally.moneycalendar"
        minSdk = 26
        targetSdk = 35
        versionCode = computedVersionCode
        versionName = computedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "API_BASE_URL", "\"https://api.monii.app/v1/\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"ai-studio-applet-webapp-4d6fa\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"1:919947213366:android:0b895928712cbc9f317697\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"AIzaSyDj8IVAi9YSGIRrOlqqzu96VHjhK1Sz9hQ\"")
        buildConfigField("String", "FIREBASE_STORAGE_BUCKET", "\"ai-studio-applet-webapp-4d6fa.firebasestorage.app\"")
        buildConfigField("String", "FIREBASE_SENDER_ID", "\"919947213366\"")
        buildConfigField("String", "FIREBASE_DATABASE_ID", "\"ai-studio-moniimoneycalend-298d69e6-aa81-48b4-a8fe-72d671a95737\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"919947213366-tff9ahr5n7jksbaioggku3qbnfp0p8ob.apps.googleusercontent.com\"")
        val githubRepo = (System.getenv("GITHUB_REPO") ?: "").trim().replace("\"", "")
        buildConfigField("String", "GITHUB_REPO", "\"$githubRepo\"")
    }

    signingConfigs {
        val keystorePath = System.getenv("KEYSTORE_PATH")
        if (!keystorePath.isNullOrBlank() && file(keystorePath).exists()) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            signingConfigs.findByName("release")?.let { signingConfig = it }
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
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

hilt {
    enableAggregatingTask = false
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.navigation.compose)

    // Dependency Injection — Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // Offline Database — Room
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // Networking — Retrofit + OkHttp
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging)

    // Coroutines & Images
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.coil.compose)

    // Firebase Auth & Cloud Firestore + Google Credential Manager
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)

    // In-app Locket-style Square Camera — CameraX
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    // Expose ListenableFuture directly on compile classpath (CameraX + Firebase Firestore share Guava)
    implementation(libs.guava.android)

    // Interactive Spending Bubble Map (OpenStreetMap — no API key required)
    implementation(libs.osmdroid.android)

    // Offline QR Gift Code Generation & Scanning (CameraX + Gallery)
    implementation(libs.zxing.core)

    // Unit Testing — JUnit4 + MockK + Coroutines Test + Turbine
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
