package com.justtrack.app

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.SharedPreferences
import java.io.File

/**
 * Show mode: the app opens on made-up data to show a friend, with yours untouched and out of sight.
 *
 * While it's on, the app's files, settings and database are a separate set (a "demo" folder, "demo_" settings and
 * database) filled with sample data. Your own are never read or written. Turning it off deletes the sample set, so it
 * takes no room when you're not showing anyone, and opens the app again, behind the app lock if you have one.
 *
 * Reminders, backups and widgets keep to your real data: nothing is scheduled, backed up or drawn while it's on.
 */
object DemoMode {
    private const val FLAG = "demo_mode"
    private const val PREFIX = "demo_"

    /** Settings that are about you and the phone, not the data: the app lock and the safes stay the real ones. */
    private val KEPT = setOf("just_track_app_lock", "just_track_card_safe", "just_track_backup_lock", "just_track_fingerprint")

    @Volatile private var cached: Boolean? = null

    private fun flag(context: Context): File = File(realNoBackupDir(context), FLAG)

    // The no-backup folder is never moved for show mode, so the switch is always found in the same place.
    private fun realNoBackupDir(context: Context): File = context.applicationContext.noBackupFilesDir

    fun isOn(context: Context): Boolean = cached ?: flag(context).exists().also { cached = it }

    fun filesDir(real: File, on: Boolean): File = if (!on) real else File(real, "demo").apply { mkdirs() }

    fun prefsName(name: String?, on: Boolean): String? =
        if (!on || name == null || name in KEPT || name.startsWith(PREFIX)) name else PREFIX + name

    // Only the app's own databases by plain name; full paths (WorkManager's) are left alone.
    fun dbName(name: String, on: Boolean): String = if (!on || name.startsWith(PREFIX) || name.contains('/')) name else PREFIX + name

    /** Turns it on or off and opens the app again on the other set. */
    fun set(context: Context, on: Boolean) {
        val app = context.applicationContext
        if (on) {
            flag(app).writeText("1")
        } else {
            flag(app).delete()
            clear(app)
        }
        cached = null
        restart(app)
    }

    /** Deletes everything show mode made: the sample files, settings and database. */
    private fun clear(app: Context) {
        val base = (app as? JustTrackApp)?.realFilesDir() ?: return
        File(base, "demo").deleteRecursively()
        File(app.applicationInfo.dataDir, "shared_prefs").listFiles { f -> f.name.startsWith(PREFIX) }?.forEach { it.delete() }
        File(app.applicationInfo.dataDir, "databases").listFiles { f -> f.name.startsWith(PREFIX) }?.forEach { it.delete() }
        app.cacheDir.let { File(it.parentFile, "cache/demo").deleteRecursively() }
    }

    private fun restart(app: Context) {
        val launch = app.packageManager.getLaunchIntentForPackage(app.packageName) ?: return
        app.startActivity(Intent.makeRestartActivityTask(launch.component).setPackage(app.packageName))
        Runtime.getRuntime().exit(0)
    }

    /** For activities: their own files and settings follow show mode too. */
    fun wrap(base: Context): Context = if (!isOn(base)) base else object : ContextWrapper(base) {
        override fun getFilesDir(): File = filesDir(super.getFilesDir(), true)
        override fun getCacheDir(): File = filesDir(super.getCacheDir(), true)
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
            super.getSharedPreferences(prefsName(name, true), mode)
        override fun getDatabasePath(name: String): File = super.getDatabasePath(dbName(name, true))
    }
}
