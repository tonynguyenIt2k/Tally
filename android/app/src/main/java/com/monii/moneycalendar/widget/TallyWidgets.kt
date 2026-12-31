package com.monii.moneycalendar.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.monii.moneycalendar.MainActivity
import com.monii.moneycalendar.R
import com.monii.moneycalendar.data.local.AppPreferences
import com.monii.moneycalendar.data.local.TransactionDao
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.util.formatCompactVnd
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
import java.time.YearMonth

object TallyWidgetConstants {
    const val EXTRA_WIDGET_ACTION = "tally_widget_action"
    const val ACTION_OPEN_TODAY = "open_today"
    const val ACTION_ADD_TX = "add_tx"
    const val ACTION_OPEN_CAM = "open_cam"
    const val ACTION_OPEN_VOICE = "open_voice"
    const val ACTION_MANUAL_REFRESH = "com.monii.moneycalendar.widget.ACTION_MANUAL_REFRESH"
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TallyWidgetEntryPoint {
    fun transactionDao(): TransactionDao
    fun appPreferences(): AppPreferences
}

private data class WidgetSnapshot(
    val monthLabel: String,
    val todayExpenseVnd: Long,
    val monthExpenseVnd: Long,
    val monthIncomeVnd: Long,
    val budgetPercent: Int,
    val hideAmounts: Boolean
)

/**
 * Shared updater & one-tap home screen pin helper for Tally Android widgets.
 * Queries local Room DB on Dispatchers.IO and updates both 4x2 summary and 2x2 quick widgets.
 */
object TallyWidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            runCatching {
                val manager = AppWidgetManager.getInstance(appContext)
                val summaryIds = manager.getAppWidgetIds(
                    ComponentName(appContext, TallySummaryWidgetProvider::class.java)
                )
                val quickIds = manager.getAppWidgetIds(
                    ComponentName(appContext, TallyQuickWidgetProvider::class.java)
                )
                if (summaryIds.isEmpty() && quickIds.isEmpty()) return@launch
                updateWidgetsNow(appContext, manager, summaryIds, quickIds)
            }
        }
    }

    suspend fun updateWidgetsNow(
        context: Context,
        manager: AppWidgetManager,
        summaryIds: IntArray,
        quickIds: IntArray
    ) {
        val snapshot = loadSnapshot(context)
        if (summaryIds.isNotEmpty()) {
            val views = buildSummaryViews(context, snapshot)
            summaryIds.forEach { id ->
                runCatching { manager.updateAppWidget(id, views) }
            }
        }
        if (quickIds.isNotEmpty()) {
            val views = buildQuickViews(context, snapshot)
            quickIds.forEach { id ->
                runCatching { manager.updateAppWidget(id, views) }
            }
        }
    }

    fun requestPinSummaryWidget(context: Context): Boolean {
        return requestPinWidget(context, TallySummaryWidgetProvider::class.java)
    }

    fun requestPinQuickWidget(context: Context): Boolean {
        return requestPinWidget(context, TallyQuickWidgetProvider::class.java)
    }

    private fun requestPinWidget(context: Context, providerClass: Class<out AppWidgetProvider>): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return@runCatching false
            val provider = ComponentName(context, providerClass)
            manager.requestPinAppWidget(provider, null, null)
        }.getOrDefault(false)
    }

    private suspend fun loadSnapshot(context: Context): WidgetSnapshot {
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val monthPrefix = month.toString() // YYYY-MM
        val todayIso = today.toString() // YYYY-MM-DD

        return runCatching {
            val ep = EntryPointAccessors.fromApplication(context, TallyWidgetEntryPoint::class.java)
            val rows = ep.transactionDao().getByMonth(monthPrefix)
            val hideAmounts = ep.appPreferences().userState.value.hideAmounts
            val limitVnd = ep.appPreferences().settings.value.monthlyLimitVnd.coerceAtLeast(100_000L)

            var todayExpense = 0L
            var monthExpense = 0L
            var monthIncome = 0L
            for (tx in rows) {
                if (tx.type == TransactionType.EXPENSE.name) {
                    monthExpense += tx.amountVnd
                    if (tx.dateIso == todayIso) todayExpense += tx.amountVnd
                } else if (tx.type == TransactionType.INCOME.name) {
                    monthIncome += tx.amountVnd
                }
            }
            val pct = ((monthExpense * 100.0) / limitVnd).toInt().coerceIn(0, 999)
            WidgetSnapshot(
                monthLabel = "Thg ${month.monthValue}",
                todayExpenseVnd = todayExpense,
                monthExpenseVnd = monthExpense,
                monthIncomeVnd = monthIncome,
                budgetPercent = pct,
                hideAmounts = hideAmounts
            )
        }.getOrElse {
            WidgetSnapshot(
                monthLabel = "Thg ${month.monthValue}",
                todayExpenseVnd = 0L,
                monthExpenseVnd = 0L,
                monthIncomeVnd = 0L,
                budgetPercent = 0,
                hideAmounts = false
            )
        }
    }

    private fun buildSummaryViews(context: Context, s: WidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_tally_summary)
        val todayText = if (s.hideAmounts) "•••••• ₫"
        else if (s.todayExpenseVnd > 0L) "-${formatVnd(s.todayExpenseVnd)}" else "0 ₫"
        val monthExpText = if (s.hideAmounts) "Chi tháng: ••••"
        else "Chi tháng: -${formatCompactVnd(s.monthExpenseVnd)}"
        val monthIncText = if (s.hideAmounts) "Thu: ••••"
        else "Thu: +${formatCompactVnd(s.monthIncomeVnd)}"
        val pctText = "${s.budgetPercent}% hạn mức"

        views.setTextViewText(R.id.widget_summary_brand, "Tally · ${s.monthLabel}")
        views.setTextViewText(R.id.widget_summary_today_amount, todayText)
        views.setTextViewText(R.id.widget_summary_month_expense, monthExpText)
        views.setTextViewText(R.id.widget_summary_month_income, monthIncText)
        views.setTextViewText(R.id.widget_summary_budget_pct, pctText)
        views.setProgressBar(R.id.widget_summary_progress, 100, s.budgetPercent.coerceIn(0, 100), false)

        views.setOnClickPendingIntent(
            R.id.widget_summary_root,
            launchIntent(context, TallyWidgetConstants.ACTION_OPEN_TODAY, 4101)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_add,
            launchIntent(context, TallyWidgetConstants.ACTION_ADD_TX, 4102)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_cam,
            launchIntent(context, TallyWidgetConstants.ACTION_OPEN_CAM, 4103)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_voice,
            launchIntent(context, TallyWidgetConstants.ACTION_OPEN_VOICE, 4104)
        )
        views.setOnClickPendingIntent(
            R.id.widget_summary_refresh,
            refreshBroadcastIntent(context, TallySummaryWidgetProvider::class.java, 4105)
        )
        return views
    }

    private fun buildQuickViews(context: Context, s: WidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_tally_quick)
        val todayText = if (s.hideAmounts) "•••• ₫"
        else if (s.todayExpenseVnd > 0L) "-${formatCompactVnd(s.todayExpenseVnd)}" else "0 ₫"

        views.setTextViewText(R.id.widget_quick_amount, todayText)
        views.setTextViewText(R.id.widget_quick_label, "Hôm nay · ${s.monthLabel}")

        views.setOnClickPendingIntent(
            R.id.widget_quick_root,
            launchIntent(context, TallyWidgetConstants.ACTION_OPEN_TODAY, 4201)
        )
        views.setOnClickPendingIntent(
            R.id.widget_quick_btn_add,
            launchIntent(context, TallyWidgetConstants.ACTION_ADD_TX, 4202)
        )
        views.setOnClickPendingIntent(
            R.id.widget_quick_btn_cam,
            launchIntent(context, TallyWidgetConstants.ACTION_OPEN_CAM, 4203)
        )
        views.setOnClickPendingIntent(
            R.id.widget_quick_btn_voice,
            launchIntent(context, TallyWidgetConstants.ACTION_OPEN_VOICE, 4204)
        )
        views.setOnClickPendingIntent(
            R.id.widget_quick_refresh,
            refreshBroadcastIntent(context, TallyQuickWidgetProvider::class.java, 4205)
        )
        return views
    }

    private fun launchIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = "com.monii.moneycalendar.widget.OPEN_$action"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(TallyWidgetConstants.EXTRA_WIDGET_ACTION, action)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun refreshBroadcastIntent(
        context: Context,
        providerClass: Class<out AppWidgetProvider>,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, providerClass).apply {
            action = TallyWidgetConstants.ACTION_MANUAL_REFRESH
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class TallySummaryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                TallyWidgetUpdater.updateWidgetsNow(
                    context = appContext,
                    manager = appWidgetManager,
                    summaryIds = appWidgetIds,
                    quickIds = IntArray(0)
                )
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == TallyWidgetConstants.ACTION_MANUAL_REFRESH) {
            val appContext = context.applicationContext
            val pending = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val manager = AppWidgetManager.getInstance(appContext)
                    val summaryIds = manager.getAppWidgetIds(
                        ComponentName(appContext, TallySummaryWidgetProvider::class.java)
                    )
                    val quickIds = manager.getAppWidgetIds(
                        ComponentName(appContext, TallyQuickWidgetProvider::class.java)
                    )
                    TallyWidgetUpdater.updateWidgetsNow(appContext, manager, summaryIds, quickIds)
                } finally {
                    pending.finish()
                }
            }
        }
    }
}

class TallyQuickWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                TallyWidgetUpdater.updateWidgetsNow(
                    context = appContext,
                    manager = appWidgetManager,
                    summaryIds = IntArray(0),
                    quickIds = appWidgetIds
                )
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == TallyWidgetConstants.ACTION_MANUAL_REFRESH) {
            val appContext = context.applicationContext
            val pending = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val manager = AppWidgetManager.getInstance(appContext)
                    val summaryIds = manager.getAppWidgetIds(
                        ComponentName(appContext, TallySummaryWidgetProvider::class.java)
                    )
                    val quickIds = manager.getAppWidgetIds(
                        ComponentName(appContext, TallyQuickWidgetProvider::class.java)
                    )
                    TallyWidgetUpdater.updateWidgetsNow(appContext, manager, summaryIds, quickIds)
                } finally {
                    pending.finish()
                }
            }
        }
    }
}
