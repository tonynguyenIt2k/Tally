package com.monii.moneycalendar.data.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.monii.moneycalendar.MainActivity
import com.monii.moneycalendar.R
import com.monii.moneycalendar.data.mapper.toDomain
import com.monii.moneycalendar.data.mapper.toEntity
import com.monii.moneycalendar.data.remote.TallyFirebase
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.util.SmartExpenseMemory
import com.monii.moneycalendar.util.TransactionLocationStore
import com.monii.moneycalendar.util.formatVnd
import com.monii.moneycalendar.widget.TallyWidgetUpdater
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Posts an actionable 1-tap notification whenever an incoming bank transfer has
 * an unclear description so the user can confirm or fix the category in one tap
 * right from the notification shade (and teach Tally's on-device self-learning memory).
 */
object BankQuickConfirmNotifier {
    const val CHANNEL_ID = "tally_bank_confirm"
    const val EXTRA_OPEN_DATE = "tally_open_date"
    const val EXTRA_TX_ID = "tally_confirm_tx_id"
    const val EXTRA_CATEGORY = "tally_confirm_category"
    const val EXTRA_NOTIF_ID = "tally_confirm_notif_id"

    fun hasPostNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Xác nhận khoản chi chuyển khoản",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Gợi ý phân loại nhanh 1 chạm cho các giao dịch chuyển khoản chưa rõ nội dung"
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun showQuickConfirm(
        context: Context,
        tx: Transaction,
        sourceLabel: String,
        addressOrPlace: String?
    ) {
        if (!hasPostNotificationPermission(context)) return
        ensureChannel(context)

        val notifId = (tx.id.hashCode() and 0x7FFFFFFF).coerceAtLeast(1000)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_DATE, tx.date.toString())
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val titleText = "-${formatVnd(tx.amountVnd)} · ${tx.title}"
        val cleanPlace = addressOrPlace?.trim()?.takeIf {
            it.isNotBlank() && !it.equals(sourceLabel, ignoreCase = true)
        }
        val bodyText = buildString {
            if (cleanPlace != null) {
                append("Tại $cleanPlace · ")
            } else {
                append("Từ $sourceLabel · ")
            }
            if (tx.category != TransactionCategory.OTHER) {
                append("Dự đoán: ${tx.category.labelVi}. Chạm nhanh để xác nhận:")
            } else {
                append("Chưa rõ mục đích chi. Chọn nhanh danh mục:")
            }
        }

        val actions = buildQuickActions(tx.category)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(titleText)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)

        actions.forEachIndexed { idx, (label, category) ->
            val actionIntent = Intent(context, BankQuickConfirmReceiver::class.java).apply {
                action = "com.monii.moneycalendar.ACTION_QUICK_CONFIRM_${tx.id}_${category.name}"
                putExtra(EXTRA_TX_ID, tx.id)
                putExtra(EXTRA_CATEGORY, category.name)
                putExtra(EXTRA_NOTIF_ID, notifId)
            }
            val actionPendingIntent = PendingIntent.getBroadcast(
                context,
                (notifId * 31 + idx) and 0x7FFFFFFF,
                actionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, label, actionPendingIntent)
        }

        runCatching {
            @Suppress("MissingPermission")
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        }
    }

    private fun buildQuickActions(guessedCategory: TransactionCategory): List<Pair<String, TransactionCategory>> {
        val defaults = listOf(
            TransactionCategory.FOOD,
            TransactionCategory.DRINK,
            TransactionCategory.SHOPPING,
            TransactionCategory.TRANSPORT
        )
        return if (guessedCategory != TransactionCategory.OTHER) {
            val alternatives = defaults.filter { it != guessedCategory }.take(2)
            buildList {
                add("Đúng · ${shortLabel(guessedCategory)}" to guessedCategory)
                alternatives.forEach { cat -> add(shortLabel(cat) to cat) }
            }
        } else {
            listOf(
                "Ăn uống" to TransactionCategory.FOOD,
                "Cà phê" to TransactionCategory.DRINK,
                "Mua sắm" to TransactionCategory.SHOPPING
            )
        }
    }

    private fun shortLabel(category: TransactionCategory): String = when (category) {
        TransactionCategory.FOOD -> "Ăn uống"
        TransactionCategory.DRINK -> "Cà phê"
        TransactionCategory.TRANSPORT -> "Di chuyển"
        TransactionCategory.SHOPPING -> "Mua sắm"
        TransactionCategory.HOUSING -> "Hóa đơn"
        TransactionCategory.ENTERTAINMENT -> "Giải trí"
        TransactionCategory.HEALTH -> "Sức khỏe"
        TransactionCategory.SALARY -> "Lương"
        TransactionCategory.BONUS -> "Thưởng"
        TransactionCategory.OTHER -> "Khác"
    }
}

/**
 * Non-exported BroadcastReceiver handling 1-tap category confirmation buttons
 * from [BankQuickConfirmNotifier]. Updates Room + Firestore and teaches
 * [SmartExpenseMemory] without opening the app.
 */
class BankQuickConfirmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val safeIntent = intent ?: return
        val txId = safeIntent.getStringExtra(BankQuickConfirmNotifier.EXTRA_TX_ID)?.trim()
        val categoryName = safeIntent.getStringExtra(BankQuickConfirmNotifier.EXTRA_CATEGORY)?.trim()
        val notifId = safeIntent.getIntExtra(BankQuickConfirmNotifier.EXTRA_NOTIF_ID, -1)

        val appContext = context.applicationContext
        if (notifId > 0) {
            runCatching { NotificationManagerCompat.from(appContext).cancel(notifId) }
        }

        if (txId.isNullOrBlank() || categoryName.isNullOrBlank()) return
        val chosenCategory = runCatching { TransactionCategory.valueOf(categoryName) }.getOrNull()
            ?: return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    appContext,
                    BankListenerEntryPoint::class.java
                )
                val existingEntity = entryPoint.transactionDao().findById(txId) ?: return@launch
                val existing = existingEntity.toDomain()
                val meta = TransactionLocationStore.getMeta(appContext, txId)

                val isGenericTitle = existing.title.equals("Chuyển khoản khác", ignoreCase = true) ||
                    existing.title.equals("Khác", ignoreCase = true) ||
                    existing.title.equals("Thanh toán", ignoreCase = true)

                val betterTitle = if (isGenericTitle) {
                    meta?.placeName?.takeIf { it.isNotBlank() } ?: chosenCategory.labelVi
                } else {
                    existing.title
                }

                val updatedTx = existing.copy(
                    title = betterTitle.take(60),
                    category = chosenCategory
                )
                entryPoint.transactionDao().upsert(updatedTx.toEntity(synced = false))
                TallyWidgetUpdater.refreshAll(appContext)

                val uid = entryPoint.appPreferences().userState.value.firebaseUid
                if (uid.isNotBlank()) {
                    TallyFirebase.pushTransaction(appContext, uid, updatedTx)
                }

                SmartExpenseMemory.learnFromUserFeedback(
                    context = appContext,
                    recipientKey = meta?.recipientKey
                        ?: SmartExpenseMemory.normalizeRecipientKey(existing.title),
                    lat = meta?.latitude,
                    lng = meta?.longitude,
                    category = chosenCategory,
                    title = updatedTx.title,
                    placeLabel = meta?.displayPlace
                )
            } catch (_: Exception) {
                // Keep receiver resilient to background storage/network failures
            } finally {
                pendingResult.finish()
            }
        }
    }
}
