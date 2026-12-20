package com.justtrack.app

import android.app.Application
import android.content.SharedPreferences
import java.io.File
import com.justtrack.app.diagnostics.AppLog
import com.justtrack.app.diagnostics.CrashLog

open class JustTrackApp : Application() {
    // Show mode: everything the app keeps goes to a separate sample set while it's on (see DemoMode).
    private val demo get() = DemoMode.isOn(this)
    fun realFilesDir(): File = super.getFilesDir()
    override fun getFilesDir(): File = DemoMode.filesDir(super.getFilesDir(), demo)
    override fun getCacheDir(): File = DemoMode.filesDir(super.getCacheDir(), demo)
    override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
        super.getSharedPreferences(DemoMode.prefsName(name, demo), mode)
    override fun getDatabasePath(name: String): File = super.getDatabasePath(DemoMode.dbName(name, demo))

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        AppLog.i("App", "Started")
    }
}
