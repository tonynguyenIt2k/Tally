package com.monii.moneycalendar

import android.app.Application
import android.content.Context
import com.monii.moneycalendar.data.remote.TallyFirebase
import com.monii.moneycalendar.util.CrashGuard
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MoniiApp : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        CrashGuard.install(base)
    }

    override fun onCreate() {
        super.onCreate()
        CrashGuard.install(this)
        TallyFirebase.ensureInitialized(this)
    }
}
