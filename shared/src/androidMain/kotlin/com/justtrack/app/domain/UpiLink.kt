package com.justtrack.app.domain

import java.math.BigDecimal
import java.net.URLEncoder

/**
 * Builds `upi://pay` links that any UPI app (GPay, PhonePe, Paytm, BHIM) opens with the payee,
 * amount and note filled in. The app never moves money; the payer confirms in their own UPI app.
 */
object UpiLink {

    private val idPattern = Regex("""^[A-Za-z0-9._-]{2,256}@[A-Za-z][A-Za-z0-9]{1,63}$""")

    fun isValidId(raw: String): Boolean = idPattern.matches(raw.trim())

    fun normalizeId(raw: String): String = raw.trim().lowercase()

    /** Rupees with exactly two decimals, as UPI apps expect: 120050 -> "1200.50". */
    fun amountText(amountMinor: Long): String = BigDecimal.valueOf(amountMinor, 2).toPlainString()

    fun payUri(payeeId: String, payeeName: String, amountMinor: Long, note: String): String {
        require(isValidId(payeeId)) { "Not a UPI ID: $payeeId" }
        require(amountMinor > 0L) { "Amount must be positive" }
        val params = buildList {
            add("pa" to normalizeId(payeeId))
            payeeName.trim().takeIf { it.isNotEmpty() }?.let { add("pn" to it.take(50)) }
            add("am" to amountText(amountMinor))
            add("cu" to "INR")
            note.trim().takeIf { it.isNotEmpty() }?.let { add("tn" to it.take(50)) }
        }
        return "upi://pay?" + params.joinToString("&") { (k, v) -> "$k=${encode(v)}" }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20").replace("%40", "@")
}
