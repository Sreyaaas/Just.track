package com.justtrack.app.data

import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.CardMoveEntity
import com.justtrack.app.data.local.CardMoveKind
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.inTransaction
import com.justtrack.app.domain.toEpochDay
import com.justtrack.app.domain.todayLocal

// What Cards & coupons, Places and Side income do that takes more than one step.

/** Adds a card together with what's on it now. */
suspend fun TrackerRepository.addCard(card: CardEntity, balanceMinor: Long): Long {
    var id = 0L
    db.inTransaction {
        id = db.cardDao().upsert(card)
        setCardBalance(id, balanceMinor)
    }
    return id
}

suspend fun TrackerRepository.cardBalance(cardId: Long): Long? =
    db.cardDao().getBalances().firstOrNull { it.cardId == cardId }?.balanceMinor

/**
 * Puts money on a card. With [fromAccountId] the bank pays: a transfer out of it, tagged with the card, so its
 * balance drops now and rides on the card don't take from it again. Not spending: the rides are.
 */
suspend fun TrackerRepository.topUpCard(cardId: Long, amountMinor: Long, fromAccountId: Long? = null): Long {
    var id = 0L
    db.inTransaction {
        val today = todayLocal().toEpochDay()
        id = db.cardDao().addMove(CardMoveEntity(cardId = cardId, kind = CardMoveKind.TOP_UP, amountMinor = amountMinor, dateEpochDay = today))
        val card = db.cardDao().findById(cardId)
        if (fromAccountId != null && card != null) {
            val paid = saveTransaction(
                accountId = fromAccountId, categoryId = null, type = TransactionType.TRANSFER, transferAccountId = null,
                amountMinor = amountMinor, currency = card.currency, dateEpochDay = today, description = "${card.name} top-up",
            )
            db.cardDao().payWith(paid, cardId)
        }
    }
    return id
}

/** Takes back a top-up, and the bank payment that went with it if there was one. */
suspend fun TrackerRepository.removeCardMove(move: CardMoveEntity) {
    db.inTransaction {
        val paid = if (move.kind != CardMoveKind.TOP_UP) null else db.transactionDao().getAll().filter {
            it.type == TransactionType.TRANSFER && it.cardId == move.cardId && it.transferAccountId == null &&
                it.amountMinor == move.amountMinor && it.dateEpochDay == move.dateEpochDay
        }.minByOrNull { kotlin.math.abs(it.createdAtMillis - move.createdAtMillis) }
        // Deleting the bank's side takes the card's side with it.
        if (paid != null) deleteTransaction(paid.id) else db.cardDao().deleteMove(move.id)
    }
}

/** Makes the balance [balanceMinor] by noting the difference, so what was spent stays as it is. */
suspend fun TrackerRepository.setCardBalance(cardId: Long, balanceMinor: Long) {
    db.inTransaction {
        val difference = balanceMinor - (cardBalance(cardId) ?: return@inTransaction)
        if (difference != 0L) {
            db.cardDao().addMove(
                CardMoveEntity(cardId = cardId, kind = CardMoveKind.CORRECTION, amountMinor = difference, dateEpochDay = todayLocal().toEpochDay()),
            )
        }
    }
}

/** An account name nobody else has, as two can't share one. */
private suspend fun TrackerRepository.freeAccountName(wanted: String, ownId: Long = 0L): String {
    val taken = db.accountDao().getAll().filter { it.id != ownId }.map { it.name.lowercase() }.toSet()
    return generateSequence(1) { it + 1 }.map { if (it == 1) wanted else "$wanted $it" }.first { it.lowercase() !in taken }
}

private suspend fun TrackerRepository.balanceOf(accountId: Long): AccountBalanceRow? =
    db.accountDao().getAccountBalancesOnce(todayLocal().toEpochDay()).firstOrNull { it.accountId == accountId }

/** Opens the account behind a credit card, with what's owed on it so far, and returns the card joined to it. */
internal suspend fun TrackerRepository.withAccount(card: CardEntity, owedMinor: Long): CardEntity {
    val last = db.accountDao().getAll().maxOfOrNull { it.sortOrder } ?: 0
    val account = AccountEntity(
        name = freeAccountName(card.name), initialBalanceMinor = -owedMinor, currency = card.currency, iconKey = "card", sortOrder = last + 1,
    )
    return card.copy(accountId = db.accountDao().insert(account))
}

/** Adds a credit card, or saves its details. [owedMinor] only counts for a new one. */
suspend fun TrackerRepository.saveCreditCard(card: CardEntity, owedMinor: Long = 0L): Long {
    ensureSeeded()
    var id = card.id
    db.inTransaction {
        val account = card.accountId?.let { db.accountDao().findById(it) }
        val joined = if (account == null) withAccount(card, owedMinor) else card
        if (account != null && account.name != card.name) {
            db.accountDao().update(account.copy(name = freeAccountName(card.name, account.id)))
        }
        id = db.cardDao().upsert(joined)
    }
    notifyChanged()
    return id
}

suspend fun TrackerRepository.setCreditOwed(card: CardEntity, owedMinor: Long) {
    val row = card.accountId?.let { balanceOf(it) } ?: return
    setAccountCurrentBalance(row, -owedMinor)
}

/** Moves the money from [fromAccountId] to the card. It isn't an expense: the things bought with the card already are. */
suspend fun TrackerRepository.payCreditCard(card: CardEntity, fromAccountId: Long, amountMinor: Long, epochDay: Long): Long? {
    val to = card.accountId ?: return null
    if (amountMinor <= 0L || to == fromAccountId) return null
    return saveTransaction(
        accountId = fromAccountId, categoryId = null, type = TransactionType.TRANSFER, transferAccountId = to,
        amountMinor = amountMinor, currency = card.currency, dateEpochDay = epochDay, description = "${card.name} bill",
    )
}

/**
 * Its entries move to another account and that account keeps its balance, so nothing already recorded is lost and
 * your bank doesn't look emptier than it is. With no other account, the card's one stays as an ordinary account.
 */
suspend fun TrackerRepository.deleteCreditCard(card: CardEntity) {
    db.inTransaction {
        val account = card.accountId?.let { db.accountDao().findById(it) }
        val cards = db.cardDao().getAll().filter { it.kind == CardKind.CREDIT }.mapNotNull { it.accountId }.toSet()
        val fallback = db.accountDao().getAll().firstOrNull { it.id !in cards }
        val before = fallback?.let { balanceOf(it.id)?.currentBalanceMinor }
        deleteCard(card.id)
        if (account != null && fallback != null && before != null) {
            deleteAccountReassigning(account, fallback.id)
            balanceOf(fallback.id)?.let { setAccountCurrentBalance(it, before) }
        }
    }
    notifyChanged()
}

/** The expenses paid with it stay. */
suspend fun TrackerRepository.deleteCard(cardId: Long) {
    db.inTransaction {
        // Entries only the card paid for keep its number: without it they'd come off the bank, which never paid them.
        db.cardDao().alsoFromBank(cardId).forEach { db.cardDao().payWith(it, null) }
        db.cardDao().deleteMovesOf(cardId)
        db.cardDao().deleteById(cardId)
    }
}

suspend fun TrackerRepository.deletePlace(placeId: Long) {
    db.inTransaction {
        db.placeDao().deleteVisitsOf(placeId)
        db.placeDao().deleteById(placeId)
    }
}

/** The payments and costs logged for it stay in the records. */
suspend fun TrackerRepository.deleteSideJob(jobId: Long) {
    db.inTransaction {
        db.sideJobDao().forgetJob(jobId)
        db.sideJobDao().deleteById(jobId)
    }
}
