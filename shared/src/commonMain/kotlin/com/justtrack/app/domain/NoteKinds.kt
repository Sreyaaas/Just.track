package com.justtrack.app.domain

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Guesses what kind of thing a note is ("logitech mx master" → tech, "biriyani" → food) with a
 * small model that ships in the app and runs offline. It knows general kinds, not the user's own
 * categories: [NoteKinds.categoryFor] maps a kind onto them, first from what the user filed
 * before, then by the category's name.
 *
 * The model is a linear classifier over hashed words and letter groups, trained on a hand-written
 * list of everyday Indian items and brands plus filtered Wikidata (CC0) names. Its trainer must
 * turn text into features exactly as [features] does.
 */
object NoteKinds {
    class Guess(val kind: String, val confidence: Double)

    private class Model(val kinds: List<String>, val dim: Int, val scales: FloatArray, val biases: FloatArray, val weights: ByteArray)

    private val model: Model by lazy { load() }

    @OptIn(ExperimentalEncodingApi::class)
    private fun load(): Model {
        val bytes = Base64.decode(NoteModelData.parts.joinToString(""))
        var at = 0
        fun int(): Int {
            var v = 0
            for (i in 0 until 4) v = v or ((bytes[at + i].toInt() and 0xFF) shl (8 * i))
            at += 4
            return v
        }
        fun float(): Float = Float.fromBits(int())
        check(bytes.decodeToString(0, 4) == "JTNC") { "Not a note model" }
        at = 4
        int() // version
        val count = int()
        val dim = int()
        val kinds = List(count) {
            val len = bytes[at].toInt() and 0xFF
            bytes.decodeToString(at + 1, at + 1 + len).also { at += 1 + len }
        }
        val scales = FloatArray(count) { float() }
        val biases = FloatArray(count) { float() }
        return Model(kinds, dim, scales, biases, bytes.copyOfRange(at, at + count * dim))
    }

    val kinds: List<String> get() = model.kinds

    /** The likeliest kind, or null when the note has no words to go on. */
    fun guess(note: String): Guess? {
        val m = model
        val f = features(note, m.dim)
        if (f.isEmpty()) return null
        val scores = DoubleArray(m.kinds.size) { k ->
            var s = m.biases[k].toDouble()
            val row = k * m.dim
            val scale = m.scales[k].toDouble()
            for ((i, v) in f) s += m.weights[row + i] * scale * v
            s
        }
        val top = scores.max()
        val e = scores.map { exp(it - top) }
        val best = scores.indices.maxBy { scores[it] }
        return Guess(m.kinds[best], e[best] / e.sum())
    }

    internal fun features(text: String, dim: Int): Map<Int, Double> {
        val tokens = text.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
            .split(' ').filter { it.isNotEmpty() && !it.all(Char::isDigit) }
        val out = HashMap<Int, Int>()
        fun add(feature: String) {
            val i = (fnv(feature) % dim.toUInt()).toInt()
            out[i] = (out[i] ?: 0) + 1
        }
        for (t in tokens) {
            add("w|$t")
            val p = "<$t>"
            for (n in 3..5) for (i in 0..p.length - n) add("c|" + p.substring(i, i + n))
        }
        for (i in 0 until tokens.size - 1) add("b|${tokens[i]}_${tokens[i + 1]}")
        val z = sqrt(out.values.sumOf { it.toDouble() * it }).takeIf { it > 0 } ?: 1.0
        return out.mapValues { it.value / z }
    }

    private fun fnv(s: String): UInt {
        var h = 0x811C9DC5u
        for (b in s.encodeToByteArray()) {
            h = h xor (b.toUInt() and 0xFFu)
            h *= 0x01000193u
        }
        return h
    }

    /** Category names that fit a kind when the user hasn't filed one like it before. */
    private val names = mapOf(
        "food" to listOf("food", "eating out", "meals", "restaurant"),
        "snacks" to listOf("snacks", "snack", "food"),
        "drinks" to listOf("drinks", "beverages", "food"),
        "groceries" to listOf("groceries", "grocery", "food"),
        "eggs" to listOf("eggs", "groceries"),
        "tech" to listOf("tech related", "tech", "electronics", "gadgets"),
        "recharge" to listOf("recharge", "communications", "bills", "tech related"),
        "household" to listOf("house", "household", "home"),
        "stationery" to listOf("stationery", "house", "household", "college works", "education"),
        "toiletry" to listOf("toiletry", "toiletries", "personal care"),
        "health" to listOf("health", "medical", "medicine"),
        "transport" to listOf("transport", "taxi", "travel"),
        "fuel" to listOf("petrol", "fuel", "car", "transport"),
        "travel" to listOf("trip", "travel", "holiday"),
        "clothes" to listOf("clothes", "clothing", "shopping"),
        "entertainment" to listOf("entertainment", "fun", "movies"),
        "bills" to listOf("bills", "rent", "house"),
        "education" to listOf("college works", "education", "college", "studies"),
        "books" to listOf("books", "ts.books", "education"),
        "sports" to listOf("sports", "fitness", "gym"),
        "pets" to listOf("pets", "pet"),
        "car" to listOf("car", "vehicle", "bike", "transport"),
        "gifts" to listOf("gifts", "gift"),
    )

    /** How sure the model must be before it's suggested. */
    const val SURE = 0.55

    /**
     * Which kinds the user files where: each past note the model is sure about counts towards
     * its category. A kind goes to the category that holds most of it.
     */
    fun learn(history: List<Triple<String, Long, Int>>): Map<String, Long> {
        val counts = HashMap<String, HashMap<Long, Int>>()
        for ((note, categoryId, n) in history) {
            val g = guess(note)?.takeIf { it.confidence >= SURE } ?: continue
            val byCat = counts.getOrPut(g.kind) { HashMap() }
            byCat[categoryId] = (byCat[categoryId] ?: 0) + n
        }
        return counts.mapNotNull { (kind, byCat) ->
            val total = byCat.values.sum()
            val (cat, n) = byCat.maxBy { it.value }
            if (n >= 2 && n * 10 >= total * 4) kind to cat else null
        }.toMap()
    }

    /** The category for [kind]: where the user filed this kind before, else one named for it. */
    fun categoryFor(kind: String, learned: Map<String, Long>, categories: List<Pair<Long, String>>): Long? {
        learned[kind]?.takeIf { id -> categories.any { it.first == id } }?.let { return it }
        for (name in names[kind].orEmpty()) {
            categories.firstOrNull { it.second.trim().equals(name, ignoreCase = true) }?.let { return it.first }
        }
        return null
    }
}
