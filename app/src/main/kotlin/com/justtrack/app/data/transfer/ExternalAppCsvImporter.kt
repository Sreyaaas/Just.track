package com.justtrack.app.data.transfer

import com.justtrack.app.data.local.TransactionType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

enum class MigrationSource(
    val displayName: String,
    val subtitle: String,
    val packageHint: String,
) {
    MONEFY(
        displayName = "Monefy",
        subtitle = "Monefy CSV export",
        packageHint = "Monefy → Settings → Export to file",
    ),
    MONEY_MANAGER(
        displayName = "Money Manager",
        subtitle = "Realbyte backup file (.mmbak)",
        packageHint = "Money Manager → More → Backup → Backup/restore on device → Data Backup",
    ),
    WALLET_MANAGER(
        displayName = "Wallet Manager",
        subtitle = "KTW Apps Budget Tracker CSV",
        packageHint = "Wallet Manager → Settings → Export CSV",
    ),
    ;

    /** A small badge in each app's own colour, so people spot their app at a glance. */
    val badge: String get() = when (this) { MONEFY -> "M"; MONEY_MANAGER -> "MM"; WALLET_MANAGER -> "W" }
    /** Package names of the app, so its own icon can be shown when it's installed. */
    val packages: List<String> get() = when (this) {
        MONEFY -> listOf("com.monefy.app.lite", "com.monefy.app.pro")
        MONEY_MANAGER -> listOf("com.realbyteapps.moneymanagerfree", "com.realbyteapps.moneymanager")
        WALLET_MANAGER -> listOf("com.ktwapps.walletmanager")
    }
    val badgeColor: Long get() = when (this) { MONEFY -> 0xFF2E9E5B; MONEY_MANAGER -> 0xFFF4574A; WALLET_MANAGER -> 0xFF3B6FD8 }
}

object ExternalAppCsvImporter {

    private val walletDateTimeFormatters = listOf(
        DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm"),
        DateTimeFormatter.ofPattern("d/M/yyyy, H:mm"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"),
        DateTimeFormatter.ofPattern("dd-MM-yyyy, HH:mm"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
    )

    fun parse(source: MigrationSource, csvContent: String): MonefyCsvParseResult = when (source) {
        MigrationSource.MONEFY -> MonefyCsvParser.parse(csvContent).copy(sourceName = source.displayName)
        MigrationSource.WALLET_MANAGER -> parseWalletManagerCsv(csvContent)
        MigrationSource.MONEY_MANAGER -> error("Money Manager backups are read from the file, not as text")
    }

    /**
     * Parses CSV exported from Wallet Manager / Budget Tracker (`com.ktwapps.walletmanager`):
     * Header: `"Date","Type","Category","Amount","Currency","Memo","Wallet"`
     * Transfers use `"FromWallet -> ToWallet"` in the `Wallet` column.
     */
    fun parseWalletManagerCsv(csvContent: String): MonefyCsvParseResult {
        val cleanContent = csvContent.removePrefix("\uFEFF")
        val rawLines = MonefyCsvParser.splitCsvRecords(cleanContent)
        if (rawLines.isEmpty()) {
            return MonefyCsvParseResult(
                rows = emptyList(),
                skippedRows = 0,
                accountsFound = emptySet(),
                expenseCategoriesFound = emptySet(),
                incomeCategoriesFound = emptySet(),
                earliestDate = null,
                latestDate = null,
                warnings = listOf("The selected CSV file is empty."),
                sourceName = MigrationSource.WALLET_MANAGER.displayName,
            )
        }

        val delimiter = MonefyCsvParser.detectDelimiter(rawLines.first())
        val firstFields = MonefyCsvParser.parseCsvLine(rawLines.first(), delimiter).map { it.trim().lowercase() }
        val hasHeader = firstFields.any { it == "date" || it == "type" || it == "wallet" || it == "memo" }

        val dateIdx = if (hasHeader) firstFields.indexOfFirst { it == "date" }.takeIf { it >= 0 } ?: 0 else 0
        val typeIdx = if (hasHeader) firstFields.indexOfFirst { it == "type" }.takeIf { it >= 0 } ?: 1 else 1
        val categoryIdx = if (hasHeader) firstFields.indexOfFirst { it == "category" }.takeIf { it >= 0 } ?: 2 else 2
        val amountIdx = if (hasHeader) firstFields.indexOfFirst { it == "amount" }.takeIf { it >= 0 } ?: 3 else 3
        val currencyIdx = if (hasHeader) firstFields.indexOfFirst { it == "currency" }.takeIf { it >= 0 } ?: 4 else 4
        val memoIdx = if (hasHeader) firstFields.indexOfFirst { it == "memo" || it == "note" || it == "notes" || it == "description" }.takeIf { it >= 0 } ?: 5 else 5
        val walletIdx = if (hasHeader) firstFields.indexOfFirst { it == "wallet" || it == "account" }.takeIf { it >= 0 } ?: 6 else 6

        val startIdx = if (hasHeader) 1 else 0
        val parsedRows = mutableListOf<ParsedMonefyRow>()
        val accounts = linkedSetOf<String>()
        val expenseCategories = linkedSetOf<String>()
        val incomeCategories = linkedSetOf<String>()
        val warnings = mutableListOf<String>()
        var skipped = 0
        var transfersCount = 0

        for (i in startIdx until rawLines.size) {
            val line = rawLines[i]
            if (line.isBlank()) continue

            val fields = MonefyCsvParser.parseCsvLine(line, delimiter)
            val rawDate = fields.getOrNull(dateIdx)?.trim().orEmpty()
            val rawType = fields.getOrNull(typeIdx)?.trim().orEmpty()
            val rawCategory = fields.getOrNull(categoryIdx)?.trim().orEmpty()
            val rawAmount = fields.getOrNull(amountIdx)?.trim().orEmpty()
            val rawCurrency = fields.getOrNull(currencyIdx)?.trim().orEmpty().ifEmpty { "INR" }
            val rawMemo = fields.getOrNull(memoIdx)?.trim().orEmpty()
            val rawWallet = fields.getOrNull(walletIdx)?.trim().orEmpty()

            val (date, millis) = parseDateAndMillis(rawDate)
            val signedMinor = MonefyCsvParser.parseSignedAmountMinor(rawAmount)

            if (date == null || signedMinor == null || signedMinor == 0L || rawWallet.isEmpty()) {
                skipped++
                if (warnings.size < 5) {
                    warnings.add("Skipped row ${i + 1}: invalid date/amount/wallet.")
                }
                continue
            }

            val absMinor = kotlin.math.abs(signedMinor)
            val isTransfer = rawType.equals("Transfer", ignoreCase = true) || rawWallet.contains("->")
            if (isTransfer && rawWallet.contains("->")) {
                val parts = rawWallet.split("->", limit = 2)
                val fromWallet = parts[0].trim()
                val toWallet = parts.getOrNull(1)?.trim().orEmpty()
                if (fromWallet.isNotEmpty() && toWallet.isNotEmpty()) {
                    accounts.add(fromWallet)
                    accounts.add(toWallet)
                    transfersCount++
                    parsedRows.add(
                        ParsedMonefyRow(
                            date = date,
                            accountName = fromWallet,
                            categoryName = "Transfer",
                            amountMinor = absMinor,
                            type = TransactionType.TRANSFER,
                            currency = rawCurrency.uppercase(),
                            description = rawMemo,
                            transferToAccountName = toWallet,
                            timestampMillis = millis,
                        ),
                    )
                    continue
                }
            }

            val txType = when {
                rawType.equals("Income", ignoreCase = true) -> TransactionType.INCOME
                rawType.equals("Expense", ignoreCase = true) -> TransactionType.EXPENSE
                signedMinor < 0L -> TransactionType.EXPENSE
                else -> TransactionType.INCOME
            }
            val categoryName = rawCategory.ifEmpty {
                if (txType == TransactionType.EXPENSE) "Others" else "Other Income"
            }

            accounts.add(rawWallet)
            if (txType == TransactionType.EXPENSE) {
                expenseCategories.add(categoryName)
            } else {
                incomeCategories.add(categoryName)
            }

            parsedRows.add(
                ParsedMonefyRow(
                    date = date,
                    accountName = rawWallet,
                    categoryName = categoryName,
                    amountMinor = absMinor,
                    type = txType,
                    currency = rawCurrency.uppercase(),
                    description = rawMemo,
                    transferToAccountName = null,
                    timestampMillis = millis,
                ),
            )
        }

        return MonefyCsvParseResult(
            rows = parsedRows,
            skippedRows = skipped,
            accountsFound = accounts,
            expenseCategoriesFound = expenseCategories,
            incomeCategoriesFound = incomeCategories,
            earliestDate = parsedRows.minOfOrNull { it.date },
            latestDate = parsedRows.maxOfOrNull { it.date },
            warnings = warnings,
            sourceName = MigrationSource.WALLET_MANAGER.displayName,
            transfersCount = transfersCount,
        )
    }

    private fun parseDateAndMillis(raw: String): Pair<LocalDate?, Long?> {
        val text = raw.trim()
        if (text.isEmpty()) return null to null
        val zone = ZoneId.systemDefault()
        for (formatter in walletDateTimeFormatters) {
            try {
                val ldt = LocalDateTime.parse(text, formatter)
                return ldt.toLocalDate() to ldt.atZone(zone).toInstant().toEpochMilli()
            } catch (_: DateTimeParseException) {
            }
        }
        val dateOnly = MonefyCsvParser.parseDate(text)
        return dateOnly to dateOnly?.atStartOfDay(zone)?.toInstant()?.toEpochMilli()
    }
}
