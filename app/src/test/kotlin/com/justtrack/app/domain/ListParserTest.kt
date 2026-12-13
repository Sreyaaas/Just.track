package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ListParserTest {
    @Test
    fun whatsAppMessage() {
        val text = """
            [14/12, 9:30 pm] Rahul: bro for goa get these
            1. sunscreen
            2. 2 towels, chips and coke
            - charger pls
            ok thanks 👍
        """.trimIndent()
        assertEquals(listOf("Sunscreen", "2 towels", "Chips", "Coke", "Charger"), ListParser.parse(text))
    }

    @Test
    fun exportedChatLines() {
        val text = "14/12/25, 21:30 - Priya: need eggs, bread & milk\n14/12/25, 21:31 - Priya: also maggi 🙏\n14/12/25, 21:31 - Me: ok"
        assertEquals(listOf("Eggs", "Bread", "Milk", "Maggi"), ListParser.parse(text))
    }

    @Test
    fun leadInBeforeAColon() {
        assertEquals(listOf("Shampoo", "Soap", "Toothpaste"), ListParser.parse("Can you buy these: shampoo, soap and toothpaste"))
        // A colon that isn't a lead-in stays.
        assertEquals(listOf("Shoes: size 9"), ListParser.parse("Shoes: size 9"))
    }

    @Test
    fun bulletsCheckboxesAndLinks() {
        val text = "• clean room\n☐ clean laptop\n[ ] shoe cleaning\n✅ go for a walk\nhttps://www.amazon.in/dp/B0ABC"
        assertEquals(listOf("Clean room", "Clean laptop", "Shoe cleaning", "Go for a walk", "https://www.amazon.in/dp/B0ABC"), ListParser.parse(text))
    }

    @Test
    fun duplicatesAndFiller() {
        assertEquals(listOf("Lays", "Kurkure"), ListParser.parse("lays\nLays\nkurkure\n👍\n<Media omitted>\nhaha"))
    }
}
