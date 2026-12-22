package com.justtrack.app.domain

/** Questions made from saved chats, to take to an AI app. Only what you saved goes in: titles, notes and links. */
object ChatPrompts {
    data class Kept(val title: String, val notes: String, val url: String, val app: String)

    /** Starts where one chat stopped, in another app. */
    fun carryOn(chat: Kept): String = buildString {
        appendLine("I was talking about \"${chat.title}\" with ${chat.app}, and want to carry on here.")
        if (chat.notes.isNotBlank()) {
            appendLine()
            appendLine("What it came to so far:")
            appendLine(chat.notes.trim().take(1_500))
        }
        appendLine()
        appendLine("The chat is here, if you can open links: ${chat.url}")
        appendLine()
        append("Tell me in two lines what you understood, then ask me what I want to do next. If you can't open the link and the notes aren't enough, ask me for what's missing instead of guessing.")
    }

    /** One question over everything saved. The newest come first, as many as fit. */
    fun askAll(question: String, chats: List<Kept>): String = buildString {
        appendLine(question.trim())
        appendLine()
        appendLine("Answer from my saved chats below. Say which ones it came from, by title, and give me their links. If none of them has it, say so.")
        for ((n, c) in chats.withIndex()) {
            val one = "\n${n + 1}. ${c.title} (${c.app})\n${c.notes.trim().replace(Regex("\\s*\\n+\\s*"), " ").take(400)}\n${c.url}\n"
            if (length + one.length > 9_000) break
            append(one)
        }
    }.trim()
}
