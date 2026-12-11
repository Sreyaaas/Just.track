package com.justtrack.app.domain

import com.justtrack.app.data.local.CardKind

/**
 * What a contactless card says about itself when it's held to the phone. A card lists what it is ("RuPay Prepaid")
 * before anyone asks for its number, and the app stops there: the number, name and expiry are never asked for.
 */
data class TappedCard(val kind: CardKind, val name: String, val note: String) {
    /** One thing the card can be used as. [id] is in hex. */
    data class Use(val id: String, val label: String)

    companion object {
        /** Asks the card for the list of what it can be used as. */
        val askForUses: ByteArray = select("2PAY.SYS.DDF01".encodeToByteArray())

        /** Asks one of those for its full label. */
        fun askForLabel(id: String): ByteArray = select(id.chunked(2).map { it.toInt(16).toByte() }.toByteArray())

        private fun select(name: ByteArray) = byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, name.size.toByte()) + name + 0x00

        /** A travel card from before the RuPay ones, which says nothing else about itself. */
        val OLD_TRAVEL_CARD = TappedCard(CardKind.METRO, "", "Looks like a travel card. Pick which one it is.")

        fun of(uses: List<Use>): TappedCard? {
            val (use, network) = uses.firstNotNullOfOrNull { use ->
                NETWORKS.firstOrNull { use.id.uppercase().startsWith(it.first) }?.let { use to it.second }
            } ?: return null
            val label = uses.filter { it.id == use.id }.joinToString(" ") { it.label }.lowercase()
            val type = listOf("prepaid", "credit", "debit").firstOrNull { it in label }
            if (network == RUPAY && (type == "prepaid" || METRO_WORDS.any { it in label })) {
                val design = MetroDesign.fromName(label)
                return if (design == MetroDesign.PLAIN) {
                    TappedCard(CardKind.METRO, "", "It's a RuPay prepaid card. Pick which one it is.")
                } else {
                    TappedCard(CardKind.METRO, design.label, "Found your ${design.label} card.")
                }
            }
            val name = listOfNotNull(network, type, "card").joinToString(" ")
            val ask = if (network == RUPAY && type == null) "If it's for the metro, pick Metro card." else "Add your bank's name to tell it apart."
            return TappedCard(CardKind.BANK, name, "It's a $name. $ask")
        }

        /** The uses in a card's answer to [askForUses]. */
        fun usesIn(answer: ByteArray): List<Use> {
            if (!accepted(answer)) return emptyList()
            return all(parts(answer.copyOf(answer.size - 2)), 0x61).mapNotNull { entry ->
                val inside = parts(entry)
                val id = inside.firstOrNull { it.first == 0x4F }?.second ?: return@mapNotNull null
                Use(hex(id), inside.firstOrNull { it.first == 0x50 }?.second?.let(::plain).orEmpty())
            }
        }

        /** The labels in a card's answer to [askForLabel]. */
        fun labelIn(answer: ByteArray): String {
            if (!accepted(answer)) return ""
            val top = parts(answer.copyOf(answer.size - 2))
            return (all(top, 0x50) + all(top, 0x9F12)).joinToString(" ", transform = ::plain).trim()
        }

        private fun accepted(answer: ByteArray) = answer.size > 2 && answer[answer.size - 2] == 0x90.toByte() && answer.last() == 0.toByte()

        private fun all(parts: List<Pair<Int, ByteArray>>, tag: Int): List<ByteArray> = parts.flatMap { (t, value) ->
            when (t) {
                tag -> listOf(value)
                0x6F, 0xA5, 0xBF0C, 0x61 -> all(parts(value), tag)
                else -> emptyList()
            }
        }

        /** Splits an answer into its tagged parts. Stops at the first one that doesn't add up. */
        private fun parts(bytes: ByteArray): List<Pair<Int, ByteArray>> {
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

        private fun hex(bytes: ByteArray) = bytes.joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }.uppercase()

        private fun plain(bytes: ByteArray) = bytes.map { it.toInt().toChar() }.filter { it in ' '..'~' }.joinToString("").trim()

        private const val RUPAY = "RuPay"
        private val METRO_WORDS = listOf("ncmc", "transit", "metro", "yatra", "on the go", "on-the-go")
        private val NETWORKS = listOf(
            "A000000524" to RUPAY,
            "A000000003" to "Visa",
            "A000000004" to "Mastercard",
            "A000000025" to "Amex",
            "A000000152" to "Diners",
        )
    }
}
