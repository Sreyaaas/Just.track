package com.justtrack.app.data.transfer

import com.justtrack.app.domain.BillDrafts
import com.justtrack.app.domain.CategoryBudgetCodec
import com.justtrack.app.domain.Returns
import com.justtrack.app.domain.Tickets
import kotlinx.serialization.Serializable

/**
 * What the app keeps outside its database, for the backup file: tickets, promises, returns and scanned bills as
 * their own JSON, the ticket screenshots and PDFs, and the settings. Null parts weren't in the backup.
 */
@Serializable
data class BackupExtras(
    val tickets: String? = null,
    val onMe: String? = null,
    val returns: String? = null,
    val billDrafts: String? = null,
    /** File name to its bytes in base64. */
    val ticketFiles: Map<String, String> = emptyMap(),
    /** Settings file to its keys; each value starts with its type ("b:true", "l:42"). */
    val settings: Map<String, Map<String, String>> = emptyMap(),
) {
    /** The same, pointing at the new numbers a restore gave everything. Links to things that didn't come back are dropped. */
    fun remapped(ids: RestoredIds): BackupExtras = copy(
        tickets = tickets?.let { text ->
            Tickets.decodeOrNull(text)?.let { list -> Tickets.encode(list.map { it.copy(tripId = it.tripId?.let(ids.trips::get)) }) }
        },
        returns = returns?.let { text ->
            Returns.decodeOrNull(text)?.let { list ->
                Returns.encode(
                    list.map {
                        it.copy(
                            refundTxId = it.refundTxId?.let(ids.transactions::get),
                            sourceTxId = it.sourceTxId?.let(ids.transactions::get),
                            accountId = it.accountId?.let(ids.accounts::get),
                            heldTxIds = it.heldTxIds.mapNotNull(ids.transactions::get),
                        )
                    },
                )
            }
        },
        billDrafts = billDrafts?.let { text ->
            BillDrafts.decodeOrNull(text)?.let { list ->
                BillDrafts.encode(
                    list.map { draft ->
                        draft.copy(
                            accountId = draft.accountId?.let(ids.accounts::get),
                            items = draft.items.map { it.copy(categoryId = it.categoryId?.let(ids.categories::get)) },
                            // A logged bill stays logged even when its entries are gone, so it isn't offered again.
                            loggedIds = if (draft.loggedIds.isEmpty()) emptyList() else draft.loggedIds.mapNotNull(ids.transactions::get).ifEmpty { listOf(GONE) },
                        )
                    },
                )
            }
        },
        settings = settings.mapValues { (file, values) -> values.mapNotNull { (key, value) -> remapSetting(file, key, value, ids)?.let { key to it } }.toMap() },
    )

    private fun remapSetting(file: String, key: String, value: String, ids: RestoredIds): String? {
        fun long(map: Map<Long, Long>) = value.removePrefix("l:").toLongOrNull()?.let(map::get)?.let { "l:$it" }
        return when {
            file == "just_track_prefs" && key == "category_budgets" ->
                "s:" + CategoryBudgetCodec.encode(CategoryBudgetCodec.decode(value.removePrefix("s:")).mapNotNull { (id, amount) -> ids.categories[id]?.let { it to amount } }.toMap())
            file == "just_track_prefs" && key == "widget_account_id" -> long(ids.accounts)
            file == "bill_learn" && key.startsWith("item:") -> long(ids.categories)
            file == "bill_learn" && key.startsWith("shop:") -> long(ids.accounts)
            else -> value
        }
    }

    companion object {
        /** Stands for an entry that no longer exists. */
        const val GONE = -1L
    }
}

/** Old number to new, for what a restore puts in again. */
data class RestoredIds(
    val accounts: Map<Long, Long> = emptyMap(),
    val categories: Map<Long, Long> = emptyMap(),
    val transactions: Map<Long, Long> = emptyMap(),
    val trips: Map<Long, Long> = emptyMap(),
)
