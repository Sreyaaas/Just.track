package com.justtrack.app.data

import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardMoveEntity
import com.justtrack.app.data.local.CardMoveKind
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

suspend fun TrackerRepository.topUpCard(cardId: Long, amountMinor: Long): Long =
    db.cardDao().addMove(
        CardMoveEntity(cardId = cardId, kind = CardMoveKind.TOP_UP, amountMinor = amountMinor, dateEpochDay = todayLocal().toEpochDay()),
    )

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

/** The expenses paid with it stay. */
suspend fun TrackerRepository.deleteCard(cardId: Long) {
    db.inTransaction {
        db.cardDao().forgetCard(cardId)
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
