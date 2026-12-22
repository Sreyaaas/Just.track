package com.justtrack.app.data.transfer

import android.content.Context
import android.util.Base64
import com.justtrack.app.data.local.ReturnsStore
import com.justtrack.app.data.local.SafeFile
import com.justtrack.app.domain.BillDrafts
import com.justtrack.app.domain.OnMe
import com.justtrack.app.domain.Returns
import com.justtrack.app.domain.Tickets
import com.justtrack.app.ui.onme.OnMeStore
import com.justtrack.app.ui.tickets.TicketStore
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Gathers what lives outside the database for a backup, and puts it back on a restore. */
object AppExtras {
    /** Goes up after a restore, for screens holding a copy of these files to read them again. */
    val restored = MutableStateFlow(0)

    private const val MAX_FILE = 4L * 1024 * 1024
    private const val MAX_ALL = 16L * 1024 * 1024

    /** Settings files worth taking along. Locks, passwords and "already told you" marks stay with the phone. */
    private val SETTINGS = listOf(
        "just_track_prefs", "just_track_drawer", "via_order", "just_track_card_reminders", "just_track_nudges",
        "just_track_recurring_ious", "bill_learn", "cards_ui", "metro_prefs", "just_track_pet", "side_income",
        "just_track_payments", "just_track_investing", "just_track_wish_links", "just_track_prompts",
    )

    /** About this phone rather than you: the app lock, and when this phone last backed up. */
    private val STAYS = setOf("biometric_lock", "last_auto_backup_epoch_day", "auto_backup_enabled", "core_defaults_v2", "whats_new_seen")

    fun draftsFile(context: Context) = File(File(context.filesDir, "bills").apply { mkdirs() }, "drafts.json")
    private fun ticketDir(context: Context) = File(context.filesDir, "tickets").apply { mkdirs() }

    suspend fun collect(context: Context): BackupExtras = withContext(Dispatchers.IO) {
        val tickets = TicketStore.flow(context).value.orEmpty()
        var room = MAX_ALL
        // The newest tickets' own files first, up to a size the backup stays easy to save and send at.
        val files = tickets.sortedByDescending { it.startDay ?: Long.MAX_VALUE }.map { it.original }.filter { it.isNotBlank() }.distinct().mapNotNull { name ->
            val f = File(ticketDir(context), name)
            val size = f.length()
            if (!f.exists() || size > MAX_FILE || size > room) return@mapNotNull null
            runCatching { name to Base64.encodeToString(f.readBytes(), Base64.NO_WRAP) }.getOrNull()?.also { room -= size }
        }.toMap()
        BackupExtras(
            tickets = Tickets.encode(tickets),
            onMe = OnMe.encode(OnMeStore.all(context)),
            returns = Returns.encode(ReturnsStore.read(context)),
            billDrafts = BillDrafts.encode(SafeFile.read(draftsFile(context), emptyList()) { BillDrafts.decodeOrNull(it) }),
            ticketFiles = files,
            settings = SETTINGS.associateWith { file ->
                context.getSharedPreferences(file, Context.MODE_PRIVATE).all
                    .filterKeys { file != "just_track_prefs" || it !in STAYS }
                    .mapNotNull { (key, value) -> pack(value)?.let { key to it } }.toMap()
            }.filterValues { it.isNotEmpty() },
        )
    }

    /** [extras] already points at the restored entries. Each part is on its own, so one bad part doesn't lose the rest. */
    suspend fun restore(context: Context, extras: BackupExtras) = withContext(Dispatchers.IO) {
        extras.ticketFiles.forEach { (name, bytes) ->
            // Only a plain file name: nothing in a backup file may write outside the tickets folder.
            if (name.isBlank() || name != File(name).name || name.startsWith(".")) return@forEach
            runCatching { File(ticketDir(context), name).writeBytes(Base64.decode(bytes, Base64.NO_WRAP)) }
        }
        extras.tickets?.let(Tickets::decodeOrNull)?.let { TicketStore.save(context, it) }
        extras.onMe?.let(OnMe::decodeOrNull)?.let { OnMeStore.save(context, it) }
        extras.returns?.let(Returns::decodeOrNull)?.let { ReturnsStore.write(context, it) }
        extras.billDrafts?.let(BillDrafts::decodeOrNull)?.let { SafeFile.write(draftsFile(context), BillDrafts.encode(it)) }
        extras.settings.filterKeys { it in SETTINGS }.forEach { (file, values) ->
            runCatching {
                val edit = context.getSharedPreferences(file, Context.MODE_PRIVATE).edit()
                values.forEach { (key, value) ->
                    if (file == "just_track_prefs" && key in STAYS) return@forEach
                    val v = value.drop(2)
                    when (value.take(2)) {
                        "b:" -> edit.putBoolean(key, v == "true")
                        "i:" -> v.toIntOrNull()?.let { edit.putInt(key, it) }
                        "l:" -> v.toLongOrNull()?.let { edit.putLong(key, it) }
                        "f:" -> v.toFloatOrNull()?.let { edit.putFloat(key, it) }
                        "s:" -> edit.putString(key, v)
                        "S:" -> edit.putStringSet(key, Json.decodeFromString<List<String>>(v).toSet())
                    }
                }
                edit.commit()
            }
        }
        com.justtrack.app.data.local.LiquidStore.reload(context)
        restored.value++
    }

    private fun pack(value: Any?): String? = when (value) {
        is Boolean -> "b:$value"
        is Int -> "i:$value"
        is Long -> "l:$value"
        is Float -> "f:$value"
        is String -> "s:$value"
        is Set<*> -> "S:" + Json.encodeToString(value.filterIsInstance<String>())
        else -> null
    }
}
