package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class NoteKindsTest {
    /** What the Python trainer gave for these notes: the app must agree exactly. */
    private val fromTrainer = mapOf(
        "logitec mx master" to ("tech" to 0.9856),
        "scissors" to ("household" to 0.7905),
        "masking tape" to ("household" to 0.9409),
        "biriyani" to ("food" to 0.9603),
        "orange lays" to ("snacks" to 0.4953),
        "dolo 650" to ("health" to 0.9723),
        "uber to office" to ("transport" to 0.9838),
        "jio recharge" to ("recharge" to 0.9962),
        "boat earbuds" to ("tech" to 0.9934),
        "shampoo" to ("toiletry" to 0.9541),
        "harpic" to ("household" to 0.9479),
        "pvr movie" to ("entertainment" to 0.9956),
        "12 eggs" to ("eggs" to 0.9995),
        "sugarcane juice" to ("drinks" to 0.9804),
        "flight to goa" to ("travel" to 0.8162),
        "Gym Fees!!" to ("sports" to 0.9342),
        "a4 sheets" to ("stationery" to 0.9496),
        "pedigree" to ("pets" to 0.9298),
        "bike service" to ("car" to 0.9760),
        "birthday gift" to ("gifts" to 0.9958),
    )

    @Test
    fun matchesTheTrainer() {
        fromTrainer.forEach { (note, expected) ->
            val guess = NoteKinds.guess(note)!!
            assertEquals(note, expected.first, guess.kind)
            assertEquals(note, expected.second, guess.confidence, 0.002)
        }
    }

    private val categories = listOf(1L to "Food", 2L to "House", 3L to "Tech related", 4L to "Toiletry", 5L to "Health", 6L to "College works", 7L to "Snacks")

    @Test
    fun mapsKindsOntoTheUsersCategoriesByName() {
        fun cat(note: String) = NoteKinds.categoryFor(NoteKinds.guess(note)!!.kind, emptyMap(), categories)
        assertEquals(2L, cat("scissors"))
        assertEquals(2L, cat("masking tape"))
        assertEquals(3L, cat("logitec mx master"))
        assertEquals(1L, cat("biriyani"))
        assertEquals(4L, cat("shampoo"))
        assertEquals(5L, cat("dolo 650"))
    }

    @Test
    fun whatTheUserFiledBeforeWins() {
        // This user files stationery under College works.
        val learned = NoteKinds.learn(listOf(Triple("a4 sheets", 6L, 3), Triple("printout", 6L, 4), Triple("pens", 2L, 1)))
        assertEquals(6L, learned["stationery"])
        assertEquals(6L, NoteKinds.categoryFor("stationery", learned, categories))
    }

    @Test
    fun noWordsNoGuess() {
        assertEquals(null, NoteKinds.guess("250"))
        assertEquals(null, NoteKinds.guess("  "))
    }
}
