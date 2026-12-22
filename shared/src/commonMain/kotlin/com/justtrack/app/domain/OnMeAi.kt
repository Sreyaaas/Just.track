package com.justtrack.app.domain

/** Finds the promises in a long chat with an AI's help, and reads its answer back. */
object OnMeAi {
    fun prompt(chat: String, today: String): String = """
Read this chat and list every promise that is still open: things I said I'd do or was asked to do, and things other people said they'd do for me. I'm the one sharing this chat. Today is $today. Skip small talk and anything already done. Reply with ONLY these lines for each one, in exactly this form, with an empty line between them. Leave a value empty if the chat doesn't say.
Promise: what has to be done, starting with a verb, under 12 words
Who: the other person's first name
Whose: me or them
By: YYYY-MM-DD
Time: HH:MM, 24 hour
Link: 

The chat:
${chat.trim().take(8000)}
""".trim()

    fun read(answer: String): List<OnMeDraft> = AiLines.blocks(answer, "promise").map { m ->
        val time = Regex("""(\d{1,2}):(\d{2})""").find(m["time"].orEmpty())?.let { it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt() }?.takeIf { it in 0 until 24 * 60 }
        val day = JobAi.day(m["by"].orEmpty())
        OnMeDraft(
            what = m.getValue("promise").trimEnd('.').take(160).replaceFirstChar { it.uppercase() },
            who = m["who"].orEmpty().take(60),
            way = if (m["whose"].orEmpty().lowercase().let { it.startsWith("them") || it.startsWith("their") || it.startsWith("they") }) OnMeWay.ON_THEM else OnMeWay.ON_ME,
            dueDay = day,
            dueMinute = time.takeIf { day != null },
            link = m["link"].orEmpty().takeIf { it.startsWith("http") }.orEmpty(),
        )
    }
}
