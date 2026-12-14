package com.justtrack.app.data

import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentMoveEntity
import com.justtrack.app.data.local.inTransaction
import com.justtrack.app.domain.toEpochDay
import com.justtrack.app.domain.todayLocal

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
