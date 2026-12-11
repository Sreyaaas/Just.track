package com.justtrack.app.domain

import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import kotlinx.datetime.LocalDate

/**
 * A credit card is kept as an account that goes below zero, so anything spent from it is owed, paying the bill is a
 * transfer into it, and every screen that knows accounts knows it too. This works out the rest.
 */
object CreditCards {
    /** [billLeftMinor] is what's still to pay of the last bill; [sinceMinor] goes on the next one. */
    data class Standing(
        val owedMinor: Long,
        val availableMinor: Long?,
        val billLeftMinor: Long,
        val sinceMinor: Long,
        val dueEpochDay: Long?,
        val nextBillEpochDay: Long?,
    ) {
        /** From 0 to 1, or null without a limit. */
        val used: Float? = availableMinor?.let { left ->
            val limit = owedMinor + left
            if (limit <= 0L) null else (owedMinor.toFloat() / limit).coerceIn(0f, 1f)
        }
    }

    /** [balanceMinor] is the account's, so it's below zero when money is owed. */
    fun standing(card: CardEntity, balanceMinor: Long, rows: List<TransactionDetailRow>, today: LocalDate): Standing {
        val owed = -balanceMinor
        val available = card.limitMinor?.let { it - owed }
        val billDay = card.billDay ?: return Standing(owed, available, 0L, owed.coerceAtLeast(0L), null, null)
        val lastBill = lastOn(billDay, today)
        val since = rows.filter { it.dateEpochDay > lastBill.toEpochDay() && it.dateEpochDay <= today.toEpochDay() }
            .filter { it.accountId == card.accountId }
            .sumOf(::spentOn)
        // Payments go to the oldest money first, so whatever is owed beyond the new spends is the old bill.
        val billLeft = (owed - since).coerceAtLeast(0L)
        return Standing(
            owedMinor = owed,
            availableMinor = available,
            billLeftMinor = billLeft,
            sinceMinor = minOf(since, owed.coerceAtLeast(0L)),
            dueEpochDay = card.dueDay?.let { nextOn(it, lastBill).toEpochDay() }?.takeIf { billLeft > 0L },
            nextBillEpochDay = nextOn(billDay, today).toEpochDay(),
        )
    }

    /** What an entry adds to the card it's on: the whole price, even after friends have paid their share back. */
    fun spentOn(row: TransactionDetailRow): Long = when {
        row.type == TransactionType.EXPENSE && row.tripPaidBy == null -> row.amountMinor + row.tripSettledMinor
        row.type == TransactionType.TRANSFER -> row.amountMinor
        else -> 0L
    }

    /** The latest day [day] of a month that isn't after [today]. The 31st is the last day in shorter months. */
    internal fun lastOn(day: Int, today: LocalDate): LocalDate =
        onDay(day, today).let { if (it.isAfter(today)) onDay(day, yearMonthOf(today).minusMonths(1).atDay(1)) else it }

    /** The first day [day] of a month after [from]. */
    internal fun nextOn(day: Int, from: LocalDate): LocalDate =
        onDay(day, from).let { if (it.isAfter(from)) it else onDay(day, yearMonthOf(from).plusMonths(1).atDay(1)) }

    private fun onDay(day: Int, month: LocalDate): LocalDate = yearMonthOf(month).let { it.atDay(day.coerceIn(1, it.lengthOfMonth())) }
}

/**
 * How a credit card looks in the app. [names] spot it from what it's called: parts joined by "+" all have to be in
 * the name. [noteWords] are where it's worth using, for the cards tied to a shop.
 */
enum class CreditDesign(val label: String, val bank: String, private val names: String, val noteWords: String = "") {
    SWIGGY_ORANGE("Swiggy Ornge", "HDFC Bank", "swiggy, hdfc+orange, hdfc+ornge", "swiggy, instamart"),
    SUPERMONEY_AXIS("super.money Axis", "Axis Bank", "axis+supermoney, axis+supercard"),
    SUPERMONEY_UTKARSH("super.money Utkarsh", "Utkarsh SFB", "utkarsh, supermoney, supercard"),
    HDFC_MILLENNIA("Millennia", "HDFC Bank", "hdfc+millennia, millennia"),
    HDFC_REGALIA("Regalia Gold", "HDFC Bank", "regalia"),
    HDFC_INFINIA("Infinia", "HDFC Bank", "infinia"),
    HDFC_DINERS("Diners Club Black", "HDFC Bank", "diners"),
    HDFC_TATA_NEU("Tata Neu Infinity", "HDFC Bank", "tataneu, neu+infinity", "bigbasket, croma, tata neu"),
    HDFC_MONEYBACK("MoneyBack+", "HDFC Bank", "moneyback"),
    SBI_CASHBACK("Cashback", "SBI Card", "sbi+cashback"),
    SBI_SIMPLYCLICK("SimplyCLICK", "SBI Card", "simplyclick"),
    SBI_SIMPLYSAVE("SimplySAVE", "SBI Card", "simplysave"),
    SBI_BPCL("BPCL", "SBI Card", "bpcl", "petrol, bpcl, fuel"),
    SBI_ELITE("Elite", "SBI Card", "sbi+elite"),
    ICICI_AMAZON("Amazon Pay", "ICICI Bank", "amazon", "amazon"),
    ICICI_CORAL("Coral", "ICICI Bank", "coral"),
    ICICI_SAPPHIRO("Sapphiro", "ICICI Bank", "sapphiro"),
    AXIS_FLIPKART("Flipkart", "Axis Bank", "flipkart", "flipkart, myntra, cleartrip"),
    AXIS_ACE("ACE", "Axis Bank", "axis+ace"),
    AXIS_ATLAS("Atlas", "Axis Bank", "atlas"),
    AXIS_MAGNUS("Magnus", "Axis Bank", "magnus"),
    AXIS_AIRTEL("Airtel", "Axis Bank", "airtel", "airtel"),
    IDFC_FIRST("FIRST Select", "IDFC FIRST Bank", "idfc, first+select, first+classic, first+wealth"),
    AU_LIT("LIT", "AU Bank", "aulit, au+lit, aubank"),
    KOTAK("Kotak 811", "Kotak Bank", "kotak"),
    INDUSIND("Legend", "IndusInd Bank", "indusind"),
    YES_KIWI("Kiwi", "YES BANK", "kiwi, yesbank"),
    SCAPIA("Scapia", "Federal Bank", "scapia, federal"),
    ONECARD("OneCard", "Metal", "onecard"),
    AMEX_PLATINUM("Platinum Travel", "American Express", "amex, americanexpress"),
    PLAIN("Credit card", "Any other", ""),
    ;

    /** "HDFC Millennia", for a card that wasn't given a name. */
    val fullName: String
        get() {
            val short = bank.substringBefore(' ')
            return if (this in listOf(PLAIN, ONECARD, SCAPIA, YES_KIWI) || short in label) label else "$short $label"
        }

    companion object {
        /** The design picked for [card], or the one its name gives away. Null for cards that aren't credit cards. */
        fun of(card: CardEntity): CreditDesign? =
            if (card.kind != CardKind.CREDIT) null else entries.firstOrNull { it.name == card.design } ?: fromName(card.name)

        /** The closest match wins, so "Axis super.money" isn't taken for the Utkarsh one. */
        fun fromName(name: String): CreditDesign {
            val said = name.lowercase().filter { it.isLetterOrDigit() }
            fun fit(design: CreditDesign): Int = design.names.split(',').map { it.trim().split('+') }
                .filter { parts -> parts.all { it.isNotEmpty() && it in said } }
                .maxOfOrNull { parts -> parts.sumOf { it.length } } ?: 0
            return entries.maxBy(::fit).takeIf { fit(it) > 0 } ?: PLAIN
        }
    }
}
