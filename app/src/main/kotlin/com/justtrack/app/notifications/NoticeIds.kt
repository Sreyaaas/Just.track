package com.justtrack.app.notifications

/**
 * Every notification number range, in one place, so two kinds never share one (one would replace the other).
 * Each per-item kind takes its base plus the item's number below a million.
 */
internal object NoticeIds {
    const val CHAT = 1_000_000
    const val BILL = 2_000_000
    const val SETTLE_UP = 3_000_000
    const val TRIP_OVER = 4_000_000
    const val REFUND = 5_000_000
    const val CARD = 6_000_000
    const val COUPON = 7_000_000
    const val RETURN = 8_000_000
    const val JOB = 9_000_000
    const val LIST = 10_000_000
    const val UNUSED = 11_000_000
    const val TICKET = 12_000_000
    const val ON_ME = 13_000_000
    /** Card limit and fee notices: this plus a million per kind. */
    const val CARD_KINDS = 60_000_000

    val all = listOf(CHAT, BILL, SETTLE_UP, TRIP_OVER, REFUND, CARD, COUPON, RETURN, JOB, LIST, UNUSED, TICKET, ON_ME)

    fun of(base: Int, id: Long) = base + (id % 1_000_000).toInt()
}
