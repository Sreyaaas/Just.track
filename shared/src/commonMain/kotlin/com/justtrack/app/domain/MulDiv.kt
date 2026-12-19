package com.justtrack.app.domain

/** a × b ÷ c, rounded down, for amounts of zero or more, without overflowing in between. Plain Kotlin, so iOS builds too. */
object MulDiv {
    fun of(a: Long, b: Long, c: Long): Long {
        if (c <= 0L || a <= 0L || b <= 0L) return 0L
        if (a <= Long.MAX_VALUE / b) return a * b / c // exact: every amount this app really sees
        // a = q·c + r, so a·b/c = q·b + r·b/c, with r < c.
        val q = a / c
        val r = a % c
        val rest = if (r == 0L || b <= Long.MAX_VALUE / r) r * b / c else (r.toDouble() * b / c).toLong()
        return q * b + rest
    }
}
