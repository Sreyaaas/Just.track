package com.justtrack.app.domain

import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.SavedItemPresetEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import kotlin.math.max
import kotlin.math.min

data class ItemSuggestion(
    val title: String,
    val normalizedKey: String,
    val categoryId: Long?,
    val categoryName: String?,
    val txType: TransactionType,
    val lastAmountMinor: Long,
    val currency: String,
    val useCount: Int,
    val isPinned: Boolean,
    val lastUsedMillis: Long,
)

object ItemPresetMatcher {
    private val separatorRegex = Regex("""[+&/\-_,.()\[\]{}:;|]+""")
    private val whitespaceRegex = Regex("""\s+""")
    private val stopWords = setOf("and", "with", "from", "at", "in", "the", "for", "of", "to", "n")

    fun normalizeKey(raw: String): String {
        val cleaned = raw.trim()
            .lowercase()
            .replace(separatorRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()
        if (cleaned.isEmpty()) return ""
        val tokens = cleaned.split(" ").filter { it.isNotBlank() && it !in stopWords }
        return if (tokens.isNotEmpty()) tokens.joinToString(" ") else cleaned
    }

    fun tokenize(raw: String): List<String> =
        normalizeKey(raw).split(" ").filter { it.isNotBlank() }

    fun buildCandidates(
        savedPresets: List<SavedItemPresetEntity>,
        transactions: List<TransactionDetailRow>,
        categories: List<CategoryEntity>,
        txType: TransactionType,
    ): List<ItemSuggestion> {
        val catNameById = categories.associate { it.id to it.name }
        val byKey = linkedMapOf<String, ItemSuggestion>()

        savedPresets
            .filter { it.txType == txType }
            .forEach { preset ->
                val key = preset.normalizedKey.ifBlank { normalizeKey(preset.title) }
                if (key.isBlank()) return@forEach
                byKey[key] = ItemSuggestion(
                    title = preset.title,
                    normalizedKey = key,
                    categoryId = preset.categoryId,
                    categoryName = preset.categoryId?.let { catNameById[it] },
                    txType = preset.txType,
                    lastAmountMinor = preset.defaultAmountMinor,
                    currency = preset.currency,
                    useCount = preset.useCount,
                    isPinned = preset.isPinned,
                    lastUsedMillis = preset.lastUsedMillis,
                )
            }

        transactions
            .asSequence()
            .filter { it.type == txType && it.description.isNotBlank() && it.amountMinor > 0L }
            .groupBy { normalizeKey(it.description) }
            .forEach { (key, group) ->
                if (key.isBlank() || key.length < 2) return@forEach
                val latest = group.maxByOrNull { it.createdAtMillis } ?: return@forEach
                val bestTitle = group
                    .groupingBy { it.description.trim() }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key
                    ?: latest.description.trim()
                val existing = byKey[key]
                if (existing == null) {
                    byKey[key] = ItemSuggestion(
                        title = bestTitle,
                        normalizedKey = key,
                        categoryId = latest.categoryId,
                        categoryName = latest.categoryName,
                        txType = txType,
                        lastAmountMinor = latest.amountMinor,
                        currency = latest.currency,
                        useCount = group.size,
                        isPinned = false,
                        lastUsedMillis = latest.createdAtMillis,
                    )
                } else if (group.size > existing.useCount) {
                    byKey[key] = existing.copy(
                        useCount = group.size,
                        lastUsedMillis = max(existing.lastUsedMillis, latest.createdAtMillis),
                        lastAmountMinor = if (existing.lastAmountMinor > 0L) existing.lastAmountMinor else latest.amountMinor,
                    )
                }
            }

        return byKey.values.sortedWith(
            compareByDescending<ItemSuggestion> { it.isPinned }
                .thenByDescending { it.useCount }
                .thenByDescending { it.lastUsedMillis },
        )
    }

    fun suggestMatches(
        query: String,
        candidates: List<ItemSuggestion>,
        limit: Int = 6,
    ): List<ItemSuggestion> {
        val normQuery = normalizeKey(query)
        if (normQuery.isEmpty()) {
            return candidates.take(limit)
        }
        val queryTokens = normQuery.split(" ").filter { it.isNotBlank() }
        if (queryTokens.isEmpty()) return candidates.take(limit)

        return candidates.mapNotNull { candidate ->
            val candTokens = candidate.normalizedKey.split(" ").filter { it.isNotBlank() }
            if (candTokens.isEmpty()) return@mapNotNull null

            val score = scoreCandidate(normQuery, queryTokens, candidate.normalizedKey, candTokens, candidate)
            if (score > 0.0) candidate to score else null
        }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    private fun scoreCandidate(
        normQuery: String,
        queryTokens: List<String>,
        normCand: String,
        candTokens: List<String>,
        candidate: ItemSuggestion,
    ): Double {
        if (normCand == normQuery) {
            return 200.0 + habitBoost(candidate)
        }

        var tokenSum = 0.0
        var matchedTokens = 0
        for (qt in queryTokens) {
            var bestTokenScore = 0.0
            for (ct in candTokens) {
                val s = when {
                    ct == qt -> 1.0
                    ct.startsWith(qt) -> 0.92
                    qt.length >= 3 && ct.contains(qt) -> 0.80
                    qt.length >= 3 && ct.length >= 3 -> {
                        val dist = levenshtein(qt, ct)
                        val maxLen = max(qt.length, ct.length)
                        val ratio = 1.0 - (dist.toDouble() / maxLen.toDouble())
                        if (ratio >= 0.62) ratio * 0.85 else 0.0
                    }
                    else -> 0.0
                }
                if (s > bestTokenScore) bestTokenScore = s
            }
            if (bestTokenScore > 0.0) {
                matchedTokens++
                tokenSum += bestTokenScore
            }
        }

        val coverage = matchedTokens.toDouble() / queryTokens.size.toDouble()
        val containsWhole = normCand.contains(normQuery)
        if (!containsWhole && coverage < 0.5) {
            return 0.0
        }

        val avgTokenScore = tokenSum / queryTokens.size.toDouble()
        val prefixBonus = if (normCand.startsWith(normQuery)) 35.0 else if (containsWhole) 18.0 else 0.0
        return (avgTokenScore * 100.0) + (coverage * 25.0) + prefixBonus + habitBoost(candidate)
    }

    private fun habitBoost(candidate: ItemSuggestion): Double {
        val pinBonus = if (candidate.isPinned) 18.0 else 0.0
        val freqBonus = min(candidate.useCount, 25) * 1.2
        return pinBonus + freqBonus
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost,
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
