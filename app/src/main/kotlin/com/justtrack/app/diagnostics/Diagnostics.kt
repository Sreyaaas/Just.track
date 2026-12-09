package com.justtrack.app.diagnostics

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.os.Process
import android.util.Log
import com.justtrack.app.data.local.UserPreferences
import com.justtrack.app.domain.BugReport
import com.justtrack.app.domain.BugReportFormatter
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
            appendLine("=== Crash ${LocalDateTime.now()} on thread ${thread.name}, just.track ${appVersion(context)}")
            appendLine(error.stackTraceToString().lines().take(60).joinToString("\n"))
            val recent = AppLog.snapshot().takeLast(30)
            if (recent.isNotEmpty()) {
                appendLine(BugReportFormatter.BEFORE_CRASH)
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

    /** When the app last crashed, or null. */
    fun lastCrashMillis(context: Context): Long? =
        File(context.filesDir, FILE).takeIf { it.exists() }?.lastModified()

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

internal fun appVersion(context: Context): String = runCatching {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    @Suppress("DEPRECATION")
    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
    "${info.versionName} ($code)"
}.getOrDefault("unknown")

/** Collects everything a bug report contains. Runs only when someone reports a bug. */
object DiagnosticsReport {
    private const val RECENT_CRASH_MILLIS = 3L * 24 * 60 * 60 * 1000

    /** @param aboutCrash true right after a crash; otherwise a crash from the last few days counts. */
    fun collect(context: Context, prefs: UserPreferences, aboutCrash: Boolean = false): BugReport {
        val crash = runCatching { CrashLog.lastCrash(context) }.getOrNull()
        val crashedAt = CrashLog.lastCrashMillis(context) ?: 0L
        val recent = System.currentTimeMillis() - crashedAt < RECENT_CRASH_MILLIS
        val config = context.resources.configuration
        return BugReport(
            appVersion = appVersion(context),
            android = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            device = "${Build.MANUFACTURER} ${Build.MODEL}",
            setup = listOf(
                "Screen ${config.screenWidthDp} x ${config.screenHeightDp} dp, text x${"%.2f".format(java.util.Locale.US, config.fontScale)}, ${java.util.Locale.getDefault()}",
                "${prefs.themeStyle.name}, ${prefs.appearanceMode.name}, ${prefs.mainLayoutStyle.name}, ${prefs.homeBackdropStyle.name}, " +
                    "animations ${onOff(prefs.animationsEnabled)}, accounts ${onOff(prefs.multiAccountAndTransferEnabled)}, " +
                    "bills ${onOff(prefs.subscriptionsAndRecurringEnabled)}, lock ${onOff(prefs.biometricLockEnabled)}",
            ),
            crash = crash,
            aboutCrash = crash != null && (aboutCrash || recent),
            appLog = AppLog.snapshot().takeLast(60),
            systemLog = lastExits(context) + readOwnLogcat(),
        )
    }

    private fun onOff(value: Boolean) = if (value) "on" else "off"

    /** Why Android closed the app lately: freezes and crashes outside Kotlin never reach [CrashLog]. */
    private fun lastExits(context: Context): List<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
        return runCatching {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            manager.getHistoricalProcessExitReasons(context.packageName, 0, 6).mapNotNull { exit ->
                val why = when (exit.reason) {
                    ApplicationExitInfo.REASON_ANR -> "stopped responding"
                    ApplicationExitInfo.REASON_CRASH -> "crashed"
                    ApplicationExitInfo.REASON_CRASH_NATIVE -> "crashed in native code"
                    ApplicationExitInfo.REASON_LOW_MEMORY -> "phone ran out of memory"
                    ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "couldn't start"
                    ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "used too much battery or memory"
                    else -> return@mapNotNull null
                }
                "Closed ${java.time.Instant.ofEpochMilli(exit.timestamp)}: $why ${exit.description.orEmpty()}".trim()
            }
        }.getOrDefault(emptyList())
    }

    /** This app's own warnings and errors from logcat (an app can always read its own log lines). */
    private fun readOwnLogcat(maxLines: Int = 60): List<String> = runCatching {
        val process = ProcessBuilder(
            "logcat", "-d", "-v", "time", "-t", "600", "--pid", Process.myPid().toString(), "*:W",
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readLines() }
        process.waitFor()
        output.filter { it.isNotBlank() && !it.startsWith("---------") && "JustTrack/" !in it }.takeLast(maxLines)
    }.getOrDefault(emptyList())
}
