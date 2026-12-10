package com.justtrack.app.shared

import com.justtrack.app.data.local.SavedItemPresetEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.domain.CurrencyConverter
import com.justtrack.app.domain.FriendPaidSplit
import com.justtrack.app.domain.LifeHoursHelper
import com.justtrack.app.domain.ParsedWishlistShare
import com.justtrack.app.domain.PayLink
import com.justtrack.app.domain.PayService
import com.justtrack.app.domain.SettleReminderTimes
import com.justtrack.app.domain.TripSettlementEngine
import com.justtrack.app.domain.TripSplitCodec
import com.justtrack.app.domain.TripSplitMode
import com.justtrack.app.domain.TripSummary
import com.justtrack.app.domain.TripSummaryFormatter
import com.justtrack.app.domain.UpiLink
import com.justtrack.app.domain.WishlistShareParser
import com.justtrack.app.domain.dateOfEpochDay
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

data class PersonShare(val name: String, val amountMinor: Long)

/**
 * How one expense is saved once it is split. [amountMinor] is what goes on your account: the whole
 * amount when you paid, or only your share when a friend paid outside a trip. [leftMinor] is what
 * a custom split has still to assign. When a friend paid for a trip, [shares] is everyone's but
 * yours and [owedMinor] is yours.
 */
data class SplitPlan(
    val amountMinor: Long,
    val splitWith: String,
    val owedMinor: Long,
    val shares: String,
    val paidBy: String,
    val valid: Boolean,
    val leftMinor: Long,
)

enum class SplitMode { EQUAL, FULL, CUSTOM }

object Splits {
    /**
     * The same rules as Android's entry sheet. [payer] is empty when you paid. [mode] FULL means
     * the others cover all of it (or all of it is yours, when a friend paid). Custom amounts come
     * from [custom] and [mineMinor].
     */
    fun plan(totalMinor: Long, people: List<String>, payer: String, mode: SplitMode, custom: List<PersonShare>, mineMinor: Long, inTrip: Boolean): SplitPlan {
        val everyone = if (payer.isBlank()) people else people + payer
        // This form only asks for your share when a friend paid, so other amounts count only if they add up.
        val known = payer.isBlank() || custom.sumOf { it.amountMinor } + mineMinor == totalMinor
        return plan(totalMinor, everyone, payer, mode, if (known) custom else emptyList(), mineMinor, inTrip, meIn = true)
    }

    /** As above. When a friend paid for a trip, [people] are the others who shared it and [meIn] is whether you did. */
    fun plan(totalMinor: Long, people: List<String>, payer: String, mode: SplitMode, custom: List<PersonShare>, mineMinor: Long, inTrip: Boolean, meIn: Boolean): SplitPlan {
        val others = people.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        val paidBy = payer.trim()
        if (paidBy.isNotEmpty() && inTrip) return tripBillByFriend(totalMinor, others, paidBy, mode, custom, mineMinor, meIn)
        if (paidBy.isNotEmpty()) {
            val count = (others + paidBy).distinctBy { it.lowercase() }.size
            val mine = when (mode) {
                SplitMode.EQUAL -> totalMinor / (count + 1)
                SplitMode.FULL -> totalMinor
                SplitMode.CUSTOM -> mineMinor
            }
            return SplitPlan(
                amountMinor = mine,
                splitWith = paidBy,
                owedMinor = mine.coerceAtMost(totalMinor),
                shares = "",
                paidBy = paidBy,
                valid = mine in 1L..totalMinor,
                leftMinor = 0L,
            )
        }
        if (others.isEmpty()) return SplitPlan(totalMinor, "", 0L, "", "", true, 0L)
        if (mode != SplitMode.CUSTOM) {
            val (owed, shares) = TripSplitCodec.computeEqualShares(totalMinor, others, includeSelf = mode == SplitMode.EQUAL)
            return SplitPlan(totalMinor, others.joinToString(","), owed, TripSplitCodec.encodeShares(shares).orEmpty(), "", owed > 0L, 0L)
        }
        val shares = custom.filter { it.amountMinor > 0L }.associate { it.name.trim() to it.amountMinor }
        val owed = shares.values.sum()
        val left = totalMinor - owed - mineMinor
        return SplitPlan(
            amountMinor = totalMinor,
            splitWith = shares.keys.joinToString(","),
            owedMinor = owed.coerceAtMost(totalMinor),
            shares = TripSplitCodec.encodeShares(shares).orEmpty(),
            paidBy = "",
            valid = if (inTrip) owed in 1L..totalMinor else owed > 0L && left == 0L,
            leftMinor = left,
        )
    }

    private fun tripBillByFriend(totalMinor: Long, others: List<String>, paidBy: String, mode: SplitMode, custom: List<PersonShare>, mineMinor: Long, meIn: Boolean): SplitPlan {
        val amounts = custom.filter { it.amountMinor > 0L }.associate { it.name.trim() to it.amountMinor }
        if (mode == SplitMode.CUSTOM && amounts.isEmpty() && mineMinor < totalMinor) {
            // Only your own share is known; who shared the rest can be filled in later.
            return SplitPlan(totalMinor, paidBy, mineMinor.coerceAtLeast(0L), "", paidBy, meIn && mineMinor > 0L, 0L)
        }
        val split = FriendPaidSplit.plan(
            totalMinor = totalMinor,
            people = others,
            meIn = meIn,
            mode = when (mode) {
                SplitMode.EQUAL -> TripSplitMode.EQUAL
                SplitMode.FULL -> TripSplitMode.FULL_FOR_THEM
                SplitMode.CUSTOM -> TripSplitMode.CUSTOM
            },
            custom = amounts,
            customMineMinor = mineMinor,
        )
        return SplitPlan(
            amountMinor = totalMinor,
            splitWith = split.others.keys.joinToString(",").ifEmpty { paidBy },
            owedMinor = split.mineMinor.coerceAtMost(totalMinor),
            shares = TripSplitCodec.encodeShares(split.others).orEmpty(),
            paidBy = paidBy,
            valid = split.valid,
            leftMinor = split.leftMinor,
        )
    }

    fun decode(raw: String?): List<PersonShare> = TripSplitCodec.decodeShares(raw).map { PersonShare(it.key, it.value) }

    /** What [person] still owes you for one entry. */
    fun leftFor(row: TransactionDetailRow, person: String): Long = TripSettlementEngine.remainingMemberShares(
        type = row.type,
        tripOwedMinor = row.tripOwedMinor,
        tripSettledMinor = row.tripSettledMinor,
        tripSplitWith = row.tripSplitWith,
        tripSplitShares = row.tripSplitShares,
        tripPaidBy = row.tripPaidBy,
        tripSettledShares = row.tripSettledShares,
    ).entries.firstOrNull { it.key.equals(person, ignoreCase = true) }?.value ?: 0L

    /** What [person] has already paid back for one entry. */
    fun settledFor(row: TransactionDetailRow, person: String): Long =
        TripSettlementEngine.settledMemberShares(row.tripSettledShares).entries
            .firstOrNull { it.key.equals(person, ignoreCase = true) }?.value ?: 0L
}

data class ReminderChoice(val label: String, val atMillis: Long)

@OptIn(ExperimentalTime::class)
object Reminders {
    private val zone get() = TimeZone.currentSystemDefault()

    private fun now(): LocalDateTime = Clock.System.now().toLocalDateTime(zone)

    private fun LocalDateTime.millis() = toInstant(zone).toEpochMilliseconds()

    /** "This evening", "Tomorrow morning" and so on, for a settle-up reminder. */
    fun choices(): List<ReminderChoice> = SettleReminderTimes.choices(now()).map { ReminderChoice(it.label, it.at.millis()) }

    fun onDay(epochDay: Long): ReminderChoice {
        val at = SettleReminderTimes.onDay(dateOfEpochDay(epochDay))
        return ReminderChoice(SettleReminderTimes.describe(at, now()), at.millis())
    }
}

object Payments {
    val services: List<PayService> = PayService.entries

    fun service(name: String): PayService? = PayService.entries.firstOrNull { it.name == name }

    fun isValid(service: PayService, handle: String): Boolean = PayLink.isValid(service, handle)

    fun supports(service: PayService, currency: String): Boolean = PayLink.supports(service, currency)

    /** The link a friend opens to pay you, or an empty string when the handle isn't valid. */
    fun requestLink(service: PayService, handle: String, amountMinor: Long, currency: String, note: String, yourName: String): String =
        if (!PayLink.isValid(service, handle)) "" else PayLink.requestUri(service, handle, amountMinor, currency, note, yourName)

    /** The link that pays a friend back: their UPI ID or saved payment page. Empty when it isn't usable. */
    fun payFriendLink(savedPayTo: String, friend: String, amountMinor: Long, currency: String): String = when {
        UpiLink.isValidId(savedPayTo) && currency.equals("INR", ignoreCase = true) ->
            UpiLink.payUri(UpiLink.normalizeId(savedPayTo), friend, amountMinor, "Settle up")
        savedPayTo.startsWith("https://", ignoreCase = true) -> savedPayTo.trim()
        else -> ""
    }
}

object Currencies {
    val all: List<String> = CurrencyConverter.supportedCurrencies

    fun rate(from: String, to: String): Double = CurrencyConverter.defaultRate(from, to)

    fun convert(amountMinor: Long, rate: Double): Long = CurrencyConverter.convertMinor(amountMinor, rate)

    fun rateText(rate: Double): String = CurrencyConverter.formatRate(rate)
}

object Texts {
    /** The price as working time, such as "6.5 hours of work"; empty when income isn't set. */
    fun workHours(amountMinor: Long, monthlyIncomeMinor: Long, monthlyHours: Int): String =
        LifeHoursHelper.formatWorkHours(amountMinor, monthlyIncomeMinor, monthlyHours).orEmpty()

    fun tripSummary(trip: TripSummary, currency: String, masked: Boolean): String =
        TripSummaryFormatter.buildWhatsAppSummary(trip, currency, masked)

    fun parseSharedItem(text: String): ParsedWishlistShare = WishlistShareParser.parse(text, null)

    /** "Pinned first, then most used" order for saved notes. */
    fun sortedNotes(notes: List<SavedItemPresetEntity>): List<SavedItemPresetEntity> =
        notes.sortedWith(compareByDescending<SavedItemPresetEntity> { it.isPinned }.thenByDescending { it.useCount })
}
