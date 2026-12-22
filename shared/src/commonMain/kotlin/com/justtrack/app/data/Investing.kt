package com.justtrack.app.data

import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentMoveEntity
import com.justtrack.app.data.local.inTransaction
import com.justtrack.app.domain.toEpochDay
import com.justtrack.app.domain.todayLocal
import kotlinx.datetime.plus

/** Starts an investment with what's been put in. [accountId] is where that came from, or null when it was paid before. */
suspend fun TrackerRepository.startInvestment(item: InvestmentEntity, accountId: Long?): Long {
    ensureSeeded()
    var id = 0L
    db.inTransaction {
        id = db.investmentDao().upsert(item)
        if (item.investedMinor != 0L) {
            db.investmentDao().addMove(InvestmentMoveEntity(investmentId = id, accountId = accountId, amountMinor = item.investedMinor, dateEpochDay = item.dateEpochDay))
        }
    }
    notifyChanged()
    return id
}

/**
 * Puts [amountMinor] in, or takes it out when it's below zero. What it's worth moves along with it. Never an expense:
 * only the account's balance changes.
 */
suspend fun TrackerRepository.moveInvestmentMoney(investmentId: Long, amountMinor: Long, accountId: Long?, epochDay: Long = todayLocal().toEpochDay()) {
    if (amountMinor == 0L) return
    db.inTransaction {
        if (shift(investmentId, amountMinor)) {
            db.investmentDao().addMove(InvestmentMoveEntity(investmentId = investmentId, accountId = accountId, amountMinor = amountMinor, dateEpochDay = epochDay))
        }
    }
    notifyChanged()
}

/** As if it never happened: the account gets its money back. */
suspend fun TrackerRepository.undoInvestmentMove(move: InvestmentMoveEntity) {
    db.inTransaction {
        shift(move.investmentId, -move.amountMinor)
        db.investmentDao().deleteMove(move.id)
    }
    notifyChanged()
}

private suspend fun TrackerRepository.shift(investmentId: Long, byMinor: Long): Boolean {
    val item = db.investmentDao().getAll().firstOrNull { it.id == investmentId } ?: return false
    // Below zero means more was taken out than put in, which is fine after a gain.
    upsertInvestment(
        item.copy(investedMinor = item.investedMinor + byMinor, currentValueMinor = item.currentValueMinor + byMinor),
    )
    return true
}

/**
 * An IPO comes out: [allottedMinor] of what was applied for became shares (0 when none did). The rest is
 * unblocked back into the account it was blocked in. [worthMinor] is what the shares are worth, if known.
 */
suspend fun TrackerRepository.settleIpo(investmentId: Long, allottedMinor: Long, worthMinor: Long?, epochDay: Long = todayLocal().toEpochDay()) {
    val item = db.investmentDao().getAll().firstOrNull { it.id == investmentId } ?: return
    val applied = item.ipoAppliedMinor ?: item.investedMinor
    val back = (applied - allottedMinor).coerceAtLeast(0L)
    val from = db.investmentDao().getMoves().filter { it.investmentId == investmentId && it.amountMinor > 0L }.minByOrNull { it.id }?.accountId
    db.inTransaction {
        if (back > 0L) {
            shift(investmentId, -back)
            db.investmentDao().addMove(InvestmentMoveEntity(investmentId = investmentId, accountId = from, amountMinor = -back, dateEpochDay = epochDay))
        }
        val now = db.investmentDao().getAll().first { it.id == investmentId }
        upsertInvestment(
            now.copy(
                ipoStatus = if (allottedMinor > 0L) com.justtrack.app.data.local.IpoStatus.ALLOTTED else com.justtrack.app.data.local.IpoStatus.NOT_ALLOTTED,
                currentValueMinor = if (allottedMinor > 0L) worthMinor ?: allottedMinor else 0L,
            ),
        )
    }
    notifyChanged()
}

/** Undoes [settleIpo]: the money is blocked again, waiting for the result. */
suspend fun TrackerRepository.reopenIpo(investmentId: Long) {
    val item = db.investmentDao().getAll().firstOrNull { it.id == investmentId } ?: return
    db.inTransaction {
        db.investmentDao().getMoves().filter { it.investmentId == investmentId && it.amountMinor < 0L }.forEach {
            shift(investmentId, -it.amountMinor)
            db.investmentDao().deleteMove(it.id)
        }
        val now = db.investmentDao().getAll().first { it.id == investmentId }
        upsertInvestment(now.copy(ipoStatus = com.justtrack.app.data.local.IpoStatus.APPLIED, currentValueMinor = item.ipoAppliedMinor ?: now.investedMinor))
    }
    notifyChanged()
}

/** The SIP days from the one after [afterEpochDay] up to [todayEpochDay]. */
fun sipDaysDue(day: Int, afterEpochDay: Long, todayEpochDay: Long): List<Long> {
    val out = mutableListOf<Long>()
    var month = kotlinx.datetime.LocalDate.fromEpochDays(afterEpochDay.toInt()).let { kotlinx.datetime.LocalDate(it.year, it.month, 1) }
    while (true) {
        val due = kotlinx.datetime.LocalDate(month.year, month.month, day.coerceIn(1, 28)).toEpochDays().toLong()
        if (due > todayEpochDay) break
        if (due > afterEpochDay) out += due
        month = month.plus(1, kotlinx.datetime.DateTimeUnit.MONTH)
    }
    return out
}

/**
 * Puts in every SIP instalment that has come due since the last one, from the SIP's account. Returns how many.
 * Never an expense: only the account's balance changes.
 */
suspend fun TrackerRepository.applyDueSips(todayEpochDay: Long = todayLocal().toEpochDay()): Int {
    var added = 0
    db.investmentDao().getAll().filter { it.sipAmountMinor != null && it.sipAmountMinor > 0L && it.sipDay != null }.forEach { sip ->
        val after = sip.sipLastEpochDay ?: sip.dateEpochDay
        // A recurring deposit stops taking instalments once it matures.
        val days = sipDaysDue(sip.sipDay!!, after, todayEpochDay).filter { d -> sip.maturityEpochDay == null || d < sip.maturityEpochDay }
        if (days.isEmpty()) return@forEach
        db.inTransaction {
            days.forEach { day ->
                shift(sip.id, sip.sipAmountMinor!!)
                db.investmentDao().addMove(InvestmentMoveEntity(investmentId = sip.id, accountId = sip.sipAccountId, amountMinor = sip.sipAmountMinor, dateEpochDay = day))
            }
            val now = db.investmentDao().getAll().first { it.id == sip.id }
            upsertInvestment(now.copy(sipLastEpochDay = days.last()))
        }
        added += days.size
    }
    // Always, so an instalment that just went in is counted in the deposit's worth the same day.
    val grown = refreshDeposits(todayEpochDay)
    if (added > 0 || grown) notifyChanged()
    return added
}

/**
 * Brings each fixed or recurring deposit's worth up to today from its rate, stopping at maturity, so totals
 * everywhere see the interest without anyone typing it in. Returns whether anything changed.
 */
suspend fun TrackerRepository.refreshDeposits(todayEpochDay: Long = todayLocal().toEpochDay()): Boolean {
    var changed = false
    db.investmentDao().getAll().forEach { d ->
        val rate = d.ratePercent ?: return@forEach
        val on = minOf(todayEpochDay, d.maturityEpochDay ?: todayEpochDay)
        val worth = when (d.kind) {
            com.justtrack.app.data.local.InvestmentKind.FIXED_DEPOSIT ->
                com.justtrack.app.domain.Deposits.fdValue(d.investedMinor, rate, d.dateEpochDay, on)
            com.justtrack.app.data.local.InvestmentKind.RECURRING_DEPOSIT -> {
                val instalment = d.sipAmountMinor ?: return@forEach
                val paid = (d.investedMinor / instalment).toInt()
                com.justtrack.app.domain.Deposits.rdValue(instalment, rate, paid, com.justtrack.app.domain.Deposits.monthsBetween(d.dateEpochDay, on))
            }
            else -> return@forEach
        }
        if (worth != d.currentValueMinor) {
            db.investmentDao().upsert(d.copy(currentValueMinor = worth))
            changed = true
        }
    }
    return changed
}

/**
 * Money taken out of an app like Kite or Groww into [accountId]. It's kept under an entry named after the app,
 * made the first time, since a withdrawal rarely belongs to one fund.
 */
suspend fun TrackerRepository.withdrawFromPlatform(platform: String, amountMinor: Long, accountId: Long?, currency: String = "INR", epochDay: Long = todayLocal().toEpochDay()) {
    if (amountMinor <= 0L) return
    val existing = db.investmentDao().getAll().firstOrNull { it.name.equals(platform, ignoreCase = true) && it.currency == currency && it.ipoStatus == null }
    val id = existing?.id ?: db.investmentDao().upsert(
        InvestmentEntity(name = platform, platform = platform, kind = com.justtrack.app.data.local.InvestmentKind.OTHER, investedMinor = 0L, currentValueMinor = 0L, currency = currency, dateEpochDay = epochDay, notes = "Withdrawals from $platform"),
    )
    moveInvestmentMoney(id, -amountMinor, accountId, epochDay)
}
