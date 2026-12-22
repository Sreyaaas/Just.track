package com.justtrack.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

// The tables behind Cards & coupons, Places, Watchlist and Side income. They go into backups as they are,
// so every field added later needs a default.

enum class CardKind(val label: String, val hasBalance: Boolean = true) {
    CREDIT("Credit card", hasBalance = false),
    METRO("Metro card"),
    FASTAG("FASTag"),
    EV("EV charging"),
    WALLET("Wallet"),
    GIFT("Gift card"),
    BANK("Bank card", hasBalance = false),
}

/**
 * A card with money on it, a bank card worth remembering at some shops, or a credit card. The balance isn't stored: it is
 * every top-up and correction, less the expenses paid with it, so editing or deleting an expense puts it right.
 */
@Serializable
@Entity(tableName = "cards")
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val kind: CardKind,
    val currency: String = "INR",
    /** Warn when the balance drops below this; null for never. */
    val lowMinor: Long? = null,
    /** Offered on expenses whose note has one of these words, comma separated. */
    val words: String = "",
    /** And on every expense in this category, when set. */
    val categoryId: Long? = null,
    /** What to remember about it, such as "5% back". */
    val tip: String = "",
    val expiryEpochDay: Long? = null,
    /** The card it's drawn as, or empty to go by its name. */
    @ColumnInfo(defaultValue = "") val design: String = "",
    val createdAtMillis: Long = nowMillis(),
    /** A credit card's own account. What's owed is that account's balance, below zero. */
    val accountId: Long? = null,
    val limitMinor: Long? = null,
    /** Days of the month a credit card's bill is made and has to be paid by. */
    val billDay: Int? = null,
    val dueDay: Int? = null,
    /** The yearly fee, a day it's charged on, and what to spend in the year before to have it waived. */
    val feeMinor: Long? = null,
    val feeEpochDay: Long? = null,
    val feeWaivedAtMinor: Long? = null,
    /** What the QR on the card's back says, like a `upi://pay` link, to top it up from a UPI app. */
    val topUpLink: String? = null,
    /** Archived cards stay hidden from active lists, totals, alerts and pickers, keeping all history intact. */
    @ColumnInfo(defaultValue = "0") val isArchived: Boolean = false,
)

enum class CardMoveKind { TOP_UP, CORRECTION }

/** Money put on a card, or a correction that can go either way. Paying with a card is an expense, not one of these. */
@Serializable
@Entity(tableName = "card_moves", indices = [Index(value = ["cardId"])])
data class CardMoveEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val cardId: Long,
    val kind: CardMoveKind,
    val amountMinor: Long,
    val dateEpochDay: Long,
    val createdAtMillis: Long = nowMillis(),
)

/** What's left on a card, put together by the database. */
data class CardBalanceRow(
    val cardId: Long,
    val balanceMinor: Long,
)

enum class CouponKind(val label: String) {
    COUPON("Coupon"),
    VOUCHER("Voucher"),
    CASHBACK("Cashback"),
}

@Serializable
@Entity(tableName = "coupons")
data class CouponEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val kind: CouponKind = CouponKind.COUPON,
    val store: String = "",
    val code: String = "",
    val valueMinor: Long? = null,
    val currency: String = "INR",
    val expiryEpochDay: Long? = null,
    val usedEpochDay: Long? = null,
    val notes: String = "",
    val createdAtMillis: Long = nowMillis(),
    /** Archived coupons stay hidden from active lists and reminders until restored or permanently deleted. */
    @ColumnInfo(defaultValue = "0") val isArchived: Boolean = false,
)

enum class PlaceKind(val label: String) {
    CAFE("Cafe"),
    FOOD("Food"),
    STAY("Stay"),
    SIGHT("Sight"),
    SHOP("Shop"),
    THING("Thing to do"),
}

@Serializable
@Entity(tableName = "places")
data class PlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val kind: PlaceKind = PlaceKind.SIGHT,
    val city: String = "",
    val note: String = "",
    val recommendedBy: String = "",
    val url: String = "",
    val isBucket: Boolean = false,
    val isFavourite: Boolean = false,
    val isDone: Boolean = false,
    val createdAtMillis: Long = nowMillis(),
    /** What an AI or you filled in about it, as JSON: see PlaceFacts. */
    @ColumnInfo(defaultValue = "''") val facts: String = "",
)

/** A day you were there. Days with an expense that names the place count without one of these. */
@Serializable
@Entity(tableName = "place_visits", indices = [Index(value = ["placeId", "dateEpochDay"], unique = true)])
data class PlaceVisitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val placeId: Long,
    val dateEpochDay: Long,
)

enum class WatchKind(val label: String) {
    MOVIE("Movie"),
    SERIES("Series"),
    BOOK("Book"),
    GAME("Game"),
}

enum class WatchStatus { WAITING, STARTED, FINISHED }

@Serializable
@Entity(tableName = "watch_items")
data class WatchItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val kind: WatchKind = WatchKind.MOVIE,
    val status: WatchStatus = WatchStatus.WAITING,
    val season: Int = 1,
    /** The last episode seen; 0 before the first. */
    val episode: Int = 0,
    /** Episodes in each season, first season first: "10,8,12". 0 or nothing for one not known. */
    @ColumnInfo(defaultValue = "") val seasonLengths: String = "",
    /** 1 to 5, or 0 when not rated. */
    val rating: Int = 0,
    val recommendedBy: String = "",
    /** The service or place it's on, such as "Netflix". */
    val whereTo: String = "",
    val url: String = "",
    val notes: String = "",
    val finishedEpochDay: Long? = null,
    /** The last day it was started, moved on or finished. */
    val touchedEpochDay: Long? = null,
    val createdAtMillis: Long = nowMillis(),
    /** Who made it: a book's author, a game's studio, a film's director. */
    @ColumnInfo(defaultValue = "") val creator: String = "",
    /** How you have it: Paper, Kindle or Audiobook for a book; PS5, PC… for a game. */
    @ColumnInfo(defaultValue = "") val format: String = "",
    /** Where you are: the page (a book), the chapter (an audiobook) or hours played (a game). */
    @ColumnInfo(defaultValue = "0") val progress: Int = 0,
    /** And out of how many: pages or chapters in all, or hours to finish a game; 0 when not known. */
    @ColumnInfo(defaultValue = "0") val progressTotal: Int = 0,
    /** The year it came out; 0 when not known. */
    @ColumnInfo(defaultValue = "0") val year: Int = 0,
    /** Comma-separated, such as "Drama, Romance". */
    @ColumnInfo(defaultValue = "") val genres: String = "",
    /** A film's length, or a series episode's; 0 when not known. */
    @ColumnInfo(defaultValue = "0") val runtimeMinutes: Int = 0,
    /** The original language. */
    @ColumnInfo(defaultValue = "") val language: String = "",
    /** The leads, comma-separated (a game's voice cast, a book's narrator). */
    @ColumnInfo(defaultValue = "") val castNames: String = "",
    /** Two lines on what it's about, without spoilers. */
    @ColumnInfo(defaultValue = "") val synopsis: String = "",
    /** What critics and people gave it, such as "IMDb 8.4 · RT 96%". */
    @ColumnInfo(defaultValue = "") val scores: String = "",
    /** Such as "U/A 13+" or "M". */
    @ColumnInfo(defaultValue = "") val ageRating: String = "",
    /** A few mood words, comma-separated: "slow, tender, bittersweet". */
    @ColumnInfo(defaultValue = "") val vibe: String = "",
    /** Titles like it, comma-separated. */
    @ColumnInfo(defaultValue = "") val similar: String = "",
    /** Its biggest wins. */
    @ColumnInfo(defaultValue = "") val awards: String = "",
    /** One fun fact about it. */
    @ColumnInfo(defaultValue = "") val trivia: String = "",
)

/**
 * Paid work. What's been paid and what it cost aren't stored here: they are the income and expenses
 * that carry its id, so the records and the job can't disagree.
 */
@Serializable
@Entity(tableName = "side_jobs")
data class SideJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val client: String,
    val work: String = "",
    val amountMinor: Long,
    val currency: String = "INR",
    val dueEpochDay: Long? = null,
    /** The day the work was handed over; null while still working on it. */
    val doneEpochDay: Long? = null,
    val notes: String = "",
    val createdAtMillis: Long = nowMillis(),
    /** The clock, tax held back and reminders sent, as JSON: see JobFacts. */
    @ColumnInfo(defaultValue = "''") val facts: String = "",
)

/** A to-do list: "Goa trip", "Room & laptop". */
@Serializable
@Entity(tableName = "todo_lists")
data class TodoListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val emoji: String = "",
    val sortOrder: Int = 0,
    val createdAtMillis: Long = nowMillis(),
    /** Shown on Home. */
    @ColumnInfo(defaultValue = "0") val isPinned: Boolean = false,
    /** Finished with: kept, out of the way. */
    @ColumnInfo(defaultValue = "0") val isArchived: Boolean = false,
    /** The trip this list is for, by name; null when it isn't for one. */
    val tripName: String? = null,
    /** When something with a price is ticked: 0 asks whether to log it, 1 always logs it, 2 never asks. */
    @ColumnInfo(defaultValue = "0") val logMode: Int = 0,
)

/** One line on a list, with an optional note and link ("which shoes"). */
@Serializable
@Entity(tableName = "todo_items", indices = [Index("listId")])
data class TodoItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val listId: Long,
    val text: String,
    val note: String = "",
    val url: String = "",
    val isDone: Boolean = false,
    val doneAtMillis: Long? = null,
    val sortOrder: Int = 0,
    val createdAtMillis: Long = nowMillis(),
    /** Roughly what it costs, for things to buy. */
    val priceMinor: Long? = null,
    /** Unticks itself each morning: a habit. */
    @ColumnInfo(defaultValue = "0") val repeatDaily: Boolean = false,
    /** Days in a row it was done, for a habit. */
    @ColumnInfo(defaultValue = "0") val streak: Int = 0,
    /** The expense logged when it was bought. */
    val expenseTxId: Long? = null,
    /** When to be reminded about it; null for no reminder. */
    val remindAtMillis: Long? = null,
    /** When that reminder went off, so it goes off once. */
    val remindedAtMillis: Long? = null,
)
