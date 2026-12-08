package com.justtrack.app.domain

import java.math.BigDecimal
import java.net.URLEncoder

/** Ways a friend can pay you. Each one turns into a link that opens their payment app or page. */
enum class PayService(val label: String, val hint: String, val takesAmount: Boolean) {
    UPI("UPI", "name@okaxis", true),
    PAYPAL("PayPal.me", "your PayPal.me name", true),
    VENMO("Venmo", "your Venmo username", true),
    CASH_APP("Cash App", "your \$cashtag", true),
    MONZO("Monzo", "your monzo.me name", true),
    REVOLUT("Revolut", "your revolut.me name", false),
    LINK("Other link", "https://…", false),
}

object PayLink {

    private val handlePattern = Regex("""^[A-Za-z0-9._-]{1,64}$""")

    /** Suggested service for a currency, used only as the first choice in setup. */
    fun defaultServiceFor(currency: String): PayService = when (currency.uppercase()) {
        "INR" -> PayService.UPI
        "GBP" -> PayService.MONZO
        "USD" -> PayService.PAYPAL
        else -> PayService.PAYPAL
    }

    /** UPI only carries rupees. Every other service works with any currency or leaves it to the payer. */
    fun supports(service: PayService, currency: String): Boolean =
        service != PayService.UPI || currency.equals("INR", ignoreCase = true)

    /** Strips pasted prefixes ("https://paypal.me/", "@", "$") down to the bare handle. */
    fun cleanHandle(service: PayService, raw: String): String {
        val t = raw.trim()
        return when (service) {
            PayService.UPI -> UpiLink.normalizeId(t)
            PayService.LINK -> t
            else -> t
                .replace(Regex("""^(https?://)?(www\.)?(paypal\.me|venmo\.com(/u)?|cash\.app|monzo\.me|revolut\.me)/""", RegexOption.IGNORE_CASE), "")
                .trimStart('@', '$')
                .substringBefore('/')
                .substringBefore('?')
        }
    }

    fun isValid(service: PayService, raw: String): Boolean {
        val h = cleanHandle(service, raw)
        return when (service) {
            PayService.UPI -> UpiLink.isValidId(h)
            PayService.LINK -> Regex("""^https://\S+\.\S+$""").matches(h)
            else -> handlePattern.matches(h)
        }
    }

    fun requestUri(
        service: PayService,
        handle: String,
        amountMinor: Long,
        currency: String,
        note: String,
        payeeName: String = "",
    ): String {
        require(isValid(service, handle)) { "Not a valid ${service.label} handle" }
        val h = cleanHandle(service, handle)
        val amount = BigDecimal.valueOf(amountMinor, 2).toPlainString()
        val hasAmount = amountMinor > 0L
        return when (service) {
            PayService.UPI -> UpiLink.payUri(h, payeeName, amountMinor, note)
            PayService.PAYPAL -> "https://paypal.me/$h" + if (hasAmount) "/$amount${currency.uppercase()}" else ""
            PayService.VENMO -> buildString {
                append("https://venmo.com/$h?txn=pay")
                if (hasAmount) append("&amount=$amount")
                if (note.isNotBlank()) append("&note=${encode(note.trim())}")
            }
            PayService.CASH_APP -> "https://cash.app/\$$h" + if (hasAmount) "/$amount" else ""
            PayService.MONZO -> buildString {
                append("https://monzo.me/$h")
                if (hasAmount) append("/$amount")
                if (note.isNotBlank()) append("?d=${encode(note.trim())}")
            }
            PayService.REVOLUT -> "https://revolut.me/$h"
            PayService.LINK -> h
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
