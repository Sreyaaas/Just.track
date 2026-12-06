package com.justtrack.app.data.transfer

import com.justtrack.app.data.local.TransactionType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MonefyCsvParserTest {

    @Test
    fun parseMonefySampleWithDuplicateCurrencyHeadersAndCommas() {
        val csv = """
            date,account,category,amount,currency,converted amount,currency,description
            18-10-2023,Bank account,Food,-120,INR,-120,INR,Olala dinner
            18-10-2023,Bank account,Transport,"-1,250",INR,"-1,250",INR,Bus to Bangalore
            19-10-2023,Bank account,Friends(recieve),500,INR,500,INR,"Returned, lunch"
            20-10-2023,Cash,Eggs,-75.50,INR,-75.50,INR,Morning eggs
        """.trimIndent()

        val result = MonefyCsvParser.parse(csv)
        assertEquals(4, result.rows.size)
        assertEquals(0, result.skippedRows)
        assertEquals(LocalDate.of(2023, 10, 18), result.earliestDate)
        assertEquals(LocalDate.of(2023, 10, 20), result.latestDate)

        assertEquals(TransactionType.EXPENSE, result.rows[0].type)
        assertEquals(12000L, result.rows[0].amountMinor)
        assertEquals("Food", result.rows[0].categoryName)

        assertEquals(125000L, result.rows[1].amountMinor)
        assertEquals("Bus to Bangalore", result.rows[1].description)

        assertEquals(TransactionType.INCOME, result.rows[2].type)
        assertEquals("Friends(recieve)", result.rows[2].categoryName)
        assertEquals("Returned, lunch", result.rows[2].description)

        assertEquals(7550L, result.rows[3].amountMinor)
        assertTrue(result.accountsFound.containsAll(listOf("Bank account", "Cash")))
    }

    @Test
    fun parseHandlesSemicolonDelimiterAndUtf8Bom() {
        val csv = "\uFEFFdate;account;category;amount;currency;converted amount;currency;description\n" +
            "06/12/2026;Bank account;Petrol;-300;INR;-300;INR;Full tank\n"

        val result = MonefyCsvParser.parse(csv)
        assertEquals(1, result.rows.size)
        assertEquals(LocalDate.of(2026, 12, 6), result.rows[0].date)
        assertEquals("Petrol", result.rows[0].categoryName)
        assertEquals(30000L, result.rows[0].amountMinor)
    }
}
