package com.justtrack.app.domain

import java.net.URLEncoder

/**
 * Builds the text and the GitHub "new issue" link for Report a bug.
 *
 * The app has no internet permission: it only opens this link in the browser, where the user reads
 * the pre-filled issue and decides whether to submit it.
 */
object BugReportFormatter {
    const val REPO_ISSUES_URL = "https://github.com/Sreyaaas/Just.track/issues/new"

    /** GitHub and browsers cope with links up to about 8,000 characters; stay well under. */
    const val MAX_URL_LENGTH = 7_000

    private const val TRUNCATED_NOTE = "\n… (log shortened to fit the link; the full log was copied to the clipboard)"

    fun title(description: String): String {
        val firstLine = description.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
        val short = if (firstLine.length > 70) firstLine.take(67).trimEnd() + "…" else firstLine
        return if (short.isEmpty()) "Bug report" else "Bug: $short"
    }

    fun body(description: String, diagnostics: String?): String = buildString {
        appendLine("### What happened")
        appendLine(description.trim().ifEmpty { "_Describe what went wrong._" })
        appendLine()
        appendLine("### Steps to reproduce")
        appendLine("1. ")
        appendLine()
        appendLine("### What you expected")
        appendLine()
        if (!diagnostics.isNullOrBlank()) {
            appendLine()
            appendLine("### Diagnostics")
            appendLine("```")
            appendLine(diagnostics.trimEnd())
            appendLine("```")
        }
    }

    fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    fun issueUrl(title: String, body: String): String =
        "$REPO_ISSUES_URL?labels=bug&title=${encode(title)}&body=${encode(body)}"

    /**
     * The issue link, shortening the diagnostics from the start (oldest lines first) until the link
     * fits [maxLength]. Returns the link and whether anything was cut.
     */
    fun fittedIssueUrl(
        description: String,
        diagnostics: String?,
        maxLength: Int = MAX_URL_LENGTH,
    ): Pair<String, Boolean> {
        val title = title(description)
        val full = issueUrl(title, body(description, diagnostics))
        if (full.length <= maxLength || diagnostics.isNullOrBlank()) {
            if (full.length <= maxLength) return full to false
            // Only the description is too long: shorten it.
            var text = description
            while (text.isNotEmpty()) {
                text = text.take(text.length * 3 / 4)
                val url = issueUrl(title, body(text + "…", null))
                if (url.length <= maxLength) return url to true
            }
            return issueUrl(title, body("", null)) to true
        }

        // Keep the head (app/device details) and as much of the tail (latest log lines) as fits.
        val lines = diagnostics.lines()
        val headCount = lines.indexOfFirst { it.startsWith("--- ") }.takeIf { it > 0 } ?: minOf(12, lines.size)
        val head = lines.take(headCount)
        var tail = lines.drop(headCount)
        while (tail.isNotEmpty()) {
            tail = tail.drop(maxOf(1, tail.size / 5))
            val shortened = (head + TRUNCATED_NOTE + tail).joinToString("\n")
            val url = issueUrl(title, body(description, shortened))
            if (url.length <= maxLength) return url to true
        }
        val headOnly = (head + TRUNCATED_NOTE).joinToString("\n")
        val url = issueUrl(title, body(description, headOnly))
        return if (url.length <= maxLength) url to true else fittedIssueUrl(description, null, maxLength)
    }
}
