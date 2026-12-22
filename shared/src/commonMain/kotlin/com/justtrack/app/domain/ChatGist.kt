package com.justtrack.app.domain

/** What a saved chat came to, written by the chat itself: a short gist, a topic and the things left to do. */
data class ChatGist(val gist: String, val topic: String = "", val todos: List<String> = emptyList()) {

    /** [notes] with the gist on top. What was written there stays; the same gist twice doesn't. */
    fun into(notes: String): String {
        val tag = topic.takeIf { it.isNotBlank() && it !in topicsIn(notes) }?.let { "#$it" }
        val top = listOfNotNull(gist.takeIf { it !in notes }, tag).joinToString(" ")
        return listOf(top, notes.trim()).filter { it.isNotBlank() }.joinToString("\n\n")
    }

    companion object {
        val prompt: String = """
Look back over this whole chat and sum it up, so I don't have to read it again. Reply with ONLY these lines, in exactly this form:
Gist: what we settled on, in two or three short sentences. Keep names, numbers and dates
Topic: one word, like travel, money, health, work, home or study
Todo: one thing I still have to do, under 12 words
Give each thing to do its own Todo line, at most 10. Leave Todo out if there is nothing left to do.
""".trim()

        fun read(answer: String): ChatGist? {
            // The prompt itself, still on the clipboard, isn't an answer.
            if (answer.trim() == prompt) return null
            val top = AiLines.blocks(answer, "gist").firstOrNull() ?: return null
            val todos = AiLines.blocks(answer, "todo").mapNotNull { it["todo"]?.trimEnd('.')?.take(120) }.distinctBy { it.lowercase() }.take(10)
            val topic = top["topic"].orEmpty().trim(' ', '.', '#').substringBefore(' ').substringBefore(',').lowercase()
            return ChatGist(top.getValue("gist").take(600), topic.takeIf { tag.matches("#$it") }.orEmpty(), todos)
        }

        private val tag = Regex("""(?<![\w/])#(\p{L}[\p{L}\d_-]{0,30})""")

        /** The #topics written in a chat's note. */
        fun topicsIn(notes: String): List<String> = tag.findAll(notes).map { it.groupValues[1].lowercase() }.distinct().toList()
    }
}
