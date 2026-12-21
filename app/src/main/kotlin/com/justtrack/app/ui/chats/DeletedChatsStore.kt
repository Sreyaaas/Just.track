package com.justtrack.app.ui.chats

import android.content.Context
import com.justtrack.app.data.local.SavedChatEntity
import org.json.JSONArray
import org.json.JSONObject

internal data class DeletedChatRecord(
    val chat: SavedChatEntity,
    val deletedAtMillis: Long,
)

/**
 * Keeps recently deleted saved chats locally (no database migration needed) so they can be
 * restored from the discreet "Recently deleted" menu in Saved chats.
 */
internal object DeletedChatsStore {
    private const val FILE = "deleted_saved_chats"
    private const val KEY = "items"
    private const val MAX_ITEMS = 50

    fun load(context: Context): List<DeletedChatRecord> {
        val raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val url = o.optString("url")
                    if (url.isBlank()) continue
                    val chat = SavedChatEntity(
                        id = 0L, // Restore as a fresh row so it never collides with reused IDs.
                        title = o.optString("title", "Chat"),
                        url = url,
                        notes = o.optString("notes", ""),
                        isPinned = o.optBoolean("isPinned", false),
                        remindAtMillis = o.optLong("remindAtMillis", -1L).takeIf { it > 0L },
                        remindedAtMillis = null,
                        createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                        lastOpenedAtMillis = o.optLong("lastOpenedAtMillis", -1L).takeIf { it > 0L },
                    )
                    add(DeletedChatRecord(chat, o.optLong("deletedAtMillis", System.currentTimeMillis())))
                }
            }.sortedByDescending { it.deletedAtMillis }
        }.getOrDefault(emptyList())
    }

    fun record(context: Context, chat: SavedChatEntity): List<DeletedChatRecord> {
        val now = System.currentTimeMillis()
        val existing = load(context).filterNot { it.chat.url == chat.url && it.chat.title == chat.title }
        val updated = (listOf(DeletedChatRecord(chat.copy(id = 0L), now)) + existing).take(MAX_ITEMS)
        save(context, updated)
        return updated
    }

    fun remove(context: Context, record: DeletedChatRecord): List<DeletedChatRecord> {
        val updated = load(context).filterNot { it.deletedAtMillis == record.deletedAtMillis && it.chat.url == record.chat.url }
        save(context, updated)
        return updated
    }

    fun removeMatching(context: Context, chat: SavedChatEntity): List<DeletedChatRecord> {
        val updated = load(context).filterNot { it.chat.url == chat.url && it.chat.title == chat.title }
        save(context, updated)
        return updated
    }

    fun clear(context: Context): List<DeletedChatRecord> {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().remove(KEY).apply()
        return emptyList()
    }

    private fun save(context: Context, items: List<DeletedChatRecord>) {
        val arr = JSONArray()
        items.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("title", r.chat.title)
                    put("url", r.chat.url)
                    put("notes", r.chat.notes)
                    put("isPinned", r.chat.isPinned)
                    r.chat.remindAtMillis?.let { put("remindAtMillis", it) }
                    put("createdAtMillis", r.chat.createdAtMillis)
                    r.chat.lastOpenedAtMillis?.let { put("lastOpenedAtMillis", it) }
                    put("deletedAtMillis", r.deletedAtMillis)
                },
            )
        }
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}
