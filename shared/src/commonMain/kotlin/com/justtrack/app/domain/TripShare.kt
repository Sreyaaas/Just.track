package com.justtrack.app.domain

import com.justtrack.app.data.TripExtras
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.data.local.TripPaymentEntity
import com.justtrack.app.data.local.nowMillis
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A trip sent from one phone to another. Each phone stores a trip from its owner's point of view
 * ("paid by me" has no name), so the file names everyone, including the sender, and the
 * receiver turns it back into "me" when importing.
 *
 * Version 2 has everyone's shares, payments, and what was deleted. Older apps refuse it.
 */
@Serializable
data class TripShareFile(
    val format: String = FORMAT,
    val version: Int = VERSION,
    val senderName: String,
    val trip: SharedTrip,
    val expenses: List<SharedExpense>,
    val payments: List<SharedPayment> = emptyList(),
    val deletedExpenses: List<SharedDeletion> = emptyList(),
    val deletedPayments: List<SharedDeletion> = emptyList(),
    /** Tickets sent along, as [Tickets] writes them. Text, so one that can't be read never stops the trip; older apps skip it. */
    val tickets: String? = null,
) {
    fun ticketList(): List<Ticket> = tickets?.let { Tickets.decode(it) }.orEmpty().distinctBy { it.id }

    companion object {
        const val FORMAT = "just.track trip"
        const val VERSION = 2
    }
}

@Serializable
data class SharedTrip(
    val name: String,
    val startEpochDay: Long? = null,
    val endEpochDay: Long? = null,
    val members: List<String> = emptyList(),
    /** The cover picked for it, so it looks the same on every phone. */
    val cover: String? = null,
)

/**
 * One expense. [key] is the creation time on the phone that first logged it, which stays the
 * same on every phone it is copied to. [shares] holds what each person's part of it is, the
 * payer's too. It adds up to less than the total when the sending phone doesn't know them all.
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
    /** When it was last changed, if that is known. */
    val editedAtMillis: Long? = null,
    /** Whether it came out of the trip's cash, when someone said so. Older apps skip it. */
    val cash: Boolean? = null,
) {
    val knowsEveryone: Boolean get() = shares.values.sum() == totalMinor

    fun shareOf(name: String): Long? = shares.entries.firstOrNull { it.key.trim().equals(name.trim(), ignoreCase = true) }?.value
}

/** One person paying another. [onBills] ones are kept on the payee's bills, and only they can change them. */
@Serializable
data class SharedPayment(
    val key: Long,
    val from: String,
    val to: String,
    val amountMinor: Long,
    val currency: String,
    val dateEpochDay: Long,
    val note: String = "",
    val onBills: Boolean = false,
)

@Serializable
data class SharedDeletion(val key: Long, val atMillis: Long)

enum class ImportStatus {
    /** Not on this phone yet. */
    NEW,

    /** On this phone, but different. */
    UPDATED,

    /** On this phone, and deleted on the other one. */
    DELETED,

    /** You deleted it here, and the other phone still has it. */
    DELETED_HERE,

    /** A different entry that looks the same is already in the trip, probably logged twice. */
    MAYBE_DUPLICATE,

    /** Different, but paid back here in a way the change doesn't fit. */
    KEPT,

    /** Already here and the same. */
    ALREADY_HERE,
}

data class ImportItem(
    /** For a payment, its amount, day and payer with a line saying who was paid. For a deletion, the copy on this phone. */
    val expense: SharedExpense,
    val status: ImportStatus,
    val localId: Long? = null,
    /** Ticked in the preview by default. */
    val suggested: Boolean = status == ImportStatus.NEW,
    val payment: SharedPayment? = null,
    /** This phone's copy, when it is different. */
    val was: SharedExpense? = null,
    /** Would be ticked, but it's part of so many changes at once that you're asked first. */
    val held: Boolean = false,
) {
    val selectable: Boolean get() = status != ImportStatus.ALREADY_HERE && status != ImportStatus.KEPT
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

    /** A trip ready to send, with [tickets] added to it. */
    fun withTickets(contents: String, tickets: List<Ticket>): String =
        if (tickets.isEmpty() || contents.isBlank()) contents
        else encode(json.decodeFromString(TripShareFile.serializer(), contents).copy(tickets = Tickets.encode(tickets)))

    /** Null when the text is not a trip file, or is from a newer app. */
    fun decodeOrNull(raw: String): TripShareFile? = runCatching {
        json.decodeFromString(TripShareFile.serializer(), raw)
            .takeIf { it.format == TripShareFile.FORMAT && it.version <= TripShareFile.VERSION }
            ?.takeIf { it.trip.name.isNotBlank() && it.senderName.isNotBlank() }
            ?.let(::tidied)
            ?.let { file ->
                file.copy(
                    expenses = file.expenses
                        .filter { it.totalMinor in 1..MOST && it.paidBy.isNotBlank() && it.dateEpochDay in DAYS }
                        .distinctBy { it.key }
                        .map { exp -> exp.copy(shares = exp.shares.filterValues { it > 0L }) }
                        .map { if (file.version < 2) withPayersShare(it, file.senderName) else it },
                    payments = file.payments.filter { it.amountMinor in 1..MOST && it.from.isNotBlank() && it.to.isNotBlank() && (!same(it.from, it.to) || TripCash.isCash(it.note)) && it.dateEpochDay in DAYS }.distinctBy { it.key },
                )
            }
    }.getOrNull()

    /** Years 1900 to 2200. A date outside them can't be shown, so a damaged file can't stop the trip from opening. */
    private val DAYS = -25_567L..84_006L

    /** Ten trillion: more than any bill, and small enough that adding up can't overflow. */
    private const val MOST = 1_000_000_000_000_000L

    /** A name as it can be kept: commas and the like separate people on this phone. */
    private fun name(raw: String) = raw.replace(Regex("[,;=\n\r\t]"), " ").replace(Regex(" {2,}"), " ").trim().take(60)

    /** Names cleaned up the same way everywhere in the file, and shares that can't be right left out rather than believed. */
    private fun tidied(file: TripShareFile): TripShareFile = file.copy(
        senderName = name(file.senderName),
        trip = file.trip.copy(
            name = file.trip.name.trim(), members = file.trip.members.map(::name).filter { it.isNotEmpty() }.distinctBy { it.lowercase() },
            startEpochDay = file.trip.startEpochDay?.takeIf { it in DAYS }, endEpochDay = file.trip.endEpochDay?.takeIf { it in DAYS },
        ),
        expenses = file.expenses.map { exp ->
            val shares = linkedMapOf<String, Long>()
            exp.shares.forEach { (raw, minor) ->
                val n = name(raw)
                val key = shares.keys.firstOrNull { it.equals(n, ignoreCase = true) } ?: n
                if (n.isNotEmpty() && minor in 1..MOST) shares[key] = (shares[key] ?: 0L) + minor
            }
            exp.copy(paidBy = name(exp.paidBy), shares = if (shares.values.sum() > exp.totalMinor) emptyMap() else shares)
        },
        payments = file.payments.map { it.copy(from = name(it.from), to = name(it.to)) },
    )

    /** Version 1 left the payer out of the shares, and only knew everyone's on the sender's own bills. */
    private fun withPayersShare(exp: SharedExpense, sender: String): SharedExpense {
        val rest = exp.totalMinor - exp.shares.values.sum()
        return if (same(exp.paidBy, sender) && rest > 0L) exp.copy(shares = exp.shares + (exp.paidBy to rest)) else exp
    }

    private fun same(a: String?, b: String?) = a != null && b != null && a.trim().equals(b.trim(), ignoreCase = true)

    fun members(csv: String): List<String> =
        csv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

    /** A key for a payment that isn't a row of its own. Negative, so it can't be a creation time. */
    private fun derivedKey(vararg parts: Any): Long {
        var hash = -3750763034362895579L
        parts.joinToString("|").lowercase().encodeToByteArray().forEach { hash = (hash xor it.toLong()) * 1099511628211L }
        return -(hash and 0x3FFF_FFFF_FFFF_FFFFL) - 1L
    }

    private fun settledKey(trip: TripEntity, member: String) = derivedKey("settled", trip.createdAtMillis, member.trim())

    private fun paybackKey(income: TransactionEntity, member: String) = derivedKey("back", income.createdAtMillis, member.trim())

    /** The payments other phones have for an old payback entry logged as income. */
    fun paybackKeys(income: TransactionEntity): List<Long> =
        if (income.type == TransactionType.INCOME) members(income.tripSplitWith.orEmpty()).map { paybackKey(income, it) } else emptyList()

    /** An expense as everyone sees it. [me] is the name of this phone's owner. */
    fun shared(tx: TransactionEntity, me: String, category: String? = null, editedAtMillis: Long? = null): SharedExpense {
        val total = tx.amountMinor + tx.tripSettledMinor
        val payer = tx.tripPaidBy?.trim()?.takeIf { it.isNotEmpty() }
        val others = if (payer == null) {
            TripSettlementEngine.initialMemberShares(
                tx.type, tx.tripOwedMinor, tx.tripSettledMinor, tx.tripSplitWith, tx.tripSplitShares, null,
            )
        } else {
            TripSplitCodec.decodeShares(tx.tripSplitShares)
        }
        val mine = if (payer == null) total - others.values.sum() else tx.tripOwedMinor + tx.tripSettledMinor
        return SharedExpense(
            key = tx.createdAtMillis,
            dateEpochDay = tx.dateEpochDay,
            totalMinor = total,
            currency = tx.currency,
            category = category,
            note = tx.description,
            paidBy = payer ?: me,
            shares = (others + (me to mine)).filterValues { it > 0L },
            editedAtMillis = editedAtMillis,
        )
    }

    /** What this phone knows about the trip, written from [senderName]'s side. */
    fun export(
        senderName: String,
        trip: TripEntity,
        transactions: List<TransactionEntity>,
        categoryName: (Long?) -> String?,
        payments: List<TripPaymentEntity> = emptyList(),
        extras: TripExtras = TripExtras(),
        now: Long = nowMillis(),
    ): TripShareFile {
        val me = senderName.trim()
        val rows = transactions.filter { same(it.tripTag, trip.name) }
        val bills = rows.filter { it.type == TransactionType.EXPENSE && it.amountMinor + it.tripSettledMinor > 0L }
        val edited = extras.editedIn(trip.name)
        val cash = extras.cashBillsIn(trip.name)
        val expenses = bills
            .map { shared(it, me, categoryName(it.categoryId), edited[it.createdAtMillis]).copy(cash = cash[it.createdAtMillis]) }
            .sortedWith(compareBy<SharedExpense> { it.dateEpochDay }.thenBy { it.key })

        val own = payments.filter { same(it.tripName, trip.name) }.map {
            SharedPayment(it.createdAtMillis, it.fromName.ifEmpty { me }, it.toName.ifEmpty { me }, it.amountMinor, it.currency, it.dateEpochDay, it.note)
        }
        val settled = linkedMapOf<String, SharedPayment>()
        bills.filter { it.tripPaidBy.isNullOrBlank() }.forEach { bill ->
            TripSettlementEngine.settledMemberShares(bill.tripSettledShares).forEach { (member, minor) ->
                val sofar = settled[member.lowercase()]
                settled[member.lowercase()] = SharedPayment(
                    settledKey(trip, member), sofar?.from ?: member, me, minor + (sofar?.amountMinor ?: 0L), bill.currency,
                    maxOf(bill.dateEpochDay, sofar?.dateEpochDay ?: 0L), onBills = true,
                )
            }
        }
        val paybacks = rows.filter { it.type == TransactionType.INCOME }.flatMap { row ->
            val from = members(row.tripSplitWith.orEmpty())
            val back = if (row.tripOwedMinor > 0L) row.tripOwedMinor else row.amountMinor
            from.mapIndexed { i, member ->
                SharedPayment(
                    paybackKey(row, member), member, me, back / from.size + if (i == 0) back % from.size else 0L, row.currency,
                    row.dateEpochDay, row.description, onBills = true,
                )
            }
        }
        val allPayments = own + settled.values + paybacks.filter { it.amountMinor > 0L }

        val everyone = (members(trip.membersCsv) + me).distinctBy { it.lowercase() }
        // Nothing is paid back any more, in case the others still have an earlier payment for it.
        val undone = (everyone + bills.flatMap { members(it.tripSplitWith.orEmpty()) }).distinctBy { it.lowercase() }
            .filter { !same(it, me) && it.lowercase() !in settled }
            .map { SharedDeletion(settledKey(trip, it), now) }
        val expenseKeys = expenses.map { it.key }.toSet()
        val paymentKeys = allPayments.map { it.key }.toSet()
        return TripShareFile(
            senderName = me,
            trip = SharedTrip(trip.name, trip.startDateEpochDay, trip.endDateEpochDay, everyone, extras.coverOf(trip.name)),
            expenses = expenses,
            payments = allPayments,
            deletedExpenses = extras.deletedExpensesIn(trip.name).filterKeys { it !in expenseKeys }.map { SharedDeletion(it.key, it.value) },
            deletedPayments = undone +
                extras.deletedPaymentsIn(trip.name).filterKeys { it !in paymentKeys }.map { SharedDeletion(it.key, it.value) },
        )
    }

    /** The people in the file the receiver could be. */
    fun receiverChoices(file: TripShareFile): List<String> =
        (file.trip.members + file.expenses.flatMap { it.shares.keys + it.paidBy } + file.payments.flatMap { listOf(it.from, it.to) })
            .map { it.trim() }
            .filter { it.isNotEmpty() && !same(it, file.senderName) }
            .distinctBy { it.lowercase() }

    /** How an expense looks on the phone of [me]. */
    fun toLocal(expense: SharedExpense, me: String): LocalSplit {
        val others = expense.shares.filterKeys { !same(it, me) }.filterValues { it > 0L }
        val with = others.keys.joinToString(",").takeIf { it.isNotEmpty() }
        if (same(expense.paidBy, me)) {
            return LocalSplit(
                amountMinor = expense.totalMinor,
                tripPaidBy = null,
                tripSplitWith = with,
                tripSplitShares = TripSplitCodec.encodeShares(others),
                tripOwedMinor = others.values.sum(),
            )
        }
        return LocalSplit(
            amountMinor = expense.totalMinor,
            tripPaidBy = expense.paidBy.trim(),
            tripSplitWith = with ?: expense.paidBy.trim(),
            tripSplitShares = TripSplitCodec.encodeShares(others),
            tripOwedMinor = (expense.shareOf(me) ?: 0L).coerceAtMost(expense.totalMinor),
        )
    }

    /** [theirs] as it should be kept here: what this phone knows about the shares fills in what the file doesn't. */
    fun merged(theirs: SharedExpense, mine: SharedExpense?): SharedExpense {
        if (mine == null || theirs.knowsEveryone) return theirs
        val known = theirs.shares + mine.shares.filterKeys { theirs.shareOf(it) == null }
        return if (known.values.sum() <= theirs.totalMinor) theirs.copy(shares = known) else theirs
    }

    private fun sameShares(mine: SharedExpense, theirs: SharedExpense): Boolean = when {
        theirs.knowsEveryone -> mine.shares.size == theirs.shares.size && theirs.shares.all { mine.shareOf(it.key) == it.value }
        else -> theirs.shares.all { (name, minor) -> mine.shareOf(name).let { it == minor || (it == null && !mine.knowsEveryone) } }
    }

    private fun sameBill(mine: SharedExpense, theirs: SharedExpense): Boolean =
        mine.totalMinor == theirs.totalMinor && mine.dateEpochDay == theirs.dateEpochDay &&
            mine.note.trim() == theirs.note.trim() && same(mine.paidBy, theirs.paidBy) && (theirs.cash == null || theirs.cash == mine.cash)

    /** Takes what was paid back on [row] into account. Null when the new split is less than what was already paid back. */
    fun splitFor(theirs: SharedExpense, mine: SharedExpense?, row: TransactionEntity?, me: String): LocalSplit? {
        val split = toLocal(merged(theirs, mine), me)
        if (row == null || row.tripSettledMinor <= 0L) return split
        if (split.tripPaidBy != null) return null
        val shares = TripSplitCodec.decodeShares(split.tripSplitShares)
        val fits = TripSettlementEngine.settledMemberShares(row.tripSettledShares).all { (name, minor) ->
            (shares.entries.firstOrNull { same(it.key, name) }?.value ?: 0L) >= minor
        }
        if (!fits) return null
        return split.copy(amountMinor = split.amountMinor - row.tripSettledMinor, tripOwedMinor = split.tripOwedMinor - row.tripSettledMinor)
    }

    /** A payment shown as an expense in the preview. Its key can't be one of an expense. */
    private fun asLine(p: SharedPayment) = SharedExpense(
        key = p.key xor Long.MIN_VALUE, dateEpochDay = p.dateEpochDay, totalMinor = p.amountMinor, currency = p.currency,
        note = when {
            !TripCash.isCash(p.note) -> "${p.from} paid ${p.to}"
            same(p.from, p.to) -> if (TripCash.isBack(p.note)) "${p.from} kept trip cash" else "${p.from} put in trip cash"
            TripCash.isBack(p.note) -> "${p.from} gave ${p.to} trip cash back"
            else -> "${p.from} gave ${p.to} trip cash"
        },
        paidBy = p.from, shares = mapOf(p.to to p.amountMinor),
    )

    /**
     * Sorts everything in the file against what this phone has for the trip. Changes are ticked
     * only when the other phone's copy is clearly the newer one, and never for a bill you paid.
     */
    fun plan(
        file: TripShareFile,
        me: String,
        local: List<TransactionEntity>,
        categoryName: (Long?) -> String?,
        trip: TripEntity = TripEntity(name = file.trip.name, createdAtMillis = 0L),
        payments: List<TripPaymentEntity> = emptyList(),
        extras: TripExtras = TripExtras(),
        now: Long = nowMillis(),
    ): List<ImportItem> {
        val mine = export(me, trip, local, categoryName, payments, extras)
        val rows = local.filter { it.type == TransactionType.EXPENSE }.associateBy { it.createdAtMillis }
        val fileKeys = file.expenses.map { it.key }.toSet()
        val mineByKey = mine.expenses.associateBy { it.key }
        val deletedHere = extras.deletedExpensesIn(trip.name)
        fun stamp(e: SharedExpense) = e.editedAtMillis ?: e.key
        // A phone with its clock set ahead would win every time, so a change from the future proves nothing.
        fun believable(at: Long) = at <= now + CLOCK_SLACK

        val expenses = file.expenses.map { exp ->
            val here = mineByKey[exp.key]
            val row = rows[exp.key]
            val deletedAt = deletedHere[exp.key]
            when {
                here == null && deletedAt != null ->
                    ImportItem(exp, ImportStatus.DELETED_HERE, suggested = stamp(exp) > deletedAt && believable(stamp(exp)))
                here == null && mine.expenses.any { it.key !in fileKeys && it.dateEpochDay == exp.dateEpochDay && it.totalMinor == exp.totalMinor } ->
                    ImportItem(exp, ImportStatus.MAYBE_DUPLICATE)
                here == null -> ImportItem(exp, ImportStatus.NEW)
                sameBill(here, exp) && sameShares(here, exp) -> ImportItem(exp, ImportStatus.ALREADY_HERE, row?.id)
                splitFor(exp, here, row, me) == null -> ImportItem(exp, ImportStatus.KEPT, row?.id, was = here)
                else -> {
                    val fillsIn = !here.knowsEveryone && exp.knowsEveryone && sameBill(here, exp) && exp.shareOf(me) == here.shareOf(me)
                    val newer = if (exp.editedAtMillis != null) {
                        exp.editedAtMillis > stamp(here) && believable(exp.editedAtMillis)
                    } else {
                        // A payer's word on their own bill, when you haven't changed your copy.
                        same(exp.paidBy, file.senderName) && here.editedAtMillis == null && file.version < 2
                    }
                    val losesSharers = here.knowsEveryone && !exp.knowsEveryone
                    val yours = same(here.paidBy, me)
                    ImportItem(exp, ImportStatus.UPDATED, row?.id, suggested = fillsIn || (newer && !yours && !losesSharers), was = here)
                }
            }
        }
        val gone = file.deletedExpenses.filter { it.key !in fileKeys }.mapNotNull { deletion ->
            val here = mineByKey[deletion.key] ?: return@mapNotNull null
            val row = rows[deletion.key]
            val safe = stamp(here) <= deletion.atMillis && believable(deletion.atMillis) && !same(here.paidBy, me) && (row?.tripSettledMinor ?: 0L) == 0L
            ImportItem(here, ImportStatus.DELETED, row?.id, suggested = safe)
        }

        val rowsByKey = payments.associateBy { it.createdAtMillis }
        // Paybacks on bills you paid are yours to change, so another phone's copy of them says nothing new.
        val yours = (mine.payments.filter { it.onBills }.map { it.key } +
            (mine.trip.members + file.trip.members).map { settledKey(trip, it) }).toSet()
        val filePaymentKeys = file.payments.map { it.key }.toSet()
        val deletedPayments = extras.deletedPaymentsIn(trip.name)
        val paid = file.payments.map { p ->
            val row = rowsByKey[p.key]
            val here = mine.payments.firstOrNull { it.key == p.key }
            val fromPayee = same(p.to, file.senderName)
            when {
                p.key in yours -> ImportItem(asLine(p), ImportStatus.ALREADY_HERE, payment = p)
                row != null && here != null -> {
                    val unchanged = here.amountMinor == p.amountMinor && same(here.from, p.from) && same(here.to, p.to) &&
                        (p.onBills || here.dateEpochDay == p.dateEpochDay)
                    if (unchanged) {
                        ImportItem(asLine(p), ImportStatus.ALREADY_HERE, row.id, payment = p)
                    } else {
                        ImportItem(asLine(p), ImportStatus.UPDATED, row.id, suggested = fromPayee, payment = p, was = asLine(here))
                    }
                }
                p.key in deletedPayments -> ImportItem(asLine(p), ImportStatus.DELETED_HERE, suggested = p.onBills && fromPayee, payment = p)
                mine.payments.any {
                    it.key !in filePaymentKeys && same(it.from, p.from) && same(it.to, p.to) &&
                        (it.amountMinor == p.amountMinor || it.dateEpochDay == p.dateEpochDay)
                } -> ImportItem(asLine(p), ImportStatus.MAYBE_DUPLICATE, payment = p)
                else -> ImportItem(asLine(p), ImportStatus.NEW, payment = p)
            }
        }
        val paymentsGone = file.deletedPayments.filter { it.key !in filePaymentKeys }.mapNotNull { deletion ->
            val row = rowsByKey[deletion.key] ?: return@mapNotNull null
            val here = mine.payments.firstOrNull { it.key == deletion.key } ?: return@mapNotNull null
            val safe = if (here.key < 0L) same(here.to, file.senderName) else !same(here.from, me)
            ImportItem(asLine(here), ImportStatus.DELETED, row.id, suggested = safe, payment = here)
        }
        return holdingBack(expenses + paid + gone + paymentsGone, mineByKey.size)
    }

    private const val CLOCK_SLACK = 10 * 60_000L

    /**
     * One phone changing or deleting much of a trip in one go is more often a mistake than a plan, so none of it is
     * ticked: you see what it would do and choose. New bills are still ticked; they take nothing away.
     */
    private fun holdingBack(items: List<ImportItem>, billsHere: Int): List<ImportItem> {
        fun takesAway(it: ImportItem) = it.suggested && it.payment == null && (it.status == ImportStatus.DELETED || it.status == ImportStatus.UPDATED)
        val deleted = items.count { takesAway(it) && it.status == ImportStatus.DELETED }
        val touched = items.count(::takesAway)
        val sweeping = (deleted >= 3 && deleted * 4 >= billsHere) || (touched >= 5 && touched * 2 >= billsHere)
        return if (sweeping) items.map { if (takesAway(it)) it.copy(suggested = false, held = true) else it } else items
    }

    /** Trip members as the receiver sees them: everyone in the file except themselves. */
    fun membersFor(file: TripShareFile, me: String, existingCsv: String): String =
        (members(existingCsv) + file.trip.members + file.senderName)
            .filter { !same(it, me) }
            .distinctBy { it.lowercase() }
            .joinToString(",")
}
