package com.monii.moneycalendar.data.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.monii.moneycalendar.data.local.AppPreferences
import com.monii.moneycalendar.data.local.TransactionDao
import com.monii.moneycalendar.data.mapper.toEntity
import com.monii.moneycalendar.data.remote.TallyFirebase
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.util.BankNotificationParser
import com.monii.moneycalendar.util.TransactionLocationStore
import com.monii.moneycalendar.util.formatVnd
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

@EntryPoint
@InstallIn(SingletonComponent::class)
interface BankListenerEntryPoint {
    fun transactionDao(): TransactionDao
    fun appPreferences(): AppPreferences
}

object BankAutoTrackPrefs {
    private const val PREFS_NAME = "tally_auto_track"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_COUNT = "detected_count"
    private const val KEY_LAST_SUMMARY = "last_summary"
    private const val KEY_LAST_HASH = "last_hash"
    private const val KEY_LAST_TIME = "last_time_ms"

    fun isEnabled(context: Context): Boolean = runCatching {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, true)
    }.getOrDefault(true)

    fun setEnabled(context: Context, enabled: Boolean) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ENABLED, enabled)
                .apply()
        }
    }

    fun getDetectedCount(context: Context): Int = runCatching {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_COUNT, 0)
    }.getOrDefault(0)

    fun getLastSummary(context: Context): String = runCatching {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_SUMMARY, "")
            .orEmpty()
    }.getOrDefault("")

    fun recordDetection(context: Context, hash: String, summary: String) {
        runCatching {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val count = prefs.getInt(KEY_COUNT, 0) + 1
            prefs.edit()
                .putInt(KEY_COUNT, count)
                .putString(KEY_LAST_SUMMARY, summary)
                .putString(KEY_LAST_HASH, hash)
                .putLong(KEY_LAST_TIME, System.currentTimeMillis())
                .apply()
        }
    }

    fun isDuplicate(context: Context, hash: String): Boolean = runCatching {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastHash = prefs.getString(KEY_LAST_HASH, null)
        val lastTime = prefs.getLong(KEY_LAST_TIME, 0L)
        lastHash == hash && (System.currentTimeMillis() - lastTime) < 15_000L
    }.getOrDefault(false)

    fun isNotificationAccessGranted(context: Context): Boolean = runCatching {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            .orEmpty()
        val expected = ComponentName(context, BankNotificationListenerService::class.java).flattenToString()
        flat.contains(expected) || flat.contains(context.packageName)
    }.getOrDefault(false)
}

/**
 * Listens for bank & e-wallet balance-change notifications (when the user explicitly
 * grants Notification Access in Android Settings) and automatically saves them into
 * Room DB + Cloud Firestore.
 *
 * Uses nearby GPS venue detection to enrich generic bank transfer entries with the
 * real place name and likely expense category.
 */
class BankNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBar = sbn ?: return
        val pkg = statusBar.packageName ?: return
        if (!BankAutoTrackPrefs.isEnabled(applicationContext)) return

        val extras = statusBar.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val text = bigText.ifBlank { normalText }

        val parsed = BankNotificationParser.parse(pkg, title, text) ?: return

        val dedupHash = "$pkg|${parsed.amountVnd}|${parsed.type.name}|${parsed.title}"
        if (BankAutoTrackPrefs.isDuplicate(applicationContext, dedupHash)) return

        val sign = if (parsed.type.name == "EXPENSE") "-" else "+"
        BankAutoTrackPrefs.recordDetection(
            applicationContext,
            dedupHash,
            "${parsed.title} ($sign${formatVnd(parsed.amountVnd)} · ${parsed.sourceLabel})"
        )

        scope.launch {
            runCatching {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    BankListenerEntryPoint::class.java
                )
                val baseTx = Transaction(
                    id = UUID.randomUUID().toString(),
                    title = parsed.title,
                    amountVnd = parsed.amountVnd,
                    type = parsed.type,
                    category = parsed.category,
                    date = LocalDate.now(),
                    note = "Tự ghi từ ${parsed.sourceLabel}"
                )
                // Persist immediately so we never miss a notification even offline
                entryPoint.transactionDao().upsert(baseTx.toEntity(synced = false))

                // Enrich with fresh GPS + nearby venue / category resolution
                val (_, resolved) = TransactionLocationStore.captureAndResolve(
                    context = applicationContext,
                    txId = baseTx.id,
                    fallbackPlace = parsed.sourceLabel
                )

                val upgradedTx = if (resolved != null) {
                    val shouldUpgradeCategory = baseTx.type == TransactionType.EXPENSE &&
                        baseTx.category == TransactionCategory.OTHER &&
                        resolved.isHighConfidenceVenue
                    val nextCategory = if (shouldUpgradeCategory) {
                        resolved.inferredCategory ?: baseTx.category
                    } else {
                        baseTx.category
                    }
                    val isGenericTitle = baseTx.title.equals("Chuyển khoản khác", ignoreCase = true) ||
                        baseTx.title.equals("Khác", ignoreCase = true) ||
                        baseTx.title.equals("Thanh toán", ignoreCase = true)
                    val nextTitle = if (isGenericTitle && !resolved.placeName.isNullOrBlank()) {
                        resolved.placeName
                    } else if (isGenericTitle && shouldUpgradeCategory) {
                        nextCategory.labelVi
                    } else {
                        baseTx.title
                    }
                    val venueLabel = resolved.bestLabel
                    val nextNote = if (!venueLabel.isNullOrBlank() &&
                        !venueLabel.equals(parsed.sourceLabel, ignoreCase = true)
                    ) {
                        "Tự ghi từ ${parsed.sourceLabel} · $venueLabel"
                    } else {
                        baseTx.note
                    }
                    baseTx.copy(title = nextTitle.take(60), category = nextCategory, note = nextNote)
                } else {
                    baseTx
                }

                if (upgradedTx != baseTx) {
                    entryPoint.transactionDao().upsert(upgradedTx.toEntity(synced = false))
                }

                val uid = entryPoint.appPreferences().userState.value.firebaseUid
                if (uid.isNotBlank()) {
                    TallyFirebase.pushTransaction(applicationContext, uid, upgradedTx)
                }
            }
        }
    }
}
