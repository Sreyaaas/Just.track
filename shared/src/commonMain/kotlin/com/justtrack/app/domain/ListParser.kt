package com.justtrack.app.domain

/**
 * Turns pasted text (a WhatsApp message, a note, a numbered list) into list items:
 * drops chat timestamps and names, bullets and numbers, filler like "bro get these" or
 * "ok thanks", and splits on new lines, commas and "and". Amounts like "2 towels" stay.
 */
object ListParser {
    private val chatPrefix = Regex(
        """^\[?\d{1,2}[/.-]\d{1,2}(?:[/.-]\d{2,4})?,?\s+\d{1,2}:\d{2}(?::\d{2})?\s*(?:[ap]\.?m\.?)?\]?\s*(?:-\s*)?[^:]{1,40}?:\s*""",
        RegexOption.IGNORE_CASE,
    )
    private val bullet = Regex("""^\s*(?:[-*•·●▪◦➤►→>✓✔☐☑✅❌🔹🔸▫️]+|\[\s?[xX]?\s?]|\(?\d{1,2}[.)]|\(?[a-hA-H][.)](?=\s))\s*""")
    private val link = Regex("""https?://\S+""")
    private val splitter = Regex("""\s*(?:[,;|]|\s&\s|\s\+\s|\band\b|\balso\b|\bplus\b)\s*""", RegexOption.IGNORE_CASE)

    /** Words that only lead into the list. */
    private val leadWords = setOf(
        "bro", "da", "dude", "machan", "macha", "yaar", "hey", "hi", "hello", "pls", "plz", "please", "can", "could", "you",
        "u", "get", "buy", "bring", "grab", "pick", "up", "need", "needs", "we", "i", "also", "and", "some", "these", "this",
        "the", "following", "things", "items", "stuff", "list", "for", "to", "from", "of", "us", "me", "want", "wanted",
        "dont", "don't", "forget", "remember", "just", "ok", "okay", "so", "then", "too",
    )
    private val fillerOnly = setOf(
        "ok", "okay", "k", "kk", "thanks", "thank you", "thanku", "thx", "ty", "done", "yes", "no", "yeah", "yep", "hmm",
        "lol", "haha", "sure", "fine", "cool", "nice", "great", "that's it", "thats it", "that's all", "thats all",
        "<media omitted>", "image omitted", "this message was deleted", "you deleted this message", "pls", "please",
    )
    private val tailWords = setOf("pls", "plz", "please", "too", "also", "thanks", "thx", "bro", "da", "ok")

    fun parse(text: String): List<String> {
        val out = LinkedHashMap<String, String>()
        for (raw in text.lines()) {
            var line = chatPrefix.replace(raw.trim(), "").trim()
            if (line.isEmpty()) continue
            // "Bro get these: a, b": what's before the colon only leads in.
            val colon = line.indexOf(':')
            if (colon in 1..60 && !line.startsWith("http")) {
                val before = line.substring(0, colon).lowercase().split(Regex("\\s+"))
                if (before.any { it in leadWords }) line = line.substring(colon + 1).trim()
            }
            val links = link.findAll(line).map { it.value }.toList()
            var rest = link.replace(line, " ")
            rest = bullet.replace(rest, "")
            for (part in rest.split(splitter)) {
                val item = clean(part) ?: continue
                if (item.lowercase() !in out) out[item.lowercase()] = item
            }
            links.forEach { if (it !in out) out[it] = it }
        }
        return out.values.toList()
    }

    private fun clean(part: String): String? {
        var s = bullet.replace(part.trim(), "").trim().trim('.', '!', '?', ',', '-', ':', '"', '\'').trim()
        if (s.lowercase() in fillerOnly) return null
        // Only emoji or punctuation.
        if (s.none { it.isLetterOrDigit() }) return null
        var words = s.split(Regex("\\s+"))
        while (words.size > 1 && words.first().lowercase().trim(',', '.', '!') in leadWords) words = words.drop(1)
        while (words.size > 1 && words.last().lowercase().trim(',', '.', '!') in tailWords) words = words.dropLast(1)
        s = words.joinToString(" ").trim().trimEnd('.', '!', ',')
        // Trailing emoji.
        s = s.trimEnd { !it.isLetterOrDigit() && it != ')' }.trim()
        // "for goa get these" leads into the list below it.
        if (words.last().lowercase() in setOf("these", "this", "following", "below", "list", "things", "stuff", "items") && words.any { it.lowercase() in setOf("get", "buy", "bring", "need", "these", "following") }) return null
        if (s.length < 2 || s.lowercase() in fillerOnly || s.lowercase() in leadWords) return null
        return s.replaceFirstChar { it.uppercase() }
    }
}
