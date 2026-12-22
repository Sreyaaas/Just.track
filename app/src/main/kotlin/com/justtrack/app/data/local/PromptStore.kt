package com.justtrack.app.data.local

import android.content.Context
import com.justtrack.app.domain.PromptTemplate
import com.justtrack.app.domain.Prompts

/** Your own prompts, how often each is used, and answers that stay the same, like what you eat. On this phone only. */
object PromptStore {
    private const val FILE = "just_track_prompts"
    private const val MINE = "mine"

    /** Answers worth keeping for next time. */
    private val stays = setOf("What I eat", "How many people", "City", "Starting from", "Language", "About me")

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun mine(context: Context): List<PromptTemplate> = Prompts.decode(prefs(context).getString(MINE, null))

    fun save(context: Context, prompt: PromptTemplate): List<PromptTemplate> {
        val now = mine(context)
        val next = if (now.any { it.id == prompt.id }) now.map { if (it.id == prompt.id) prompt else it } else now + prompt
        prefs(context).edit().putString(MINE, Prompts.encode(next)).apply()
        return next
    }

    fun delete(context: Context, id: String): List<PromptTemplate> {
        val next = mine(context).filter { it.id != id }
        prefs(context).edit().putString(MINE, Prompts.encode(next)).remove("used_$id").apply()
        return next
    }

    fun used(context: Context): Map<String, Int> =
        prefs(context).all.mapNotNull { (k, v) -> if (k.startsWith("used_") && v is Int) k.removePrefix("used_") to v else null }.toMap()

    fun answers(context: Context): Map<String, String> = stays.mapNotNull { name -> prefs(context).getString("answer_$name", null)?.let { name to it } }.toMap()

    fun asked(context: Context, id: String, answers: Map<String, String>) {
        val p = prefs(context)
        p.edit().apply {
            putInt("used_$id", p.getInt("used_$id", 0) + 1)
            answers.forEach { (name, said) -> if (name in stays && said.isNotBlank()) putString("answer_$name", said) }
        }.apply()
    }
}
