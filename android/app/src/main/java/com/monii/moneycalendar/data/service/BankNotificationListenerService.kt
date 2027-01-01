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
import com.monii.moneycalendar.util.SmartExpenseMemory
import com.monii.moneycalendar.util.TransactionLocationStore
import com.monii.moneycalendar.util.formatVnd
import com.monii.moneycalendar.widget.TallyWidgetUpdater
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
    private const val KEY_QUICK_CONFIRM = "quick_confirm_enabled"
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

    fun isQuickConfirmEnabled(context: Context): Boolean = runCatching {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_QUICK_CONFIRM, true)
    }.getOrDefault(true)

    fun setQuickConfirmEnabled(context: Context, enabled: Boolean) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_QUICK_CONFIRM, enabled)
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
 * Uses a 4-tier classification pipeline:
 *  1. Strong bank merchant keywords
 *  2. On-device self-learning memory (recipient name -> ~45m GPS cell)
 *  3. Free OpenStreetMap Overpass/Nominatim nearby venue + exact Vietnamese street address
 *  4. 1-tap quick confirmation notification whenever the transfer description is uncertain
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

        scope.launch {
            runCatching {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    BankListenerEntryPoint::class.java
                )
                val appPrefs = entryPoint.appPreferences()
                if (parsed.type == TransactionType.INCOME && appPrefs.userState.value.isAdmin) {
                    val approved = TallyFirebase.tryAutoApproveOrderFromBankNotif(
                        context = applicationContext,
                        amountVnd = parsed.amountVnd,
                        rawNotificationText = "$title $text"
                    )
                    if (approved != null) {
                        BankAutoTrackPrefs.recordDetection(
                            applicationContext,
                            dedupHash,
                            "Tự duyệt VIP ${approved.transferCode} (+${formatVnd(parsed.amountVnd)})"
                        )
                    }
                }
                if (!appPrefs.hasVipOrTrialAccess()) {
                    return@launch
                }
                BankAutoTrackPrefs.recordDetection(
                    applicationContext,
                    dedupHash,
                    "${parsed.title} ($sign${formatVnd(parsed.amountVnd)} · ${parsed.sourceLabel})"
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

                // Capture fresh GPS + resolve exact Vietnamese street address & nearby OSM venue
                val (meta, resolved) = TransactionLocationStore.captureAndResolve(
                    context = applicationContext,
                    txId = baseTx.id,
                    fallbackPlace = parsed.sourceLabel,
                    recipientKey = parsed.recipientKey
                )

                // Tier 2 & 3: Check on-device learned recipient / ~45m GPS cell memory
                val learned = if (baseTx.type == TransactionType.EXPENSE && !parsed.isStrongKeywordMatch) {
                    SmartExpenseMemory.lookup(
                        context = applicationContext,
                        recipientKey = parsed.recipientKey,
                        lat = meta.latitude,
                        lng = meta.longitude
                    )
                } else {
                    null
                }

                // Tier 4: OSM high-confidence venue fallback
                val osmCategory = if (
                    baseTx.type == TransactionType.EXPENSE &&
                    !parsed.isStrongKeywordMatch &&
                    learned == null &&
                    resolved?.isHighConfidenceVenue == true
                ) {
                    resolved.inferredCategory
                } else {
                    null
                }

                val nextCategory = when {
                    parsed.isStrongKeywordMatch -> baseTx.category
                    learned != null -> learned.category
                    osmCategory != null -> osmCategory
                    else -> baseTx.category
                }

                val isGenericTitle = baseTx.title.equals("Chuyển khoản khác", ignoreCase = true) ||
                    baseTx.title.equals("Khác", ignoreCase = true) ||
                    baseTx.title.equals("Thanh toán", ignoreCase = true)

                val nextTitle = when {
                    learned != null && !learned.preferredTitle.isNullOrBlank() &&
                        (isGenericTitle || learned.source == "recipient") -> learned.preferredTitle
                    isGenericTitle && !resolved?.placeName.isNullOrBlank() -> resolved!!.placeName!!
                    isGenericTitle && nextCategory != TransactionCategory.OTHER -> nextCategory.labelVi
                    else -> baseTx.title
                }

                val exactLocationText = buildLocationSummary(
                    placeName = resolved?.placeName ?: learned?.placeLabel,
                    exactAddress = resolved?.exactAddress,
                    sourceLabel = parsed.sourceLabel
                )
                val nextNote = if (!exactLocationText.isNullOrBlank()) {
                    "Tự ghi từ ${parsed.sourceLabel} · $exactLocationText"
                } else {
                    baseTx.note
                }

                val upgradedTx = baseTx.copy(
                    title = nextTitle.take(60),
                    category = nextCategory,
                    note = nextNote
                )

                if (upgradedTx != baseTx) {
                    entryPoint.transactionDao().upsert(upgradedTx.toEntity(synced = false))
                }
                TallyWidgetUpdater.refreshAll(applicationContext)

                val uid = entryPoint.appPreferences().userState.value.firebaseUid
                if (uid.isNotBlank()) {
                    TallyFirebase.pushTransaction(applicationContext, uid, upgradedTx)
                }

                // Ask user with a 1-tap confirmation notification when uncertain
                val isHighConfidence = parsed.isStrongKeywordMatch || learned != null
                if (
                    upgradedTx.type == TransactionType.EXPENSE &&
                    !isHighConfidence &&
                    BankAutoTrackPrefs.isQuickConfirmEnabled(applicationContext)
                ) {
                    BankQuickConfirmNotifier.showQuickConfirm(
                        context = applicationContext,
                        tx = upgradedTx,
                        sourceLabel = parsed.sourceLabel,
                        addressOrPlace = exactLocationText
                    )
                }
            }
        }
    }

    private fun buildLocationSummary(
        placeName: String?,
        exactAddress: String?,
        sourceLabel: String
    ): String? {
        val cleanPlace = placeName?.trim()?.takeIf {
            it.isNotBlank() && !it.equals(sourceLabel, ignoreCase = true)
        }
        val cleanAddr = exactAddress?.trim()?.takeIf {
            it.isNotBlank() && !it.equals(sourceLabel, ignoreCase = true)
        }
        return when {
            cleanPlace != null && cleanAddr != null && !cleanAddr.contains(cleanPlace, ignoreCase = true) ->
                "$cleanPlace · $cleanAddr".take(110)
            cleanPlace != null -> cleanPlace.take(90)
            cleanAddr != null -> cleanAddr.take(110)
            else -> null
        }
    }
}
