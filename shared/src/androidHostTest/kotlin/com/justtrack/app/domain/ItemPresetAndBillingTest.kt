package com.justtrack.app.domain

import com.justtrack.app.data.local.BillingCycle
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RecurringBillKind
import com.justtrack.app.data.local.SavedItemPresetEntity
import com.justtrack.app.data.local.TransactionType
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemPresetAndBillingTest {

    @Test
    fun fuzzyMatcherFindsCanonicalChapathiEggCurryForVariants() {
        val candidates = listOf(
            ItemSuggestion(
                title = "Chapathi & Egg Curry",
                normalizedKey = ItemPresetMatcher.normalizeKey("Chapathi & Egg Curry"),
                categoryId = 1L,
                categoryName = "Food",
                txType = TransactionType.EXPENSE,
                lastAmountMinor = 12_000L,
                currency = "INR",
                useCount = 8,
                isPinned = true,
                lastUsedMillis = 1000L,
            ),
            ItemSuggestion(
                title = "Chicken Biryani - Paradise",
                normalizedKey = ItemPresetMatcher.normalizeKey("Chicken Biryani - Paradise"),
                categoryId = 1L,
                categoryName = "Food",
                txType = TransactionType.EXPENSE,
                lastAmountMinor = 28_000L,
                currency = "INR",
                useCount = 5,
                isPinned = false,
                lastUsedMillis = 900L,
            ),
        )

        val typoQuery = ItemPresetMatcher.suggestMatches("chapti egg curry", candidates)
        assertTrue(typoQuery.isNotEmpty())
        assertEquals("Chapathi & Egg Curry", typoQuery.first().title)

        val andQuery = ItemPresetMatcher.suggestMatches("chapati and egg", candidates)
        assertTrue(andQuery.isNotEmpty())
        assertEquals("Chapathi & Egg Curry", andQuery.first().title)
    }

    @Test
    fun billingCycleAdvancesAndComputesMonthlyEquivalent() {
        val jan15 = LocalDate.of(2026, 1, 15).toEpochDay()
        val feb15 = LocalDate.of(2026, 2, 15).toEpochDay()
        assertEquals(feb15, BillingCycleHelper.advanceDueDate(jan15, BillingCycle.MONTHLY))

        val yearlyBill = RecurringBillEntity(
            name = "Prime",
            kind = RecurringBillKind.SUBSCRIPTION,
            amountMinor = 149_900L,
            billingCycle = BillingCycle.YEARLY,
            nextDueEpochDay = jan15,
            isActive = true,
        )
        assertEquals(149_900L / 12L, BillingCycleHelper.monthlyEquivalentMinor(yearlyBill))
        assertEquals(149_900L, BillingCycleHelper.yearlyEquivalentMinor(yearlyBill))
    }
}
