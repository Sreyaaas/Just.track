package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A trip sent from one phone to another. Each phone stores a trip from its owner's point of view
 * ("paid by me" has no name), so the file names everyone, including the sender, and the
 * receiver turns it back into "me" when importing.
 */
@Serializable
data class TripShareFile(
    val format: String = FORMAT,
    val version: Int = 1,
    val senderName: String,
    val trip: SharedTrip,
    val expenses: List<SharedExpense>,
) {
    companion object {
        const val FORMAT = "just.track trip"
    }
}

@Serializable
data class SharedTrip(
    val name: String,
    val startEpochDay: Long? = null,
    val endEpochDay: Long? = null,
    val members: List<String> = emptyList(),
)

/**
 * One expense. [key] is the creation time on the phone that first logged it, which stays the
 * same on every phone it is copied to. [shares] holds what each person other than the payer owes
 * the payer for it, as far as the sending phone knows.
 */
@Serializable
data class SharedExpense(
    val key: Long,
    val dateEpochDay: Long,
    val totalMinor: Long,
    val currency: String,
    val category: String? = null,
    val note: String = "",
    val paidBy: String,
    val shares: Map<String, Long> = emptyMap(),
)

enum class ImportStatus {
    /** Not on this phone yet. */
    NEW,

    /** On this phone, but the payer has changed it since. */
    UPDATED,

    /** A different entry with the same day and amount is already in the trip, probably logged twice. */
    MAYBE_DUPLICATE,

    /** Already here and unchanged, or a record you own. */
    ALREADY_HERE,

    /** Between other people; nothing you paid or owe. */
    NOT_YOURS,
}

data class ImportItem(
    val expense: SharedExpense,
    val status: ImportStatus,
    val localId: Long? = null,
) {
    /** Ticked in the preview by default. */
    val suggested: Boolean get() = status == ImportStatus.NEW || status == ImportStatus.UPDATED
    val selectable: Boolean get() = status == ImportStatus.NEW || status == ImportStatus.UPDATED || status == ImportStatus.MAYBE_DUPLICATE
}

/** The parts of a transaction that depend on who is looking at it. */
data class LocalSplit(
    val amountMinor: Long,
    val tripPaidBy: String?,
    val tripSplitWith: String?,
    val tripSplitShares: String?,
    val tripOwedMinor: Long,
)

object TripShare {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun encode(file: TripShareFile): String = json.encodeToString(TripShareFile.serializer(), file)

    /** Null when the text is not a trip file. */
    fun decodeOrNull(raw: String): TripShareFile? = runCatching {
        json.decodeFromString(TripShareFile.serializer(), raw).takeIf { it.format == TripShareFile.FORMAT && it.version <= 1 }
    }.getOrNull()

    private fun same(a: String?, b: String?) = a != null && b != null && a.trim().equals(b.trim(), ignoreCase = true)

    fun members(csv: String): List<String> =
        csv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

    /** What this phone knows about each trip expense, written from [senderName]'s side. */
    fun export(
        senderName: String,
        trip: TripEntity,
        transactions: List<TransactionEntity>,
        categoryName: (Long?) -> String?,
    ): TripShareFile {
        val me = senderName.trim()
        val expenses = transactions
            .filter { it.type == TransactionType.EXPENSE && same(it.tripTag, trip.name) }
            .mapNotNull { tx ->
                val total = tx.amountMinor + tx.tripSettledMinor
                if (total <= 0L) return@mapNotNull null
                val payer = tx.tripPaidBy?.trim()?.takeIf { it.isNotEmpty() }
                val shares: Map<String, Long> = if (payer == null) {
                    TripSettlementEngine.initialMemberShares(
                        type = tx.type,
                        tripOwedMinor = tx.tripOwedMinor,
                        tripSettledMinor = tx.tripSettledMinor,
                        tripSplitWith = tx.tripSplitWith,
                        tripSplitShares = tx.tripSplitShares,
                        tripPaidBy = null,
                    )
                } else {
                    val mine = tx.tripOwedMinor + tx.tripSettledMinor
                    if (mine > 0L) mapOf(me to mine) else emptyMap()
                }
                SharedExpense(
                    key = tx.createdAtMillis,
                    dateEpochDay = tx.dateEpochDay,
                    totalMinor = total,
                    currency = tx.currency,
                    category = categoryName(tx.categoryId),
                    note = tx.description,
                    paidBy = payer ?: me,
                    shares = shares.filterValues { it > 0L },
                )
            }
            .sortedWith(compareBy<SharedExpense> { it.dateEpochDay }.thenBy { it.key })
        val everyone = (members(trip.membersCsv) + me).distinctBy { it.lowercase() }
        return TripShareFile(
            senderName = me,
            trip = SharedTrip(trip.name, trip.startDateEpochDay, trip.endDateEpochDay, everyone),
            expenses = expenses,
        )
    }

    /** The people in the file the receiver could be. */
    fun receiverChoices(file: TripShareFile): List<String> =
        (file.trip.members + file.expenses.flatMap { it.shares.keys + it.paidBy })
            .map { it.trim() }
            .filter { it.isNotEmpty() && !same(it, file.senderName) }
            .distinctBy { it.lowercase() }

    /** How an expense looks on the phone of [me]. Null when it doesn't involve them. */
    fun toLocal(expense: SharedExpense, me: String): LocalSplit? {
        if (same(expense.paidBy, me)) {
            val owedToMe = expense.shares.filterKeys { !same(it, me) }.filterValues { it > 0L }
            return LocalSplit(
                amountMinor = expense.totalMinor,
                tripPaidBy = null,
                tripSplitWith = owedToMe.keys.joinToString(",").takeIf { it.isNotEmpty() },
                tripSplitShares = TripSplitCodec.encodeShares(owedToMe),
                tripOwedMinor = owedToMe.values.sum(),
            )
        }
        val myShare = expense.shares.entries.firstOrNull { same(it.key, me) }?.value ?: 0L
        if (myShare <= 0L) return null
        return LocalSplit(
            amountMinor = expense.totalMinor,
            tripPaidBy = expense.paidBy.trim(),
            tripSplitWith = expense.paidBy.trim(),
            tripSplitShares = null,
            tripOwedMinor = myShare.coerceAtMost(expense.totalMinor),
        )
    }

    /**
     * Sorts each incoming expense against what this phone already has for the trip.
     * The payer's record wins: an entry you paid is never overwritten by someone else's copy,
     * and entries with settlements recorded on this phone are left alone.
     */
    fun plan(
        file: TripShareFile,
        me: String,
        local: List<TransactionEntity>,
        categoryName: (Long?) -> String?,
    ): List<ImportItem> {
        val tripRows = local.filter { it.type == TransactionType.EXPENSE }
        val byKey = tripRows.associateBy { it.createdAtMillis }
        return file.expenses.map { exp ->
            val split = toLocal(exp, me)
            val existing = byKey[exp.key]
            when {
                split == null -> ImportItem(exp, ImportStatus.NOT_YOURS)
                existing != null -> {
                    val payerOwnsIt = same(exp.paidBy, file.senderName) && same(existing.tripPaidBy, exp.paidBy)
                    val changed = existing.amountMinor != split.amountMinor ||
                        existing.tripOwedMinor != split.tripOwedMinor ||
                        existing.dateEpochDay != exp.dateEpochDay ||
                        existing.description != exp.note.trim() ||
                        !sameCategory(categoryName(existing.categoryId), exp.category)
                    if (payerOwnsIt && changed && existing.tripSettledMinor == 0L) {
                        ImportItem(exp, ImportStatus.UPDATED, existing.id)
                    } else {
                        ImportItem(exp, ImportStatus.ALREADY_HERE, existing.id)
                    }
                }
                tripRows.any { it.dateEpochDay == exp.dateEpochDay && it.amountMinor + it.tripSettledMinor == exp.totalMinor } ->
                    ImportItem(exp, ImportStatus.MAYBE_DUPLICATE)
                else -> ImportItem(exp, ImportStatus.NEW)
            }
        }
    }

    private fun sameCategory(a: String?, b: String?): Boolean =
        (a.isNullOrBlank() && b.isNullOrBlank()) || same(a, b)

    /** Trip members as the receiver sees them: everyone in the file except themselves. */
    fun membersFor(file: TripShareFile, me: String, existingCsv: String): String =
        (members(existingCsv) + file.trip.members + file.senderName)
            .filter { !same(it, me) }
            .distinctBy { it.lowercase() }
            .joinToString(",")
}
