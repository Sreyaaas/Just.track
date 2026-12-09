package com.justtrack.app.domain

import java.net.URLEncoder

/** What a bug report is made from. Collected by the app; nobody has to type any of it. */
data class BugReport(
    val appVersion: String,
    val android: String,
    val device: String,
    /** Screen size, text size, language and display settings, one per line. */
    val setup: List<String> = emptyList(),
    /** The last crash as saved by the crash log, or null. */
    val crash: String? = null,
    /** True when [crash] is what this report is about, not just an older crash worth attaching. */
    val aboutCrash: Boolean = false,
    /** Recent app log lines, oldest first. */
    val appLog: List<String> = emptyList(),
    /** Warnings from the phone's own log, and why Android last closed the app. */
    val systemLog: List<String> = emptyList(),
)

/**
 * Turns a [BugReport] into a filled-in GitHub issue link.
 *
 * The app has no internet permission: it only opens this link, and the person presses Create there.
 */
object BugReportFormatter {
    const val REPO_ISSUES_URL = "https://github.com/Sreyaaas/Just.track/issues/new"

    private const val LOGIN_PREFIX = "https://github.com/login?return_to="

    /**
     * Someone who isn't signed in is sent through the sign-in page, which carries this link inside
     * its own, encoded a second time. GitHub shows an error once that passes about 6,900 characters
     * (measured December 2026), so this is the length that has to fit.
     */
    const val MAX_SIGN_IN_LENGTH = 6_500

    private const val MAX_STEPS = 8
    private val logLine = Regex("""^\S+ \S+ [IW]/(\w+): (.*)$""")
    private val quoted = Regex("\"[^\"]*\"")
    private val link = Regex("""\b(?:https?|content|file|upi)://\S+""")

    fun signInLength(url: String): Int = LOGIN_PREFIX.length + encode(url).length

    /** Exception messages can quote what someone typed, and links can be private. Neither is sent. */
    fun scrub(line: String): String = line.replace(link, "<link>").replace(quoted, "\"…\"")

    fun title(report: BugReport): String {
        val where = lastScreen(report)
        val exception = if (report.aboutCrash) exceptionName(report.crash) else null
        val what = when {
            report.aboutCrash -> "Crash" + (where?.let { " on $it" } ?: "") + (exception?.let { ": $it" } ?: "")
            where != null -> "Problem on $where"
            else -> "Problem"
        }
        return "$what (${report.appVersion.substringBefore(" ")}, Android ${report.android.substringBefore(" ")})"
    }

    /** What the person did last, in plain words, from the app log. */
    fun steps(report: BugReport): List<String> {
        val lines = if (report.aboutCrash) {
            report.crash.orEmpty().substringAfter(BEFORE_CRASH, "").lines()
        } else {
            report.appLog
        }
        return lines.mapNotNull { line ->
            val (tag, message) = logLine.find(line.trim())?.destructured ?: return@mapNotNull null
            when (tag) {
                "Nav" -> "Opened ${screenName(message.removePrefix("Open ").trim())}"
                "Do" -> message
                else -> null
            }
        }.fold(emptyList<String>()) { acc, step -> if (acc.lastOrNull() == step) acc else acc + step }
            .takeLast(MAX_STEPS)
    }

    private fun lastScreen(report: BugReport): String? = steps(report)
        .filter { it.startsWith("Opened ") && (report.aboutCrash || it != "Opened Settings") }
        .lastOrNull()?.removePrefix("Opened ")

    private fun screenName(key: String): String = when (key) {
        "Main" -> "Home"
        else -> key.replace(Regex("(?<=[a-z])(?=[A-Z])"), " ").replaceFirstChar { it.uppercase() }
    }

    private fun exceptionName(crash: String?): String? = crash?.lines()
        ?.firstOrNull { it.isNotBlank() && !it.startsWith("=== ") && !it.trim().startsWith("at ") }
        ?.substringBefore(":")?.substringAfterLast(".")?.trim()?.takeIf { it.isNotEmpty() && ' ' !in it }

    /** The exception lines, the top few calls of each, and every call inside this app. */
    fun shortTrace(crash: String, framesEach: Int): List<String> {
        val result = mutableListOf<String>()
        var frames = 0
        var skipping = false
        crash.substringBefore(BEFORE_CRASH).lines().filter { it.isNotBlank() }.forEach { raw ->
            val line = scrub(raw.trim())
            if (!line.startsWith("at ")) {
                if (line.startsWith("... ")) return@forEach
                frames = 0
                skipping = false
                result += line
            } else {
                frames++
                if (frames <= framesEach || "com.justtrack.app" in line) {
                    result += "  $line"
                    skipping = false
                } else if (!skipping) {
                    result += "  …"
                    skipping = true
                }
            }
        }
        return result
    }

    fun body(report: BugReport, framesEach: Int = 60, logLines: Int = Int.MAX_VALUE, cut: Boolean = false): String = buildString {
        val where = lastScreen(report)
        appendLine("### What happened")
        appendLine(
            if (report.aboutCrash) {
                "just.track closed by itself" + (where?.let { " on $it." } ?: ".")
            } else {
                "Something isn't right" + (where?.let { " on $it." } ?: ".")
            },
        )
        val steps = steps(report)
        if (steps.isNotEmpty()) {
            appendLine()
            appendLine("### Just before")
            steps.forEachIndexed { index, step -> appendLine("${index + 1}. $step") }
        }
        appendLine()
        appendLine("### Phone")
        appendLine("- just.track ${report.appVersion}")
        appendLine("- Android ${report.android}")
        appendLine("- ${report.device}")
        report.setup.forEach { appendLine("- $it") }
        report.crash?.let {
            appendLine()
            appendLine(if (report.aboutCrash) "### Crash" else "### Last crash")
            block(shortTrace(it, framesEach))
        }
        val system = report.systemLog.map(::scrub).takeLast(logLines / 2)
        val app = report.appLog.map(::scrub).takeLast(logLines - logLines / 2)
        if (app.isNotEmpty() || system.isNotEmpty()) {
            appendLine()
            appendLine("### Log")
            block(app + system)
        }
        if (cut) {
            appendLine()
            appendLine("_Shortened to fit the link. The full log is on the reporter's clipboard and can be pasted below._")
        }
    }.trimEnd()

    private fun StringBuilder.block(lines: List<String>) {
        appendLine("```")
        lines.forEach { appendLine(it.replace("```", "'''")) }
        appendLine("```")
    }

    fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun issueUrl(title: String, body: String): String =
        "$REPO_ISSUES_URL?labels=bug&title=${encode(title)}&body=${encode(body)}"

    /**
     * The issue link, shortened until it survives GitHub's sign-in page: log lines go first, then
     * the deeper calls of the crash. Returns the link and whether anything was left out.
     */
    fun issueLink(report: BugReport, maxSignInLength: Int = MAX_SIGN_IN_LENGTH): Pair<String, Boolean> {
        val title = title(report)
        val full = issueUrl(title, body(report))
        if (signInLength(full) <= maxSignInLength) return full to false
        for (frames in listOf(14, 10, 6, 3, 1)) {
            for (log in listOf(60, 40, 28, 20, 14, 8, 4, 0)) {
                val url = issueUrl(title, body(report, framesEach = frames, logLines = log, cut = true))
                // A longer trace is worth more than the last few log lines, but keep some of both.
                if (signInLength(url) <= maxSignInLength && (log >= 8 || frames <= 6)) return url to true
            }
        }
        return issueUrl(title, body(report.copy(crash = null, appLog = emptyList(), systemLog = emptyList()), cut = true)) to true
    }

    const val BEFORE_CRASH = "--- Before the crash ---"
}
