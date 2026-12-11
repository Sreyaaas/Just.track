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
