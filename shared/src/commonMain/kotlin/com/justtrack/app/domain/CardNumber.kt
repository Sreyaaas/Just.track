package com.justtrack.app.domain

import kotlinx.datetime.LocalDate

/** What's printed on a card. Kept only in the phone's safe, so it's never part of the database, a backup or a log. */
class CardSecrets(val number: String, val expiry: String = "", val cvv: String = "") {
    val lastFour: String get() = number.takeLast(4)

    /** "6521 1234 5678 9012", or the way Amex groups its fifteen. */
    val grouped: String
        get() = if (number.length == 15) listOf(number.take(4), number.drop(4).take(6), number.drop(10)).joinToString(" ") else number.chunked(4).joinToString(" ")

    fun encode(): String = listOf(number, expiry, cvv).joinToString("|")

    /** So it can't end up in a log or a crash report by accident. */
    override fun toString() = "CardSecrets(hidden)"

    companion object {
        fun decode(text: String): CardSecrets? = text.split('|').takeIf { it.size == 3 }?.let { (number, expiry, cvv) -> CardSecrets(number, expiry, cvv) }

        fun digits(text: String) = text.filter { it in '0'..'9' }

        /** Card numbers end in a digit worked out from the others, which catches most typing mistakes. */
        fun isNumber(digits: String): Boolean {
            if (digits.length !in 12..19 || digits.any { it !in '0'..'9' } || digits.all { it == '0' }) return false
            return digits.reversed().mapIndexed { i, c -> (c - '0').let { if (i % 2 == 0) it else if (it > 4) it * 2 - 9 else it * 2 } }.sum() % 10 == 0
        }

        /** Metro cards number themselves their own way, so any printed number will do. */
        fun isPrintedNumber(digits: String): Boolean = digits.length in 6..20 && digits.all { it in '0'..'9' }

        /** "0829", "8/29" and "08/2029" as "08/29". Null when it isn't a month and a year. */
        fun expiryOf(text: String): String? {
            val bits = text.split('/', '-', ' ').filter { it.isNotBlank() }
            val (month, year) = when {
                bits.size == 2 -> bits[0] to bits[1].takeLast(2)
                bits.size == 1 && bits[0].length == 4 -> bits[0].take(2) to bits[0].drop(2)
                else -> return null
            }
            if (month.toIntOrNull() !in 1..12 || year.length != 2 || year.toIntOrNull() == null) return null
            return month.padStart(2, '0') + "/" + year
        }
    }
}

/**
 * Reads the number and expiry off a contactless card the way a shop's machine does, with the amount at zero and
 * without finishing a payment. The three digits on the back aren't on the chip, so no phone can read those.
 */
object CardNumberReader {
    /** [ask] may throw when the card moves away. That's passed on, so it can be tried again. */
    fun read(id: String, today: LocalDate = todayLocal(), ask: (ByteArray) -> ByteArray): CardSecrets? {
        for (machine in MACHINES) {
            // Each try starts by choosing the app on the card again, because a card that said no stays that way.
            val chosen = Tlv.body(ask(TappedCard.askForLabel(id))) ?: return null
            val list = Tlv.find(chosen, 0x9F38)
            val wanted = list?.let { answerTo(it, machine, today) } ?: ByteArray(0)
            val options = Tlv.body(ask(command(0x80, 0xA8, 0, 0, byteArrayOf(0x83.toByte(), wanted.size.toByte()) + wanted)))
            if (options != null) {
                secretsIn(listOf(options))?.let { return it }
                // Where its records are: in their own part, or after two bytes of flags in the older format.
                val places = Tlv.find(options, 0x94) ?: Tlv.find(options, 0x80)?.drop(2)?.toByteArray()
                if (places != null) pointedTo(places, ask)?.let { return it }
            }
            // With nothing to fill in, asking again would be the same question.
            if (list == null) break
        }
        Tlv.body(ask(TappedCard.askForLabel(id))) ?: return null
        return usualPlaces(ask)
    }

    private fun pointedTo(places: ByteArray, ask: (ByteArray) -> ByteArray): CardSecrets? {
        val records = mutableListOf<ByteArray>()
        for (i in 0..places.size - 4 step 4) {
            val file = (places[i].toInt() and 0xFF) shr 3
            for (number in (places[i + 1].toInt() and 0xFF)..(places[i + 2].toInt() and 0xFF)) {
                if (records.size >= MOST_RECORDS) break
                Tlv.body(ask(record(file, number)))?.let { records += it }
                secretsIn(records)?.takeIf { it.expiry.isNotEmpty() }?.let { return it }
            }
        }
        return secretsIn(records)
    }

    /** Some cards that refuse a machine still let their records be read, and most keep the number in the first few. */
    private fun usualPlaces(ask: (ByteArray) -> ByteArray): CardSecrets? {
        val records = mutableListOf<ByteArray>()
        for (file in 1..3) for (number in 1..4) {
            records += Tlv.body(ask(record(file, number))) ?: break
            secretsIn(records)?.takeIf { it.expiry.isNotEmpty() }?.let { return it }
        }
        return secretsIn(records)
    }

    private fun record(file: Int, number: Int) = byteArrayOf(0x00, 0xB2.toByte(), number.toByte(), ((file shl 3) or 4).toByte(), 0x00)

    private fun secretsIn(records: List<ByteArray>): CardSecrets? {
        fun find(tag: Int) = records.firstNotNullOfOrNull { Tlv.find(it, tag) }?.let(Tlv::hex)
        // The magnetic stripe's copy: the number, a D, then the year and month.
        val stripe = find(0x57)?.split('D')?.takeIf { it.size == 2 }
        val number = (find(0x5A)?.trimEnd('F') ?: stripe?.first()).orEmpty()
        if (!CardSecrets.isNumber(number)) return null
        val ends = (find(0x5F24) ?: stripe?.last()).orEmpty().take(4)
        return CardSecrets(number, if (ends.length == 4) CardSecrets.expiryOf(ends.drop(2) + ends.take(2)).orEmpty() else "")
    }

    /** Fills in what the card asks a machine for. Anything it doesn't need to know is sent as zeros. */
    private fun answerTo(list: ByteArray, machine: ByteArray, today: LocalDate): ByteArray {
        var out = ByteArray(0)
        var i = 0
        while (i < list.size) {
            var tag = list[i++].toInt() and 0xFF
            if (tag and 0x1F == 0x1F && i < list.size) tag = (tag shl 8) or (list[i++].toInt() and 0xFF)
            val size = list.getOrNull(i++)?.let { it.toInt() and 0xFF } ?: break
            val value = when (tag) {
                0x9F66 -> machine
                0x9F1A, 0x5F2A -> byteArrayOf(0x03, 0x56)
                // A card checks this against the dates it's good for.
                0x9A -> byteArrayOf(twoDigits(today.year % 100), twoDigits(today.month.ordinal + 1), twoDigits(today.day))
                0x9F33 -> byteArrayOf(0xE0.toByte(), 0xF8.toByte(), 0xC8.toByte())
                0x9F37 -> byteArrayOf(0x4A, 0x54, 0x52, 0x4B)
                0x9F35 -> byteArrayOf(0x22)
                else -> ByteArray(0)
            }
            out += value.copyOf(size)
        }
        return out
    }

    /** 26 as 0x26, which is how cards write numbers. */
    private fun twoDigits(n: Int) = ((n / 10 shl 4) or n % 10).toByte()

    private fun command(a: Int, b: Int, c: Int, d: Int, data: ByteArray) =
        byteArrayOf(a.toByte(), b.toByte(), c.toByte(), d.toByte(), data.size.toByte()) + data + 0x00

    private const val MOST_RECORDS = 16

    /** The kinds of shop machine to say this is, until the card likes one. They all have to go online, so a card never spends its own stored money. */
    private val MACHINES = listOf(
        byteArrayOf(0x36, 0x80.toByte(), 0x40, 0x00),
        byteArrayOf(0xB6.toByte(), 0xA0.toByte(), 0xC0.toByte(), 0x00),
    )
}

/** The tagged parts that cards answer in. */
internal object Tlv {
    private val holders = setOf(0x6F, 0xA5, 0xBF0C, 0x61, 0x70, 0x77)

    /** An answer without its ending, or null when the card said no. */
    fun body(answer: ByteArray): ByteArray? =
        if (answer.size > 2 && answer[answer.size - 2] == 0x90.toByte() && answer.last() == 0.toByte()) answer.copyOf(answer.size - 2) else null

    fun find(bytes: ByteArray, tag: Int): ByteArray? = parts(bytes).firstNotNullOfOrNull { (t, value) ->
        when (t) {
            tag -> value
            in holders -> find(value, tag)
            else -> null
        }
    }

    /** Splits an answer into its tagged parts. Stops at the first one that doesn't add up. */
    fun parts(bytes: ByteArray): List<Pair<Int, ByteArray>> {
        val found = mutableListOf<Pair<Int, ByteArray>>()
        var i = 0
        fun next(): Int? = bytes.getOrNull(i++)?.let { it.toInt() and 0xFF }
        while (i < bytes.size) {
            var tag = next() ?: break
            if (tag and 0x1F == 0x1F) tag = (tag shl 8) or (next() ?: break)
            var length = next() ?: break
            if (length > 0x80) {
                val more = length and 0x7F
                if (more > 2) break
                length = 0
                repeat(more) { length = (length shl 8) or (next() ?: return found) }
            }
            if (i + length > bytes.size) break
            found += tag to bytes.copyOfRange(i, i + length)
            i += length
        }
        return found
    }

    fun hex(bytes: ByteArray) = bytes.joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }.uppercase()
}
