package com.justtrack.app.domain

import com.justtrack.app.data.local.TodoItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListAiTest {
    @Test
    fun `a made list keeps its name, notes and prices`() {
        val made = ListAi.read("List: Biryani night\nEmoji: 🍚\n\n1. **Item:** Basmati rice, 1 kg\nPrice: ₹120-150\nNote: Aged, not new\n\nItem: Onions, 1 kg\nPrice: 1,040.50\n\nItem: Marinate overnight\nPrice: \n\nItem: onions, 1 kg")
        assertEquals("Biryani night" to "🍚", made.name to made.emoji)
        assertEquals(listOf(ListAi.Thing("Basmati rice, 1 kg", "Aged, not new", 15_000L), ListAi.Thing("Onions, 1 kg", "", 104_050L), ListAi.Thing("Marinate overnight")), made.things)
        assertTrue(ListAi.read("Sure! Here is some text").things.isEmpty())
    }

    @Test
    fun `shop-ready orders without losing anything or overwriting what was typed`() {
        val items = listOf("Milk", "Rice", "Soap").mapIndexed { i, t -> TodoItemEntity(id = i + 1L, listId = 1, text = t, sortOrder = i + 5, priceMinor = if (t == "Rice") 9_900 else null, note = if (t == "Milk") "Toned" else "") }
        val placed = ListAi.readShop("Number: 2\nAisle: Staples\nPrice: 80\n\nNumber: 1\nAisle: Dairy\nPrice: 60\n\nNumber: 7\nAisle: Nowhere", items)
        val ready = ListAi.shopReady(items, placed)
        assertEquals(listOf("Rice", "Milk", "Soap"), ready.sortedBy { it.sortOrder }.map { it.text })
        assertEquals(9_900L, ready[0].priceMinor)
        assertEquals("Toned" to 6_000L, ready[1].note to ready[1].priceMinor)
        assertNull(ready[2].priceMinor)
    }
}
