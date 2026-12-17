package com.justtrack.app.domain


/**
 * Builds `upi://pay` links that any UPI app (GPay, PhonePe, Paytm, BHIM) opens with the payee,
 * amount and note filled in. The app never moves money; the payer confirms in their own UPI app.
 */
object UpiLink {

    private val idPattern = Regex("""^[A-Za-z0-9._-]{2,256}@[A-Za-z][A-Za-z0-9]{1,63}$""")

    fun isValidId(raw: String): Boolean = idPattern.matches(raw.trim())

    fun normalizeId(raw: String): String = raw.trim().lowercase()

    /** Rupees with exactly two decimals, as UPI apps expect: 120050 -> "1200.50". */
    fun amountText(amountMinor: Long): String = ExactDecimal(amountMinor, 2).plain()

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

    /**
     * The QR on a metro card's back, with [amountMinor] filled in, ready to open in a UPI app.
     * Null when the QR isn't a UPI payment link.
     */
    fun withAmount(qr: String, amountMinor: Long, @Suppress("UNUSED_PARAMETER") note: String = ""): String? {
        val raw = qr.trim()
        if (!raw.lowercase().startsWith("upi://pay?") || amountMinor <= 0L) return null
        // Keep the QR exactly as printed: merchant QRs (Pine Labs, metro cards) are checked by the
        // UPI app, and a changed note or payee makes the payment fail. Only the amount is filled in,
        // and values are encoded properly (some QRs carry raw spaces).
        val params = raw.substringAfter('?').split('&').filter { it.isNotBlank() }
            .filterNot { it.substringBefore('=').lowercase() in setOf("am", "mam") }
            .map { p -> val k = p.substringBefore('='); val v = p.substringAfter('=', ""); "$k=${encode(decode(v))}" }
        if (params.none { it.substringBefore('=').lowercase() == "pa" }) return null
        val hasCurrency = params.any { it.substringBefore('=').lowercase() == "cu" }
        return "upi://pay?" + (params + listOfNotNull("am=${amountText(amountMinor)}", if (hasCurrency) null else "cu=INR")).joinToString("&")
    }

    /** Who a top-up QR pays, for showing: its name, or else its UPI ID. */
    fun payeeOf(qr: String): String? {
        if (!qr.trim().lowercase().startsWith("upi://pay?")) return null
        val params = qr.substringAfter('?').split('&').associate { it.substringBefore('=').lowercase() to it.substringAfter('=', "") }
        val name = params["pn"]?.let { decode(it) }?.trim()?.takeIf { it.isNotEmpty() }
        return name ?: params["pa"]?.takeIf { it.isNotBlank() }
    }

    private fun decode(value: String): String = runCatching {
        val bytes = mutableListOf<Byte>()
        var i = 0
        while (i < value.length) {
            val c = value[i]
            when {
                c == '%' && i + 2 < value.length + 0 && i + 2 <= value.length - 1 -> { bytes += value.substring(i + 1, i + 3).toInt(16).toByte(); i += 3 }
                c == '+' -> { bytes += ' '.code.toByte(); i++ }
                else -> { bytes += c.toString().encodeToByteArray().toList(); i++ }
            }
        }
        bytes.toByteArray().decodeToString()
    }.getOrDefault(value)

    private fun encode(value: String): String =
        UrlEncoding.encode(value).replace("%40", "@")
}
