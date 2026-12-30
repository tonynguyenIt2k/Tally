package com.monii.moneycalendar.util

import android.content.Context
import android.util.Log

/**
 * Lightweight uncaught-exception guard so the app never silently vanishes on OEM devices.
 * Stores the last crash report synchronously before delegating to the system handler,
 * allowing MainActivity to present an in-app recovery screen with Copy & Reset actions.
 */
object CrashGuard {
    private const val PREFS_NAME = "tally_crash_log"
    private const val KEY_LAST_CRASH = "last_crash_summary"
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext ?: context
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val trace = Log.getStackTraceString(throwable).take(2_500)
                val summary = "${throwable.javaClass.simpleName}: ${throwable.message ?: "Unknown error"}\n\n$trace"
                appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LAST_CRASH, summary)
                    .commit()
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun getLastCrash(context: Context): String? = runCatching {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_CRASH, null)
            ?.takeIf { it.isNotBlank() }
    }.getOrNull()

    fun clearLastCrash(context: Context) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_LAST_CRASH)
                .commit()
        }
    }

    fun resetAppStorage(context: Context) {
        runCatching {
            context.getSharedPreferences("tally_prefs", Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()
        }
        runCatching {
            context.deleteDatabase("monii_money_calendar.db")
        }
        clearLastCrash(context)
    }
}
