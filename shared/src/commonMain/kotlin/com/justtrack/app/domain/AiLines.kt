package com.justtrack.app.domain

/** Reads the "Key: value" lines the app's prompts ask for, however the AI dressed them up. */
object AiLines {
    private val bullet = Regex("""^(?:[-*•>#\s]+|\d{1,2}[.)]\s+)+""")
    private val mdLink = Regex("""\[([^\]]+)]\((https?://[^)\s]+)\)""")
    private val nothing = setOf("n/a", "na", "-", "—", "unknown", "none", "not sure", "not mentioned", "not specified", "not stated", "null", "?")

    private fun line(raw: String): Pair<String, String>? {
        val text = raw.trim().replace("**", "").replace("__", "").replace(bullet, "").replace("`", "").trim()
        val colon = text.indexOf(':')
        if (colon <= 0 || colon > 24) return null
        val key = text.substring(0, colon).trim().lowercase()
        val value = text.substring(colon + 1).trim().replace(mdLink) { it.groupValues[2].takeIf { _ -> key == "link" } ?: it.groupValues[1] }.trim().trim('"', '“', '”').trim()
        return key to if (value.lowercase().trimEnd('.') in nothing) "" else value
    }

    /** One map for each [start] line and the lines after it. Blank values are left out. */
    fun blocks(answer: String, start: String): List<Map<String, String>> {
        val out = mutableListOf<MutableMap<String, String>>()
        answer.lines().forEach { raw ->
            val (key, value) = line(raw) ?: return@forEach
            if (key == start) out += mutableMapOf()
            val block = out.lastOrNull() ?: return@forEach
            if (value.isNotBlank() && key !in block) block[key] = value
        }
        return out.filter { !it[start].isNullOrBlank() }
    }
}
