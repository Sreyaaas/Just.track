package com.justtrack.app.domain

import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.domain.CardReminders.Choices
import com.justtrack.app.domain.CardReminders.Kind
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardRemindersTest {
    private val card = CardEntity(id = 1, name = "Axis", kind = CardKind.CREDIT, accountId = 1, limitMinor = 100_000, billDay = 1, dueDay = 20, feeMinor = 50_000, feeEpochDay = LocalDate.parse("2025-12-27").toEpochDay(), feeWaivedAtMinor = 900_000)
    private fun on(day: String, owed: Long = 20_000, choices: Choices = Choices(), card: CardEntity = this.card) = LocalDate.parse(day).let { today ->
        CardReminders.on(card, CreditCards.standing(card, -owed, emptyList(), today), CardReminders.fee(card, emptyList(), today), choices, today)
    }
    private fun kinds(day: String, owed: Long = 20_000, choices: Choices = Choices(fee = false)) = on(day, owed, choices).map { it.first }

    @Test
    fun `a bill is mentioned when it's ready, before it's due and after`() {
        assertEquals(listOf(Kind.READY), kinds("2026-12-02"))
        assertEquals(listOf(Kind.DUE), kinds("2026-12-17"))
        assertEquals(listOf(Kind.DUE), kinds("2026-12-20"))
        assertEquals(emptyList<Kind>(), kinds("2026-12-18"))
        assertEquals(listOf(Kind.UNPAID), kinds("2026-12-21"))
        assertEquals(listOf(Kind.UNPAID), kinds("2026-12-23"))
        assertEquals("a paid bill stays quiet", emptyList<Kind>(), kinds("2026-12-20", owed = 0))
    }

    @Test
    fun `only what was picked`() {
        assertEquals(listOf(Kind.DUE), kinds("2026-12-18", choices = Choices(daysBefore = setOf(2), fee = false)))
        assertEquals(emptyList<Kind>(), kinds("2026-12-20", choices = Choices(daysBefore = emptySet(), fee = false)))
        assertEquals(emptyList<Kind>(), kinds("2026-12-02", choices = Choices(billReady = false, fee = false)))
        assertEquals(listOf(Kind.LIMIT), kinds("2026-12-10", owed = 80_000))
        assertEquals(emptyList<Kind>(), kinds("2026-12-10", owed = 80_000, choices = Choices(limitPercent = null, fee = false)))
    }

    @Test
    fun `the yearly fee comes round again, with what's left to spend`() {
        val (kind, notice) = on("2026-12-20", owed = 0, choices = Choices(daysBefore = emptySet())).single()
        assertEquals(Kind.FEE, kind)
        assertEquals("Axis yearly fee in 7 days", notice.title)
        assertTrue(notice.text, "9,000" in notice.text && "500" in notice.text)
    }
}
