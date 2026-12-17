package com.justtrack.app

import android.app.Application
import com.justtrack.app.diagnostics.AppLog
import com.justtrack.app.diagnostics.CrashLog

open class JustTrackApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        AppLog.i("App", "Started")
    }
}
