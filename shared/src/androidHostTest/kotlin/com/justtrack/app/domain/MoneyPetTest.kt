package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyPetTest {
    private fun mood(last: Long?, spent: Long = 0, budget: Long = 0) = MoneyPet.mood(last, 100, spent, budget, 15, 30)

    @Test
    fun `it cries when the money goes too fast, even if nothing was logged lately`() {
        assertEquals(PetMood.WORRIED, mood(100, 101, 100))
        assertEquals(PetMood.WORRIED, mood(100, 80, 100))
        assertEquals(PetMood.WORRIED, mood(90, 101, 100))
        assertEquals(PetMood.HAPPY, mood(100, 50, 100))
        assertEquals(PetMood.THRILLED, mood(100, 10, 100))
    }

    @Test
    fun `it sleeps after three quiet days, and is calm with no budget`() {
        assertEquals(PetMood.SLEEPY, mood(97, 10, 100))
        assertEquals(PetMood.CALM, mood(100))
        assertEquals(PetMood.CALM, mood(null))
    }
}
