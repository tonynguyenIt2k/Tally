export interface AndroidSourceFile {
  path: string;
  layer: 'Gradle' | 'Domain' | 'Data' | 'DI' | 'Presentation' | 'Tests' | 'CI/CD';
  language: 'kotlin' | 'toml' | 'xml' | 'markdown' | 'yaml' | 'bash' | 'properties';
  summary: string;
  content: string;
}

export const ANDROID_CORE_FILES: AndroidSourceFile[] = [
  {
    path: 'gradle/libs.versions.toml',
    layer: 'Gradle',
    language: 'toml',
    summary: 'Version Catalog managing Kotlin, Compose BOM, Hilt, Room, Retrofit, Coroutines, and MockK.',
    content: `[versions]
agp = "8.7.2"
kotlin = "2.0.21"
ksp = "2.0.21-1.0.27"
coreKtx = "1.15.0"
lifecycle = "2.8.7"
activityCompose = "1.9.3"
composeBom = "2024.11.00"
navigationCompose = "2.8.4"
hilt = "2.52"
hiltNavCompose = "1.2.0"
room = "2.6.1"
retrofit = "2.11.0"
okhttp = "4.12.0"
kotlinxSerialization = "1.7.3"
coroutines = "1.9.0"
coil = "2.7.0"
junit = "4.13.2"
mockk = "1.13.13"
turbine = "1.2.0"

[libraries]
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
androidx-lifecycle-runtime-compose = { group = "androidx.lifecycle", name = "lifecycle-runtime-compose", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-compose = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-compose", version.ref = "lifecycle" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }

androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-compose-ui-graphics = { group = "androidx.compose.ui", name = "ui-graphics" }
androidx-compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-compose-material-icons = { group = "androidx.compose.material", name = "material-icons-extended" }
androidx-navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "navigationCompose" }

hilt-android = { group = "com.google.dagger", name = "hilt-android", version.ref = "hilt" }
hilt-compiler = { group = "com.google.dagger", name = "hilt-compiler", version.ref = "hilt" }
hilt-navigation-compose = { group = "androidx.hilt", name = "hilt-navigation-compose", version.ref = "hiltNavCompose" }

room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }

retrofit-core = { group = "com.squareup.retrofit2", name = "retrofit", version.ref = "retrofit" }
retrofit-converter-gson = { group = "com.squareup.retrofit2", name = "converter-gson", version.ref = "retrofit" }
okhttp-logging = { group = "com.squareup.okhttp3", name = "logging-interceptor", version.ref = "okhttp" }

kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "coroutines" }
kotlinx-coroutines-test = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-test", version.ref = "coroutines" }
coil-compose = { group = "io.coil-kt", name = "coil-compose", version.ref = "coil" }

junit = { group = "junit", name = "junit", version.ref = "junit" }
mockk = { group = "io.mockk", name = "mockk", version.ref = "mockk" }
turbine = { group = "app.cash.turbine", name = "turbine", version.ref = "turbine" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
hilt = { id = "com.google.dagger.hilt.android", version.ref = "hilt" }
`,
  },
  {
    path: 'settings.gradle.kts',
    layer: 'Gradle',
    language: 'kotlin',
    summary: 'Root Gradle settings registering Google and Maven Central repositories.',
    content: `pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "TallyMoneyCalendar"
include(":app")
`,
  },
  {
    path: 'build.gradle.kts',
    layer: 'Gradle',
    language: 'kotlin',
    summary: 'Top-level Gradle build script declaring Android, Kotlin, Compose, KSP, and Hilt plugins.',
    content: `plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}
`,
  },
  {
    path: 'app/build.gradle.kts',
    layer: 'Gradle',
    language: 'kotlin',
    summary: 'App module Gradle config with dynamic version.properties, optional release signing, Compose, Hilt, Room, Retrofit, and MockK.',
    content: `import java.util.Properties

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
    ?: "\${versionProps.getProperty("VERSION_MAJOR", "1")}.\${versionProps.getProperty("VERSION_MINOR", "0")}.\${versionProps.getProperty("VERSION_PATCH", "0")}"
val computedVersionCode: Int = System.getenv("APP_VERSION_CODE")?.toIntOrNull()
    ?: versionProps.getProperty("VERSION_CODE", "1").toInt()

android {
    namespace = "com.monii.moneycalendar"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.monii.moneycalendar"
        minSdk = 26
        targetSdk = 35
        versionCode = computedVersionCode
        versionName = computedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "API_BASE_URL", "\\"https://api.monii.app/v1/\\"")
    }

    signingConfigs {
        val keystorePath = System.getenv("KEYSTORE_PATH")
        if (!keystorePath.isNullOrBlank() && file(keystorePath).exists()) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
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
    implementation(libs.coil.compose)

    // Unit Testing — JUnit4 + MockK + Coroutines Test + Turbine
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
`,
  },
  {
    path: 'app/src/main/AndroidManifest.xml',
    layer: 'Gradle',
    language: 'xml',
    summary: 'Declares internet, camera, and audio permissions for Retrofit sync, receipts, and voice logging.',
    content: `<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.RECORD_AUDIO" />
    <uses-permission android:name="android.permission.CAMERA" />

    <application
        android:name=".MoniiApp"
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:roundIcon="@mipmap/ic_launcher"
        android:label="Tally"
        android:supportsRtl="true"
        android:theme="@android:style/Theme.Material.Light.NoActionBar">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
`,
  },
  {
    path: 'app/src/main/res/drawable/ic_launcher_background.xml',
    layer: 'Presentation',
    language: 'xml',
    summary: 'Deep forest green Adaptive Icon background matching the Tally app logo.',
    content: `<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#234031"
        android:pathData="M0,0h108v108h-108z" />
</vector>
`,
  },
  {
    path: 'app/src/main/res/drawable/ic_launcher_foreground.xml',
    layer: 'Presentation',
    language: 'xml',
    summary: 'Vector Adaptive Icon foreground depicting the Tally calendar frame, rising sage bars, and diagonal gold slash.',
    content: `<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="64"
    android:viewportHeight="64">
    <group
        android:scaleX="0.76"
        android:scaleY="0.76"
        android:translateX="7.68"
        android:translateY="7.68">
        <!-- Calendar binding pegs -->
        <path
            android:fillColor="#DCEBD9"
            android:pathData="M23.25,13h0a2.25,2.25 0 0,1 2.25,2.25v4.5a2.25,2.25 0 0,1 -2.25,2.25h0a2.25,2.25 0 0,1 -2.25,-2.25v-4.5a2.25,2.25 0 0,1 2.25,-2.25z" />
        <path
            android:fillColor="#DCEBD9"
            android:pathData="M40.75,13h0a2.25,2.25 0 0,1 2.25,2.25v4.5a2.25,2.25 0 0,1 -2.25,2.25h0a2.25,2.25 0 0,1 -2.25,-2.25v-4.5a2.25,2.25 0 0,1 2.25,-2.25z" />
        <!-- Calendar outline -->
        <path
            android:fillColor="#1CFFFFFF"
            android:strokeColor="#F4F9F5"
            android:strokeWidth="3.2"
            android:pathData="M23,18h18a9,9 0 0,1 9,9v14a9,9 0 0,1 -9,9h-18a9,9 0 0,1 -9,-9v-14a9,9 0 0,1 9,-9z" />
        <!-- Tally vertical bars -->
        <path
            android:fillColor="#DCEBD9"
            android:pathData="M23.9,30h0a1.9,1.9 0 0,1 1.9,1.9v8.2a1.9,1.9 0 0,1 -1.9,1.9h0a1.9,1.9 0 0,1 -1.9,-1.9v-8.2a1.9,1.9 0 0,1 1.9,-1.9z" />
        <path
            android:fillColor="#8ED19C"
            android:pathData="M31.4,27h0a1.9,1.9 0 0,1 1.9,1.9v11.2a1.9,1.9 0 0,1 -1.9,1.9h0a1.9,1.9 0 0,1 -1.9,-1.9v-11.2a1.9,1.9 0 0,1 1.9,-1.9z" />
        <path
            android:fillColor="#8ED19C"
            android:pathData="M38.9,25h0a1.9,1.9 0 0,1 1.9,1.9v13.2a1.9,1.9 0 0,1 -1.9,1.9h0a1.9,1.9 0 0,1 -1.9,-1.9v-13.2a1.9,1.9 0 0,1 1.9,-1.9z" />
        <!-- Gold tally slash -->
        <path
            android:strokeColor="#F6D16C"
            android:strokeWidth="3"
            android:strokeLineCap="round"
            android:pathData="M19.5,39.5 L44.5,29" />
    </group>
</vector>
`,
  },
  {
    path: 'app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml',
    layer: 'Presentation',
    language: 'xml',
    summary: 'Adaptive Launcher Icon binding Tally foreground and background drawables.',
    content: `<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/MoniiApp.kt',
    layer: 'DI',
    language: 'kotlin',
    summary: 'Hilt Application entry point initializing the dependency graph.',
    content: `package com.monii.moneycalendar

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MoniiApp : Application()
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/MainActivity.kt',
    layer: 'Presentation',
    language: 'kotlin',
    summary: 'Single-Activity host enabling edge-to-edge Material 3 theme and Navigation Compose.',
    content: `package com.monii.moneycalendar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.monii.moneycalendar.presentation.navigation.MoniiNavGraph
import com.monii.moneycalendar.presentation.theme.MoniiTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var isDarkTheme by rememberSaveable { mutableStateOf(false) }
            MoniiTheme(darkTheme = isDarkTheme) {
                MoniiNavGraph(
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = { isDarkTheme = !isDarkTheme }
                )
            }
        }
    }
}
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/domain/model/Models.kt',
    layer: 'Domain',
    language: 'kotlin',
    summary: 'Pure Kotlin domain entities decoupled from Room, Retrofit, and Android frameworks.',
    content: `package com.monii.moneycalendar.domain.model

import java.time.LocalDate
import java.time.YearMonth

enum class TransactionType {
    EXPENSE,
    INCOME
}

enum class TransactionCategory(val labelVi: String) {
    FOOD("Ăn uống"),
    DRINK("Cà phê & Nước"),
    TRANSPORT("Di chuyển"),
    SHOPPING("Mua sắm"),
    HOUSING("Nhà cửa & Hóa đơn"),
    ENTERTAINMENT("Giải trí"),
    HEALTH("Sức khỏe"),
    SALARY("Lương"),
    BONUS("Thưởng & Phụ cấp"),
    OTHER("Khác")
}

data class Transaction(
    val id: String,
    val title: String,
    val amountVnd: Long,
    val type: TransactionType,
    val category: TransactionCategory,
    val date: LocalDate,
    val note: String? = null,
    val photoUri: String? = null,
    val isBillPayment: Boolean = false,
    val isSynced: Boolean = false
)

data class Bill(
    val id: String,
    val title: String,
    val amountVnd: Long,
    val dueDate: LocalDate,
    val category: TransactionCategory,
    val recurringMonthly: Boolean,
    val isPaid: Boolean,
    val note: String? = null
)

data class DaySpendingSummary(
    val date: LocalDate,
    val expenseVnd: Long,
    val incomeVnd: Long,
    val photoUri: String? = null,
    val hasBill: Boolean = false
)

data class MonthlySummary(
    val month: YearMonth,
    val totalIncomeVnd: Long,
    val totalExpenseVnd: Long,
    val availableBalanceVnd: Long,
    val monthlyLimitVnd: Long,
    val budgetUsagePercent: Int,
    val photoCount: Int,
    val dailyMap: Map<LocalDate, DaySpendingSummary>
)

data class BudgetSettings(
    val userName: String = "Minh Anh",
    val monthlyLimitVnd: Long = 20_000_000L,
    val lowThresholdVnd: Long = 100_000L,
    val highThresholdVnd: Long = 500_000L
)
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/domain/repository/Repositories.kt',
    layer: 'Domain',
    language: 'kotlin',
    summary: 'Repository interfaces enforcing Dependency Inversion (SOLID DIP) and Interface Segregation (ISP).',
    content: `package com.monii.moneycalendar.domain.repository

import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.BudgetSettings
import com.monii.moneycalendar.domain.model.Transaction
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth

interface TransactionRepository {
    fun observeByMonth(month: YearMonth): Flow<List<Transaction>>
    suspend fun addTransaction(transaction: Transaction)
    suspend fun deleteTransaction(id: String)
    suspend fun syncPendingTransactions(): Result<Int>
}

interface BillRepository {
    fun observeBills(): Flow<List<Bill>>
    suspend fun addBill(bill: Bill)
    suspend fun toggleBillPaid(billId: String)
    suspend fun deleteBill(billId: String)
}

interface SettingsRepository {
    fun observeSettings(): Flow<BudgetSettings>
    suspend fun updateSettings(settings: BudgetSettings)
}
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/domain/usecase/GetMonthlySummaryUseCase.kt',
    layer: 'Domain',
    language: 'kotlin',
    summary: 'Single-responsibility use case computing monthly cashflow, budget usage %, and per-day heatmap data.',
    content: `package com.monii.moneycalendar.domain.usecase

import com.monii.moneycalendar.domain.model.DaySpendingSummary
import com.monii.moneycalendar.domain.model.MonthlySummary
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.domain.repository.BillRepository
import com.monii.moneycalendar.domain.repository.SettingsRepository
import com.monii.moneycalendar.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * SRP: Encapsulates monthly aggregation rules independently from ViewModel & UI.
 * DIP: Depends solely on domain repository interfaces injected via Hilt.
 */
class GetMonthlySummaryUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val billRepository: BillRepository,
    private val settingsRepository: SettingsRepository
) {
    operator fun invoke(month: YearMonth): Flow<MonthlySummary> {
        return combine(
            transactionRepository.observeByMonth(month),
            billRepository.observeBills(),
            settingsRepository.observeSettings()
        ) { transactions, bills, settings ->
            val totalIncome = transactions
                .filter { it.type == TransactionType.INCOME }
                .sumOf { it.amountVnd }

            val totalExpense = transactions
                .filter { it.type == TransactionType.EXPENSE }
                .sumOf { it.amountVnd }

            val usagePercent = if (settings.monthlyLimitVnd > 0) {
                ((totalExpense.toDouble() / settings.monthlyLimitVnd) * 100.0).roundToInt()
            } else {
                0
            }

            val dayMap = mutableMapOf<LocalDate, DaySpendingSummary>()
            transactions.forEach { tx ->
                val current = dayMap[tx.date] ?: DaySpendingSummary(
                    date = tx.date,
                    expenseVnd = 0L,
                    incomeVnd = 0L
                )
                dayMap[tx.date] = current.copy(
                    expenseVnd = current.expenseVnd + if (tx.type == TransactionType.EXPENSE) tx.amountVnd else 0L,
                    incomeVnd = current.incomeVnd + if (tx.type == TransactionType.INCOME) tx.amountVnd else 0L,
                    photoUri = current.photoUri ?: tx.photoUri,
                    hasBill = current.hasBill || tx.isBillPayment
                )
            }

            bills
                .filter { YearMonth.from(it.dueDate) == month }
                .forEach { bill ->
                    val current = dayMap[bill.dueDate] ?: DaySpendingSummary(
                        date = bill.dueDate,
                        expenseVnd = 0L,
                        incomeVnd = 0L
                    )
                    dayMap[bill.dueDate] = current.copy(hasBill = true)
                }

            MonthlySummary(
                month = month,
                totalIncomeVnd = totalIncome,
                totalExpenseVnd = totalExpense,
                availableBalanceVnd = totalIncome - totalExpense,
                monthlyLimitVnd = settings.monthlyLimitVnd,
                budgetUsagePercent = usagePercent,
                photoCount = transactions.count { !it.photoUri.isNullOrBlank() },
                dailyMap = dayMap
            )
        }
    }
}
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/domain/usecase/TransactionUseCases.kt',
    layer: 'Domain',
    language: 'kotlin',
    summary: 'Focused domain use cases for adding, deleting, syncing transactions, and managing bills.',
    content: `package com.monii.moneycalendar.domain.usecase

import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.repository.BillRepository
import com.monii.moneycalendar.domain.repository.TransactionRepository
import javax.inject.Inject

class AddTransactionUseCase @Inject constructor(
    private val repository: TransactionRepository
) {
    suspend operator fun invoke(transaction: Transaction) {
        require(transaction.amountVnd > 0) { "Amount must be greater than zero" }
        require(transaction.title.isNotBlank()) { "Title cannot be empty" }
        repository.addTransaction(transaction)
    }
}

class DeleteTransactionUseCase @Inject constructor(
    private val repository: TransactionRepository
) {
    suspend operator fun invoke(id: String) = repository.deleteTransaction(id)
}

class SyncTransactionsUseCase @Inject constructor(
    private val repository: TransactionRepository
) {
    suspend operator fun invoke(): Result<Int> = repository.syncPendingTransactions()
}

class ToggleBillPaidUseCase @Inject constructor(
    private val billRepository: BillRepository
) {
    suspend operator fun invoke(billId: String) = billRepository.toggleBillPaid(billId)
}

class AddBillUseCase @Inject constructor(
    private val billRepository: BillRepository
) {
    suspend operator fun invoke(bill: Bill) {
        require(bill.amountVnd > 0) { "Bill amount must be positive" }
        billRepository.addBill(bill)
    }
}
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/data/local/Entities.kt',
    layer: 'Data',
    language: 'kotlin',
    summary: 'Room database entities for offline persistence of transactions and recurring bills.',
    content: `package com.monii.moneycalendar.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val amountVnd: Long,
    val type: String,
    val category: String,
    val dateIso: String,
    val note: String?,
    val photoUri: String?,
    val isBillPayment: Boolean,
    val isSynced: Boolean
)

@Entity(tableName = "bills")
data class BillEntity(
    @PrimaryKey val id: String,
    val title: String,
    val amountVnd: Long,
    val dueDateIso: String,
    val category: String,
    val recurringMonthly: Boolean,
    val isPaid: Boolean,
    val note: String?
)
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/data/local/Daos.kt',
    layer: 'Data',
    language: 'kotlin',
    summary: 'Room DAOs exposing reactive Flow queries and suspend write operations.',
    content: `package com.monii.moneycalendar.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE dateIso LIKE :monthPrefix || '%' ORDER BY dateIso DESC")
    fun observeByMonth(monthPrefix: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE isSynced = 0")
    suspend fun getPendingSync(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<TransactionEntity>)

    @Query("UPDATE transactions SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface BillDao {
    @Query("SELECT * FROM bills ORDER BY isPaid ASC, dueDateIso ASC")
    fun observeAll(): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): BillEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BillEntity)

    @Query("DELETE FROM bills WHERE id = :id")
    suspend fun deleteById(id: String)
}
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/data/local/MoniiDatabase.kt',
    layer: 'Data',
    language: 'kotlin',
    summary: 'RoomDatabase definition providing TransactionDao and BillDao.',
    content: `package com.monii.moneycalendar.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [TransactionEntity::class, BillEntity::class],
    version = 1,
    exportSchema = false
)
abstract class MoniiDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun billDao(): BillDao
}
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/data/remote/MoniiApiService.kt',
    layer: 'Data',
    language: 'kotlin',
    summary: 'Retrofit REST API service and DTOs for cloud backup and sync.',
    content: `package com.monii.moneycalendar.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

data class TransactionDto(
    val id: String,
    val title: String,
    val amountVnd: Long,
    val type: String,
    val category: String,
    val dateIso: String,
    val note: String? = null,
    val photoUri: String? = null,
    val isBillPayment: Boolean = false
)

interface MoniiApiService {
    @GET("transactions")
    suspend fun fetchTransactions(
        @Query("month") month: String
    ): List<TransactionDto>

    @POST("transactions/batch")
    suspend fun uploadTransactions(
        @Body items: List<TransactionDto>
    ): List<TransactionDto>

    @DELETE("transactions/{id}")
    suspend fun deleteTransaction(
        @Path("id") id: String
    )
}
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/data/mapper/Mappers.kt',
    layer: 'Data',
    language: 'kotlin',
    summary: 'Pure extension mappers translating between Room entities, Retrofit DTOs, and Domain models.',
    content: `package com.monii.moneycalendar.data.mapper

import com.monii.moneycalendar.data.local.BillEntity
import com.monii.moneycalendar.data.local.TransactionEntity
import com.monii.moneycalendar.data.remote.TransactionDto
import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import java.time.LocalDate

fun TransactionEntity.toDomain(): Transaction = Transaction(
    id = id,
    title = title,
    amountVnd = amountVnd,
    type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
    category = runCatching { TransactionCategory.valueOf(category) }.getOrDefault(TransactionCategory.OTHER),
    date = LocalDate.parse(dateIso),
    note = note,
    photoUri = photoUri,
    isBillPayment = isBillPayment,
    isSynced = isSynced
)

fun Transaction.toEntity(synced: Boolean = isSynced): TransactionEntity = TransactionEntity(
    id = id,
    title = title,
    amountVnd = amountVnd,
    type = type.name,
    category = category.name,
    dateIso = date.toString(),
    note = note,
    photoUri = photoUri,
    isBillPayment = isBillPayment,
    isSynced = synced
)

fun TransactionEntity.toDto(): TransactionDto = TransactionDto(
    id = id,
    title = title,
    amountVnd = amountVnd,
    type = type,
    category = category,
    dateIso = dateIso,
    note = note,
    photoUri = photoUri,
    isBillPayment = isBillPayment
)

fun BillEntity.toDomain(): Bill = Bill(
    id = id,
    title = title,
    amountVnd = amountVnd,
    dueDate = LocalDate.parse(dueDateIso),
    category = runCatching { TransactionCategory.valueOf(category) }.getOrDefault(TransactionCategory.HOUSING),
    recurringMonthly = recurringMonthly,
    isPaid = isPaid,
    note = note
)

fun Bill.toEntity(): BillEntity = BillEntity(
    id = id,
    title = title,
    amountVnd = amountVnd,
    dueDateIso = dueDate.toString(),
    category = category.name,
    recurringMonthly = recurringMonthly,
    isPaid = isPaid,
    note = note
)
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/data/repository/RepositoryImpls.kt',
    layer: 'Data',
    language: 'kotlin',
    summary: 'Offline-first repository implementations combining Room as source of truth with Retrofit sync.',
    content: `package com.monii.moneycalendar.data.repository

import com.monii.moneycalendar.data.local.BillDao
import com.monii.moneycalendar.data.local.TransactionDao
import com.monii.moneycalendar.data.mapper.toDomain
import com.monii.moneycalendar.data.mapper.toDto
import com.monii.moneycalendar.data.mapper.toEntity
import com.monii.moneycalendar.data.remote.MoniiApiService
import com.monii.moneycalendar.di.IoDispatcher
import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.BudgetSettings
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.repository.BillRepository
import com.monii.moneycalendar.domain.repository.SettingsRepository
import com.monii.moneycalendar.domain.repository.TransactionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val dao: TransactionDao,
    private val api: MoniiApiService,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : TransactionRepository {

    override fun observeByMonth(month: YearMonth): Flow<List<Transaction>> {
        val prefix = month.toString() // yyyy-MM
        return dao.observeByMonth(prefix).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun addTransaction(transaction: Transaction) = withContext(ioDispatcher) {
        // Offline-first: persist locally immediately; mark unsynced for background upload.
        dao.upsert(transaction.toEntity(synced = false))
    }

    override suspend fun deleteTransaction(id: String) {
        withContext(ioDispatcher) {
            dao.deleteById(id)
            runCatching { api.deleteTransaction(id) }
        }
    }

    override suspend fun syncPendingTransactions(): Result<Int> = withContext(ioDispatcher) {
        runCatching {
            val pending = dao.getPendingSync()
            if (pending.isEmpty()) return@runCatching 0
            api.uploadTransactions(pending.map { it.toDto() })
            dao.markSynced(pending.map { it.id })
            pending.size
        }
    }
}

@Singleton
class BillRepositoryImpl @Inject constructor(
    private val billDao: BillDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : BillRepository {

    override fun observeBills(): Flow<List<Bill>> {
        return billDao.observeAll().map { entities -> entities.map { it.toDomain() } }
    }

    override suspend fun addBill(bill: Bill) = withContext(ioDispatcher) {
        billDao.upsert(bill.toEntity())
    }

    override suspend fun toggleBillPaid(billId: String) = withContext(ioDispatcher) {
        val current = billDao.findById(billId) ?: return@withContext
        billDao.upsert(current.copy(isPaid = !current.isPaid))
    }

    override suspend fun deleteBill(billId: String) = withContext(ioDispatcher) {
        billDao.deleteById(billId)
    }
}

@Singleton
class SettingsRepositoryImpl @Inject constructor() : SettingsRepository {
    private val state = MutableStateFlow(BudgetSettings())

    override fun observeSettings(): Flow<BudgetSettings> = state.asStateFlow()

    override suspend fun updateSettings(settings: BudgetSettings) {
        state.value = settings
    }
}
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/di/Modules.kt',
    layer: 'DI',
    language: 'kotlin',
    summary: 'Hilt modules binding Room, Retrofit, OkHttp, CoroutineDispatchers, and Repository interfaces.',
    content: `package com.monii.moneycalendar.di

import android.content.Context
import androidx.room.Room
import com.monii.moneycalendar.BuildConfig
import com.monii.moneycalendar.data.local.BillDao
import com.monii.moneycalendar.data.local.MoniiDatabase
import com.monii.moneycalendar.data.local.TransactionDao
import com.monii.moneycalendar.data.remote.MoniiApiService
import com.monii.moneycalendar.data.repository.BillRepositoryImpl
import com.monii.moneycalendar.data.repository.SettingsRepositoryImpl
import com.monii.moneycalendar.data.repository.TransactionRepositoryImpl
import com.monii.moneycalendar.domain.repository.BillRepository
import com.monii.moneycalendar.domain.repository.SettingsRepository
import com.monii.moneycalendar.domain.repository.TransactionRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Module
@InstallIn(SingletonComponent::class)
object DispatcherModule {
    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MoniiDatabase {
        return Room.databaseBuilder(
            context,
            MoniiDatabase::class.java,
            "monii_money_calendar.db"
        ).fallbackToDestructiveMigration().build()
    }

    @Provides
    fun provideTransactionDao(db: MoniiDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideBillDao(db: MoniiDatabase): BillDao = db.billDao()
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideOkHttp(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
        }
        return OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideApiService(retrofit: Retrofit): MoniiApiService =
        retrofit.create(MoniiApiService::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindTransactionRepository(impl: TransactionRepositoryImpl): TransactionRepository

    @Binds
    @Singleton
    abstract fun bindBillRepository(impl: BillRepositoryImpl): BillRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository
}
`,
  },
];
