package com.justtrack.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URI

data class ParsedWishlistShare(
    val title: String,
    val storeName: String,
    val url: String,
    val priceMinor: Long?,
)

object WishlistShareParser {
    private val urlRegex = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val priceRegex = Regex("""(?:₹|Rs\.?|INR)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)

    fun parse(rawText: String, subjectHint: String? = null): ParsedWishlistShare {
        val text = rawText.trim()
        val urlMatch = urlRegex.find(text)
        val url = urlMatch?.value?.trimEnd('.', ',', ')', ']') ?: ""
        val storeName = detectStore(url)

        val priceMinor = priceRegex.find(text)?.groupValues?.getOrNull(1)?.let { numStr ->
            runCatching {
                BigDecimal(numStr.replace(",", ""))
                    .multiply(BigDecimal(100))
                    .setScale(0, RoundingMode.HALF_UP)
                    .toLong()
                    .takeIf { it > 0L }
            }.getOrNull()
        }

        // Extract title from subjectHint, or text before/around the URL, or URL slug
        val cleanedText = text
            .replace(url, "")
            .replace(Regex("""^(?:Check out|Limited-time deal:|Deal of the day:|Take a look at this)\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+on\s+(?:Amazon|Flipkart|Myntra)\.?$""", RegexOption.IGNORE_CASE), "")
            .trim()
            .trim('-', '|', ':', ' ')

        val title = when {
            !subjectHint.isNullOrBlank() && !subjectHint.startsWith("http", ignoreCase = true) ->
                subjectHint.trim().take(120)
            cleanedText.isNotBlank() -> cleanedText.take(120)
            url.isNotBlank() -> extractTitleFromUrlSlug(url) ?: storeName.ifBlank { "Wishlist Item" }
            else -> ""
        }

        return ParsedWishlistShare(
            title = title,
            storeName = storeName,
            url = url,
            priceMinor = priceMinor,
        )
    }

    private fun detectStore(url: String): String {
        if (url.isBlank()) return ""
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull().orEmpty()
        return when {
            host.contains("amazon") || host.contains("amzn.") -> "Amazon"
            host.contains("flipkart") || host.contains("fkrt.") -> "Flipkart"
            host.contains("myntra") -> "Myntra"
            host.contains("ajio") -> "Ajio"
            host.contains("nykaa") -> "Nykaa"
            host.contains("meesho") -> "Meesho"
            host.contains("croma") -> "Croma"
            host.contains("reliancedigital") -> "Reliance Digital"
            host.contains("apple") -> "Apple"
            host.contains("nike") -> "Nike"
            host.contains("decathlon") -> "Decathlon"
            host.contains("ikea") -> "IKEA"
            host.isNotBlank() -> host.removePrefix("www.").substringBefore(".").replaceFirstChar { it.uppercase() }
            else -> ""
        }
    }

    private fun extractTitleFromUrlSlug(url: String): String? {
        val path = runCatching { URI(url).path }.getOrNull().orEmpty()
        val segments = path.split("/").filter { it.isNotBlank() && it.length > 3 }
        val candidate = segments.firstOrNull { seg ->
            seg.contains("-") && !seg.equals("dp", ignoreCase = true) && !seg.startsWith("B0")
        } ?: return null
        return candidate.replace("-", " ").trim().take(80).takeIf { it.isNotBlank() }
    }
}
