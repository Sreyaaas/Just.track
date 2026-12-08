package com.justtrack.app.diagnostics

import android.content.Context
import android.os.Build
import android.os.Process
import android.util.Log
import com.justtrack.app.data.local.UserPreferences
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Small in-memory log of what the app did recently. Kept on the device; it only leaves the phone
 * if the user chooses to include it in a bug report. Never log amounts, notes or names here.
 */
object AppLog {
    private const val MAX_LINES = 200
    private val lines = ArrayDeque<String>()
    private val stamp = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")

    @Synchronized
    fun i(tag: String, message: String) {
        Log.i("JustTrack/$tag", message)
        add("I", tag, message)
    }

    @Synchronized
    fun w(tag: String, message: String, error: Throwable? = null) {
        Log.w("JustTrack/$tag", message, error)
        add("W", tag, message + (error?.let { " (${it.javaClass.simpleName}: ${it.message})" } ?: ""))
    }

    private fun add(level: String, tag: String, message: String) {
        if (lines.size >= MAX_LINES) lines.removeFirst()
        lines.addLast("${LocalDateTime.now().format(stamp)} $level/$tag: $message")
    }

    @Synchronized
    fun snapshot(): List<String> = lines.toList()
}

/** Records uncaught crashes to a small file so they can be reported after the app restarts. */
object CrashLog {
    private const val FILE = "crash_log.txt"
    private const val SEEN_FILE = "crash_seen.txt"
    private const val MAX_BYTES = 48 * 1024

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { record(appContext, thread, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun record(context: Context, thread: Thread, error: Throwable) {
        val file = File(context.filesDir, FILE)
        val entry = buildString {
            appendLine("=== Crash ${LocalDateTime.now()} on thread ${thread.name}")
            appendLine(error.stackTraceToString().lines().take(60).joinToString("\n"))
            val recent = AppLog.snapshot().takeLast(30)
            if (recent.isNotEmpty()) {
                appendLine("--- Before the crash ---")
                recent.forEach { appendLine(it) }
            }
        }
        val existing = if (file.exists()) file.readText() else ""
        val combined = (existing + entry).takeLast(MAX_BYTES)
        file.writeText(combined)
    }

    /** The most recent crash entry, or null. */
    fun lastCrash(context: Context): String? {
        val file = File(context.filesDir, FILE)
        if (!file.exists()) return null
        val text = file.readText()
        val start = text.lastIndexOf("=== Crash ")
        return if (start >= 0) text.substring(start).trim() else null
    }

    /** True when a crash happened that the user hasn't been asked about yet. */
    fun hasUnseenCrash(context: Context): Boolean {
        val crashFile = File(context.filesDir, FILE)
        if (!crashFile.exists()) return false
        val seen = File(context.filesDir, SEEN_FILE)
        return !seen.exists() || seen.lastModified() < crashFile.lastModified()
    }

    fun markSeen(context: Context) {
        runCatching { File(context.filesDir, SEEN_FILE).writeText(System.currentTimeMillis().toString()) }
    }

    fun clear(context: Context) {
        runCatching {
            File(context.filesDir, FILE).delete()
            File(context.filesDir, SEEN_FILE).delete()
        }
    }
}

/** Everything a bug report may include. Built only when the user opens Report a bug. */
object DiagnosticsReport {

    fun build(context: Context, prefs: UserPreferences, includeSystemLog: Boolean = true): String = buildString {
        val pm = context.packageManager
        val version = runCatching {
            val info = pm.getPackageInfo(context.packageName, 0)
            @Suppress("DEPRECATION")
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
            "${info.versionName} ($code)"
        }.getOrDefault("unknown")
        appendLine("App: just.track $version")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Locale: ${java.util.Locale.getDefault()}")
        appendLine(
            "Settings: theme=${prefs.themeStyle.name}, mode=${prefs.appearanceMode.name}, layout=${prefs.mainLayoutStyle.name}, " +
                "backdrop=${prefs.homeBackdropStyle.name}, animations=${prefs.animationsEnabled}, accounts=${prefs.multiAccountAndTransferEnabled}, " +
                "subscriptions=${prefs.subscriptionsAndRecurringEnabled}, lock=${prefs.biometricLockEnabled}, widget=${prefs.widgetStyle.name}",
        )

        CrashLog.lastCrash(context)?.let {
            appendLine("--- Last crash ---")
            appendLine(it)
        }
        val appLines = AppLog.snapshot()
        if (appLines.isNotEmpty()) {
            appendLine("--- App log ---")
            appLines.takeLast(60).forEach { appendLine(it) }
        }
        if (includeSystemLog) {
            val system = readOwnLogcat()
            if (system.isNotEmpty()) {
                appendLine("--- System log (warnings and errors from this app) ---")
                system.forEach { appendLine(it) }
            }
        }
    }.trimEnd()

    /** This app's own warnings and errors from logcat (an app can always read its own log lines). */
    private fun readOwnLogcat(maxLines: Int = 120): List<String> = runCatching {
        val process = ProcessBuilder(
            "logcat", "-d", "-v", "time", "-t", "600", "--pid", Process.myPid().toString(), "*:W",
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readLines() }
        process.waitFor()
        output.filter { it.isNotBlank() && !it.startsWith("---------") }.takeLast(maxLines)
    }.getOrDefault(emptyList())
}
