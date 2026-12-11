package com.justtrack.app.domain

import com.justtrack.app.data.local.CardKind

/**
 * What a contactless card says about itself when it's held to the phone: what it is ("RuPay Prepaid"), and its number
 * and expiry when the card gives them out. The name on it is never asked for.
 */
data class TappedCard(val kind: CardKind, val name: String, val note: String, val secrets: CardSecrets? = null) {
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
            return all(Tlv.parts(answer.copyOf(answer.size - 2)), 0x61).mapNotNull { entry ->
                val inside = Tlv.parts(entry)
                val id = inside.firstOrNull { it.first == 0x4F }?.second ?: return@mapNotNull null
                Use(Tlv.hex(id), inside.firstOrNull { it.first == 0x50 }?.second?.let(::plain).orEmpty())
            }
        }

        /** The labels in a card's answer to [askForLabel]. */
        fun labelIn(answer: ByteArray): String {
            if (!accepted(answer)) return ""
            val top = Tlv.parts(answer.copyOf(answer.size - 2))
            return (all(top, 0x50) + all(top, 0x9F12)).joinToString(" ", transform = ::plain).trim()
        }

        private fun accepted(answer: ByteArray) = answer.size > 2 && answer[answer.size - 2] == 0x90.toByte() && answer.last() == 0.toByte()

        private fun all(parts: List<Pair<Int, ByteArray>>, tag: Int): List<ByteArray> = parts.flatMap { (t, value) ->
            when (t) {
                tag -> listOf(value)
                0x6F, 0xA5, 0xBF0C, 0x61 -> all(Tlv.parts(value), tag)
                else -> emptyList()
            }
        }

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
