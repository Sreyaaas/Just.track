package com.justtrack.app.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Where a return is: from "should I send it back?" to the money landing. */
@Serializable
enum class ReturnStage(val label: String, val done: Boolean = false) {
    DECIDING("Thinking about it"),
    REQUESTED("Return asked for"),
    SENT("Picked up / dropped off"),
    REFUNDED("Refund came", done = true),
    KEPT("Kept it", done = true),
    REJECTED("Return refused", done = true),
    REPLACED("Replacement came", done = true),
    ;

    companion object {
        /** The path a return walks, in order. */
        val path = listOf(DECIDING, REQUESTED, SENT, REFUNDED)
    }
}

/** What went wrong with the order. */
@Serializable
enum class ReturnKind(val label: String) {
    RETURN("Return"),
    CANCELLED("Cancelled"),
    REPLACEMENT("Replacement"),
}

/** How the money comes back. */
@Serializable
enum class RefundWay(val label: String) {
    ORIGINAL("To how I paid"),
    BANK("To a bank account"),
    STORE_CREDIT("Store credit / voucher"),
    WALLET("To a wallet (Amazon Pay…)"),
    CASH("Cash at the store"),
}

@Serializable
data class ReturnEvent(val stage: ReturnStage, val epochDay: Long)

/** Something bought that's going back. */
@Serializable
data class ReturnItem(
    val id: Long,
    val name: String,
    val store: String,
    val amountMinor: Long,
    val currency: String = "INR",
    val boughtEpochDay: Long,
    /** Days the store gives to return it, from the day it was bought or delivered. */
    val windowDays: Int,
    val stage: ReturnStage = ReturnStage.DECIDING,
    val way: RefundWay = RefundWay.ORIGINAL,
    /** Days after it's sent back the money usually takes. */
    val refundDays: Int = 7,
    val pickupEpochDay: Long? = null,
    val orderId: String = "",
    val reason: String = "",
    val notes: String = "",
    val history: List<ReturnEvent> = emptyList(),
    val refundedMinor: Long = 0L,
    /** The entry logged when the money came back. */
    val refundTxId: Long? = null,
    /** The expense it was bought with, if known. */
    val sourceTxId: Long? = null,
    val accountId: Long? = null,
    val kind: ReturnKind = ReturnKind.RETURN,
    /** The expense as it was before the refund was taken off it, to put back on undo. */
    val sourceAmountBefore: Long? = null,
    val sourceNoteBefore: String? = null,
    val sourceOwedBefore: Long? = null,
    val sourceSharesBefore: String? = null,
    /** What friends had paid back on it, and the entries that kept their money for them when it was refunded. */
    val sourceSettledBefore: Long? = null,
    val sourceSettledSharesBefore: String? = null,
    val heldTxIds: List<Long> = emptyList(),
) {
    val lastDayEpoch: Long get() = boughtEpochDay + windowDays
    fun daysLeft(today: Long): Long = lastDayEpoch - today
    fun reached(stage: ReturnStage): Long? = history.lastOrNull { it.stage == stage }?.epochDay

    /** When the money should be back: after it went back, or after it was asked for if it never moved on. */
    val refundDueEpoch: Long? get() = (reached(ReturnStage.SENT) ?: reached(ReturnStage.REQUESTED))?.plus(refundDays)
    fun refundLate(today: Long): Long = if (kind == ReturnKind.REPLACEMENT) 0L else refundDueEpoch?.let { today - it }?.takeIf { stage in listOf(ReturnStage.REQUESTED, ReturnStage.SENT) && it > 0 } ?: 0L

    /** A short tag for the expense it came from: "Cancelled · refund due 22 Dec", "Refunded". */
    fun tag(today: Long, dayText: (Long) -> String): String = when {
        stage == ReturnStage.REFUNDED -> if (kind == ReturnKind.CANCELLED) "Cancelled · refunded" else "Returned · refunded"
        stage == ReturnStage.REPLACED -> "Replaced"
        stage == ReturnStage.KEPT -> "Kept"
        stage == ReturnStage.REJECTED -> "Return refused"
        kind == ReturnKind.REPLACEMENT -> if (stage == ReturnStage.SENT) "Replacement on its way" else "Replacement asked"
        refundLate(today) > 0 -> "${kind.label} · refund late"
        stage == ReturnStage.DECIDING -> "Might return"
        else -> "${kind.label} · refund due ${refundDueEpoch?.let(dayText) ?: "soon"}"
    }
    val isOpen: Boolean get() = !stage.done
    /** Short of what was paid when the refund came: a fee kept, or part of it. */
    val shortMinor: Long get() = if (stage == ReturnStage.REFUNDED) (amountMinor - refundedMinor).coerceAtLeast(0L) else 0L
}

object Returns {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    fun encode(items: List<ReturnItem>): String = json.encodeToString(items)
    /** Null when it can't be read, so an unreadable file is never taken for an empty one. */
    fun decodeOrNull(text: String): List<ReturnItem>? = runCatching { json.decodeFromString<List<ReturnItem>>(text) }.getOrNull()
    fun decode(text: String): List<ReturnItem> = decodeOrNull(text).orEmpty()

    /**
     * Usual return windows and refund times for shops people buy from, as a start: shops change these, and the
     * page says to check. Matched on the shop's name.
     */
    data class Policy(val windowDays: Int, val refundDays: Int, val way: RefundWay = RefundWay.ORIGINAL)

    private val policies = listOf(
        listOf("decathlon") to Policy(90, 7),
        listOf("amazon") to Policy(10, 5),
        listOf("flipkart") to Policy(7, 7),
        listOf("myntra") to Policy(14, 7),
        listOf("ajio") to Policy(15, 7),
        listOf("nykaa") to Policy(15, 7),
        listOf("meesho") to Policy(7, 7),
        listOf("croma", "reliance digital", "vijay sales") to Policy(7, 10),
        listOf("ikea") to Policy(90, 7),
        listOf("h&m", "zara", "uniqlo", "westside", "max", "pantaloons", "lifestyle", "shoppers stop") to Policy(30, 7, RefundWay.STORE_CREDIT),
        listOf("dmart", "big bazaar", "more", "star bazaar") to Policy(7, 1, RefundWay.CASH),
    )

    /** What [store] usually allows; learned from your own returns there first, then the list, else 7 days. */
    fun policyFor(store: String, past: List<ReturnItem> = emptyList()): Policy {
        val s = store.trim().lowercase()
        val base = policies.firstOrNull { (names, _) -> names.any { s.contains(it) } }?.second ?: Policy(7, 7)
        val learned = learnedRefundDays(store, past)
        return if (learned != null) base.copy(refundDays = learned) else base
    }

    fun knows(store: String): Boolean = store.trim().lowercase().let { s -> policies.any { (names, _) -> names.any { s.contains(it) } } }

    /** How many days refunds from [store] have really taken you, once there are a couple to go on. */
    fun learnedRefundDays(store: String, past: List<ReturnItem>): Int? {
        val days = past.filter { it.stage == ReturnStage.REFUNDED && it.store.trim().equals(store.trim(), ignoreCase = true) }.mapNotNull { r ->
            val from = r.reached(ReturnStage.SENT) ?: r.reached(ReturnStage.REQUESTED) ?: return@mapNotNull null
            val to = r.reached(ReturnStage.REFUNDED) ?: return@mapNotNull null
            (to - from).takeIf { it >= 0 }
        }
        return if (days.size >= 2) days.sorted()[days.size / 2].toInt().coerceAtLeast(1) else null
    }

    /** Moves [item] to [stage] on [day], keeping where it's been. */
    fun move(item: ReturnItem, stage: ReturnStage, day: Long): ReturnItem =
        if (item.stage == stage) item else item.copy(stage = stage, history = item.history + ReturnEvent(stage, day))

    fun start(id: Long, name: String, store: String, amountMinor: Long, currency: String, boughtEpochDay: Long, today: Long, past: List<ReturnItem>, sourceTxId: Long? = null, accountId: Long? = null): ReturnItem {
        val policy = policyFor(store, past)
        return ReturnItem(
            id = id, name = name.trim().take(80), store = store.trim().take(60), amountMinor = amountMinor, currency = currency,
            boughtEpochDay = boughtEpochDay, windowDays = policy.windowDays, refundDays = policy.refundDays, way = policy.way,
            history = listOf(ReturnEvent(ReturnStage.DECIDING, today)), sourceTxId = sourceTxId, accountId = accountId,
        )
    }

    /** What needs doing, most urgent first. */
    data class Nudge(val item: ReturnItem, val kind: Kind, val days: Long) {
        enum class Kind { WINDOW_CLOSING, WINDOW_GONE, PICKUP_TODAY, PICKUP_TOMORROW, REFUND_LATE }
        val text: String get() = when (kind) {
            Kind.WINDOW_CLOSING -> if (days == 0L) "Last day to return ${item.name}" else "${days} ${if (days == 1L) "day" else "days"} left to return ${item.name}"
            Kind.WINDOW_GONE -> "The return window for ${item.name} has closed"
            Kind.PICKUP_TODAY -> "${item.name} is being picked up today"
            Kind.PICKUP_TOMORROW -> "${item.name} is being picked up tomorrow: keep it packed"
            Kind.REFUND_LATE -> "Refund for ${item.name} is ${days} ${if (days == 1L) "day" else "days"} late"
        }
    }

    /** Refund days for a cancelled order: food and quick-commerce apps are quick, the rest take about a week. */
    private val quick = listOf("swiggy", "zomato", "zepto", "blinkit", "instamart", "bigbasket", "eatsure", "uber", "ola", "rapido", "dunzo", "swish")

    /** An order that went wrong, from its expense: cancelled (refund on its way), sent back, or swapped for a new one. */
    fun fromOrder(kind: ReturnKind, id: Long, name: String, store: String, amountMinor: Long, currency: String, boughtEpochDay: Long, today: Long, past: List<ReturnItem>, sourceTxId: Long?, accountId: Long?): ReturnItem {
        val base = start(id, name, store, amountMinor, currency, boughtEpochDay, today, past, sourceTxId, accountId)
        val isQuick = quick.any { store.lowercase().contains(it) || name.lowercase().contains(it) }
        return base.copy(
            kind = kind,
            stage = ReturnStage.REQUESTED,
            history = listOf(ReturnEvent(ReturnStage.REQUESTED, today)),
            refundDays = when (kind) {
                ReturnKind.CANCELLED -> if (isQuick) 3 else (learnedRefundDays(store, past) ?: 5)
                else -> base.refundDays
            },
        )
    }

    fun nudges(items: List<ReturnItem>, today: Long): List<Nudge> = items.filter { it.isOpen }.mapNotNull { r ->
        val left = r.daysLeft(today)
        when {
            r.stage == ReturnStage.DECIDING && left in 0..3 -> Nudge(r, Nudge.Kind.WINDOW_CLOSING, left)
            r.stage == ReturnStage.DECIDING && left in -3..-1 -> Nudge(r, Nudge.Kind.WINDOW_GONE, -left)
            r.stage == ReturnStage.REQUESTED && r.pickupEpochDay == today -> Nudge(r, Nudge.Kind.PICKUP_TODAY, 0)
            r.stage == ReturnStage.REQUESTED && r.pickupEpochDay == today + 1 -> Nudge(r, Nudge.Kind.PICKUP_TOMORROW, 1)
            r.refundLate(today) > 0 -> Nudge(r, Nudge.Kind.REFUND_LATE, r.refundLate(today))
            else -> null
        }
    }.sortedWith(compareBy({ it.kind.ordinal != 0 }, { it.days }))

    /** Totals for the page's header. */
    data class Summary(val waitingMinor: Long, val openCount: Int, val refundedThisYearMinor: Long, val lostMinor: Long, val keptCount: Int)

    fun summary(items: List<ReturnItem>, yearStartEpochDay: Long): Summary = Summary(
        waitingMinor = items.filter { it.kind != ReturnKind.REPLACEMENT && (it.stage == ReturnStage.REQUESTED || it.stage == ReturnStage.SENT) }.sumOf { it.amountMinor },
        openCount = items.count { it.isOpen },
        refundedThisYearMinor = items.filter { it.stage == ReturnStage.REFUNDED && (it.reached(ReturnStage.REFUNDED) ?: 0L) >= yearStartEpochDay }.sumOf { it.refundedMinor },
        lostMinor = items.sumOf { it.shortMinor },
        keptCount = items.count { it.stage == ReturnStage.KEPT },
    )

    /** A message to the store's support, ready to paste. */
    fun chaser(item: ReturnItem, today: Long, dayText: (Long) -> String): String = buildString {
        append("Hi, I returned ")
        append(item.name)
        item.orderId.takeIf { it.isNotBlank() }?.let { append(" (order ").append(it).append(")") }
        (item.reached(ReturnStage.SENT) ?: item.reached(ReturnStage.REQUESTED))?.let { append(" on ").append(dayText(it)) }
        append(" and haven't received the refund of ")
        append(MoneyFormat.format(item.amountMinor, item.currency))
        append(" yet.")
        val late = item.refundLate(today)
        if (late > 0) append(" It's ").append(late).append(if (late == 1L) " day" else " days").append(" past the refund time.")
        append(" Could you please check and share the refund status / reference number? Thanks.")
    }
}
