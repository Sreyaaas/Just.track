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

    /** A time for one promise today. */
    data class Slot(val id: Long, val minute: Int, val why: String)

    private fun clock(minute: Int) = "${(minute / 60).toString().padStart(2, '0')}:${(minute % 60).toString().padStart(2, '0')}"

    fun planPrompt(items: List<OnMeItem>, fixed: String, today: String, nowMinute: Int): String = """
Plan the rest of my day. Today is $today and it's ${clock(nowMinute)} now. ${if (fixed.isNotBlank()) "Already fixed: ${fixed.trim().take(500)}. " else ""}Here is what I promised to do:
${items.mapIndexed { i, it -> "${i + 1}. ${it.what}" + (if (it.who.isNotBlank()) " (for ${it.who})" else "") + (it.dueMinute?.let { m -> ", by ${clock(m)}" } ?: "") }.joinToString("\n")}

Put quick ones and ones other people wait on first, keep things of a kind together, and leave time to eat. Nothing after 22:00. If it can't all fit, leave out what matters least. Reply with ONLY these lines for each one, in exactly this form, with an empty line between them:
Number: its number from my list
At: HH:MM, 24 hour
Why: under 8 words
""".trim()

    fun readPlan(answer: String, items: List<OnMeItem>): List<Slot> = AiLines.blocks(answer, "number").mapNotNull { m ->
        val item = Regex("\\d+").find(m.getValue("number"))?.value?.toIntOrNull()?.let { items.getOrNull(it - 1) } ?: return@mapNotNull null
        val at = Regex("""(\d{1,2}):(\d{2})""").find(m["at"].orEmpty()) ?: return@mapNotNull null
        val minute = at.groupValues[1].toInt() * 60 + at.groupValues[2].toInt()
        if (minute !in 0 until 24 * 60 || at.groupValues[2].toInt() > 59) null else Slot(item.id, minute, m["why"].orEmpty().take(80))
    }.distinctBy { it.id }

    fun stepsPrompt(item: OnMeItem): String = """
Break this into the smallest useful steps, in order, so I can start right away: "${item.what.trim()}"${if (item.who.isNotBlank()) ". It's for ${item.who}" else ""}${if (item.link.isNotBlank()) ". It's done here: ${item.link}" else ""}${if (item.note.isNotBlank()) ". What I know: ${item.note.trim().take(600)}" else ""}.
Include anything I'd need to have ready, like documents or details. 3 to 7 steps, each under 10 words, starting with a verb. Reply with ONLY one line for each step, in exactly this form:
Step: the step
""".trim()

    fun readSteps(answer: String): List<OnMeStep> = AiLines.blocks(answer, "step").map { OnMeStep(it.getValue("step").trimEnd('.').take(120)) }.take(12)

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
