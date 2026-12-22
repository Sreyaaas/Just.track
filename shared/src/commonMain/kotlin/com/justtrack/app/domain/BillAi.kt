package com.justtrack.app.domain

import com.justtrack.app.data.local.BillingCycle
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RecurringBillKind
import com.justtrack.app.data.local.TransactionEntity

/** Bills and subscriptions read off a screenshot, and ways to pay less for them, through an AI app. */
object BillAi {
    data class Found(val name: String, val amountMinor: Long, val cycle: BillingCycle, val nextDay: Long?, val subscription: Boolean)

    data class Saving(val title: String, val how: String, val monthlyMinor: Long?)

    val findPrompt: String = """
I'm attaching screenshots of my subscriptions page (Google Play, App Store), my UPI autopay or e-mandate page, or my bank statement. Find every payment in them that repeats: subscriptions, bills, memberships, insurance, rent. Leave out one-time payments, and anything cancelled or expired. Copy amounts and dates exactly as shown and never guess. Reply with ONLY these lines for each one, in exactly this form, with an empty line between them:
Bill: the everyday name of the service, like Netflix, not the company's legal name
Amount: number only, in rupees
Every: week, month, 3 months or year
Next: when it's charged next, as YYYY-MM-DD, or empty if it isn't shown
Type: subscription or bill
""".trim()

    fun read(answer: String, today: Long): List<Found> = AiLines.blocks(answer, "bill").mapNotNull { m ->
        val amount = number(m["amount"]) ?: return@mapNotNull null
        val every = m["every"].orEmpty().lowercase()
        val cycle = when {
            "week" in every -> BillingCycle.WEEKLY
            "quarter" in every || Regex("""\b3\b|three""").containsMatchIn(every) -> BillingCycle.QUARTERLY
            "year" in every || "annual" in every || Regex("""\b12\b""").containsMatchIn(every) -> BillingCycle.YEARLY
            else -> BillingCycle.MONTHLY
        }
        val next = Regex("""\d{4}-\d{2}-\d{2}""").find(m["next"].orEmpty())?.value?.let { runCatching { kotlinx.datetime.LocalDate.parse(it).toEpochDays().toLong() }.getOrNull() }
        Found(
            m.getValue("bill").take(60), amount, cycle,
            // An old statement's date is moved on to the next time it comes round.
            next?.takeIf { it > today - 800 && it < today + 800 }?.let { d ->
                var n = 0L
                while (BillingCycleHelper.shiftDueDate(d, cycle, n) < today) n++
                BillingCycleHelper.shiftDueDate(d, cycle, n)
            },
            subscription = "bill" !in m["type"].orEmpty().lowercase(),
        )
    }.distinctBy { it.name.lowercase() to it.amountMinor }.take(60)

    fun entity(f: Found, today: Long, currency: String, accountId: Long, categoryId: Long?): RecurringBillEntity {
        val due = f.nextDay ?: BillingCycleHelper.advanceDueDate(today, f.cycle)
        return RecurringBillEntity(
            name = f.name, kind = if (f.subscription) RecurringBillKind.SUBSCRIPTION else RecurringBillKind.RECURRING_BILL, amountMinor = f.amountMinor, currency = currency,
            categoryId = categoryId, accountId = accountId, billingCycle = f.cycle, nextDueEpochDay = due, anchorDayOfMonth = BillingCycleHelper.anchorForNewDueDate(f.cycle, due),
        )
    }

    /** Names and prices only: no phone numbers, notes or accounts. */
    fun savePrompt(bills: List<RecurringBillEntity>): String = """
These are my subscriptions and bills in India:
${bills.take(60).joinToString("\n") { "- ${it.name}: ${MoneyFormat.format(it.amountMinor, it.currency)}, ${it.validityDays?.let { d -> "every $d days" } ?: it.billingCycle.label.lowercase()}" }}

Look up today's prices and find where I could really pay less without losing what I use: a cheaper or yearly plan, a family or student plan, a phone or broadband plan that already includes one of them, two that do the same job. At most 6 ideas, biggest saving first. Check each on the official site, and leave out anything you can't confirm. Reply with ONLY these lines for each one, in exactly this form, with an empty line between them:
Idea: what to do, under 8 words
How: one or two sentences with the plan's name, its price and any catch
Saves: rupees a month, number only
""".trim()

    fun readSavings(answer: String): List<Saving> = AiLines.blocks(answer, "idea").map { m ->
        Saving(m.getValue("idea").trimEnd('.').take(90), m["how"].orEmpty().take(400), number(m["saves"]))
    }.distinctBy { it.title.lowercase() }.take(10)

    fun cancelPrompt(bill: RecurringBillEntity): String = """
How do I cancel ${bill.name.trim()} in India? Look up the current steps on its official help page. Tell me:
1. The exact steps on an Android phone, and where to go if I pay through Google Play or UPI autopay instead
2. Whether I keep it until the end of what I've paid for, and if any money comes back
3. How to be sure it won't charge me again, including stopping the UPI autopay or card mandate
4. If they make it hard, a short message I can send their support
Give the link you used. Keep it short.
""".trim()

    /** What it cost before, when the last payment wasn't the same as the ones before it, and the day it changed. */
    fun priceBefore(payments: List<TransactionEntity>): Pair<Long, Long>? {
        val byDay = payments.sortedByDescending { it.dateEpochDay }
        val now = byDay.firstOrNull()?.amountMinor ?: return null
        val same = byDay.takeWhile { it.amountMinor == now }
        val before = byDay.getOrNull(same.size) ?: return null
        return before.amountMinor to same.last().dateEpochDay
    }

    private fun number(raw: String?): Long? =
        Regex("""\d+(?:\.\d{1,2})?""").find(raw.orEmpty().replace(",", ""))?.value?.toDoubleOrNull()?.takeIf { it > 0 && it < 100_000_000 }?.let { kotlin.math.round(it * 100).toLong() }
}
