package com.justtrack.app.data.transfer

import com.justtrack.app.data.local.TransactionType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletManagerCsvParserTest {

    @Test
    fun `parses wallet manager expense, income, transfer, quoted commas and emojis cleanly`() {
        val csv = """
            "Date","Type","Category","Amount","Currency","Memo","Wallet"
            "30/11/2026, 18:13","Expense","Transportation","-1900.00","INR","metro card","Main Bank"
            "10/11/2026, 21:39","Expense","Entertainment","-952.50","INR","dinner, snacks 🙄","Main Bank"
            "02/11/2026, 08:59","Transfer","Transfer","5000.00","INR","wallet topup","Main Bank -> Wallet"
            "02/11/2026, 00:00","Income","Salary","50000.00","INR","monthly pay","Main Bank"
        """.trimIndent()

        val result = ExternalAppCsvImporter.parse(MigrationSource.WALLET_MANAGER, csv)

        assertEquals("Wallet Manager", result.sourceName)
        assertEquals(4, result.rows.size)
        assertEquals(0, result.skippedRows)
        assertEquals(1, result.transfersCount)
        assertEquals(setOf("Main Bank", "Wallet"), result.accountsFound)
        assertTrue("Transportation" in result.expenseCategoriesFound)
        assertTrue("Salary" in result.incomeCategoriesFound)

        val exp1 = result.rows[0]
        assertEquals(LocalDate.of(2026, 11, 30), exp1.date)
        assertEquals(TransactionType.EXPENSE, exp1.type)
        assertEquals(190000L, exp1.amountMinor)
        assertEquals("metro card", exp1.description)

        val exp2 = result.rows[1]
        assertEquals(95250L, exp2.amountMinor)
        assertEquals("dinner, snacks 🙄", exp2.description)

        val transfer = result.rows[2]
        assertEquals(TransactionType.TRANSFER, transfer.type)
        assertEquals("Main Bank", transfer.accountName)
        assertEquals("Wallet", transfer.transferToAccountName)
        assertEquals(500000L, transfer.amountMinor)

        val inc = result.rows[3]
        assertEquals(TransactionType.INCOME, inc.type)
        assertEquals(5000000L, inc.amountMinor)
    }
}
