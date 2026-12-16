package com.justtrack.app.data.transfer

import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

data class ParsedMonefyRow(
    val date: LocalDate,
    val accountName: String,
    val categoryName: String,
    val amountMinor: Long,
    val type: TransactionType,
    val currency: String,
    val description: String,
    val transferToAccountName: String? = null,
    val timestampMillis: Long? = null,
)

data class MonefyCsvParseResult(
    val rows: List<ParsedMonefyRow>,
    val skippedRows: Int,
    val accountsFound: Set<String>,
    val expenseCategoriesFound: Set<String>,
    val incomeCategoriesFound: Set<String>,
    val earliestDate: LocalDate?,
    val latestDate: LocalDate?,
    val warnings: List<String>,
    val sourceName: String = "Monefy",
    val transfersCount: Int = 0,
    /** Starting balance per account name, in minor units (Money Manager backups). */
    val openingBalances: Map<String, Long> = emptyMap(),
)

object MonefyCsvParser {
    private val dateFormatters = listOf(
        DateTimeFormatter.ofPattern("dd-MM-yyyy"),
        DateTimeFormatter.ofPattern("d-M-yyyy"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ofPattern("d/M/yyyy"),
        DateTimeFormatter.ofPattern("dd.MM.yyyy"),
        DateTimeFormatter.ofPattern("d.M.yyyy"),
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("dd-MM-yy"),
        DateTimeFormatter.ofPattern("dd/MM/yy"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy"),
        DateTimeFormatter.ofPattern("MM-dd-yyyy"),
    )

    fun parse(csvContent: String): MonefyCsvParseResult {
        val cleanContent = csvContent.removePrefix("\uFEFF")
        val rawLines = splitCsvRecords(cleanContent)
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
            )
        }

        val delimiter = detectDelimiter(rawLines.first())
        val firstFields = parseCsvLine(rawLines.first(), delimiter).map { it.trim() }
        val hasHeader = firstFields.any {
            it.equals("date", ignoreCase = true) ||
                it.equals("account", ignoreCase = true) ||
                it.equals("category", ignoreCase = true) ||
                it.equals("amount", ignoreCase = true)
        }

        val colMap = if (hasHeader) buildColumnMapping(firstFields) else defaultMonefyMapping()
        val dataStartIdx = if (hasHeader) 1 else 0

        val parsedRows = mutableListOf<ParsedMonefyRow>()
        var skipped = 0
        val warnings = mutableListOf<String>()
        val accounts = linkedSetOf<String>()
        val expenseCategories = linkedSetOf<String>()
        val incomeCategories = linkedSetOf<String>()

        for (i in dataStartIdx until rawLines.size) {
            val line = rawLines[i]
            if (line.isBlank()) continue

            val fields = parseCsvLine(line, delimiter)
            val rawDate = fields.getOrNull(colMap.dateIdx)?.trim().orEmpty()
            val rawAccount = fields.getOrNull(colMap.accountIdx)?.trim().orEmpty()
            val rawCategory = fields.getOrNull(colMap.categoryIdx)?.trim().orEmpty()
            val rawAmount = fields.getOrNull(colMap.amountIdx)?.trim().orEmpty()
            val rawConverted = fields.getOrNull(colMap.convertedAmountIdx)?.trim().orEmpty()
            val rawCurrency = fields.getOrNull(colMap.currencyIdx)?.trim().orEmpty()
            val rawConvertedCurrency = fields.getOrNull(colMap.convertedCurrencyIdx)?.trim().orEmpty()
            val rawDesc = fields.getOrNull(colMap.descriptionIdx)?.trim().orEmpty()

            val parsedDate = parseDate(rawDate)
            val signedMinor = parseSignedAmountMinor(rawAmount) ?: parseSignedAmountMinor(rawConverted)

            if (parsedDate == null || signedMinor == null || signedMinor == 0L || rawAccount.isEmpty()) {
                skipped++
                if (warnings.size < 5) {
                    warnings.add("Skipped row ${i + 1}: invalid date/amount/account.")
                }
                continue
            }

            val txType = if (signedMinor < 0L) TransactionType.EXPENSE else TransactionType.INCOME
            val absMinor = kotlin.math.abs(signedMinor)
            val categoryName = rawCategory.ifEmpty {
                if (txType == TransactionType.EXPENSE) "Uncategorized" else "Other Income"
            }
            val currency = rawCurrency.ifEmpty { rawConvertedCurrency }.ifEmpty { "INR" }

            accounts.add(rawAccount)
            if (txType == TransactionType.EXPENSE) {
                expenseCategories.add(categoryName)
            } else {
                incomeCategories.add(categoryName)
            }

            parsedRows.add(
                ParsedMonefyRow(
                    date = parsedDate,
                    accountName = rawAccount,
                    categoryName = categoryName,
                    amountMinor = absMinor,
                    type = txType,
                    currency = currency.uppercase(),
                    description = rawDesc,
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
        )
    }

    private data class ColumnMapping(
        val dateIdx: Int,
        val accountIdx: Int,
        val categoryIdx: Int,
        val amountIdx: Int,
        val currencyIdx: Int,
        val convertedAmountIdx: Int,
        val convertedCurrencyIdx: Int,
        val descriptionIdx: Int,
    )

    private fun defaultMonefyMapping() = ColumnMapping(
        dateIdx = 0,
        accountIdx = 1,
        categoryIdx = 2,
        amountIdx = 3,
        currencyIdx = 4,
        convertedAmountIdx = 5,
        convertedCurrencyIdx = 6,
        descriptionIdx = 7,
    )

    /**
     * Handles Monefy's duplicate `currency` header:
     * `date, account, category, amount, currency, converted amount, currency, description`
     */
    private fun buildColumnMapping(headers: List<String>): ColumnMapping {
        val lower = headers.map { it.lowercase().trim() }
        val dateIdx = lower.indexOfFirst { it == "date" }.takeIf { it >= 0 } ?: 0
        val accountIdx = lower.indexOfFirst { it == "account" }.takeIf { it >= 0 } ?: 1
        val categoryIdx = lower.indexOfFirst { it == "category" }.takeIf { it >= 0 } ?: 2
        val amountIdx = lower.indexOfFirst { it == "amount" }.takeIf { it >= 0 } ?: 3
        val currencyIdx = lower.indexOfFirst { it == "currency" }.takeIf { it >= 0 } ?: 4
        val convertedAmountIdx = lower.indexOfFirst { it.contains("converted") }.takeIf { it >= 0 } ?: 5
        val convertedCurrencyIdx = lower.indexOfLast { it == "currency" }.takeIf { it > currencyIdx } ?: 6
        val descriptionIdx = lower.indexOfFirst { it == "description" || it == "note" || it == "notes" }
            .takeIf { it >= 0 } ?: 7

        return ColumnMapping(
            dateIdx = dateIdx,
            accountIdx = accountIdx,
            categoryIdx = categoryIdx,
            amountIdx = amountIdx,
            currencyIdx = currencyIdx,
            convertedAmountIdx = convertedAmountIdx,
            convertedCurrencyIdx = convertedCurrencyIdx,
            descriptionIdx = descriptionIdx,
        )
    }

    internal fun parseDate(raw: String): LocalDate? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        for (formatter in dateFormatters) {
            try {
                return LocalDate.parse(text, formatter)
            } catch (_: DateTimeParseException) {
            }
        }
        return null
    }

    internal fun parseSignedAmountMinor(raw: String): Long? {
        if (raw.isBlank()) return null
        // Strip currency symbols, spaces, and thousands grouping commas while keeping sign and decimal point.
        val cleaned = raw.trim()
            .replace("₹", "")
            .replace("$", "")
            .replace("€", "")
            .replace("£", "")
            .replace(" ", "")
            .replace("\u00A0", "")
            .replace(",", "")
        val decimal = cleaned.toBigDecimalOrNull() ?: return null
        return decimal.multiply(BigDecimal(100))
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
    }

    internal fun detectDelimiter(headerLine: String): Char {
        val commaCount = headerLine.count { it == ',' }
        val semiCount = headerLine.count { it == ';' }
        val tabCount = headerLine.count { it == '\t' }
        return when {
            semiCount > commaCount && semiCount >= tabCount -> ';'
            tabCount > commaCount && tabCount > semiCount -> '\t'
            else -> ','
        }
    }

    internal fun splitCsvRecords(content: String): List<String> {
        val records = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < content.length) {
            val c = content[i]
            when (c) {
                '"' -> {
                    current.append(c)
                    if (inQuotes && i + 1 < content.length && content[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                '\r' -> {
                    if (!inQuotes) {
                        if (i + 1 < content.length && content[i + 1] == '\n') i++
                        records.add(current.toString())
                        current.setLength(0)
                    } else {
                        current.append(c)
                    }
                }
                '\n' -> {
                    if (!inQuotes) {
                        records.add(current.toString())
                        current.setLength(0)
                    } else {
                        current.append(c)
                    }
                }
                else -> current.append(c)
            }
            i++
        }
        if (current.isNotEmpty()) {
            records.add(current.toString())
        }
        return records
    }

    internal fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == delimiter && !inQuotes -> {
                    fields.add(current.toString())
                    current.setLength(0)
                }
                else -> current.append(c)
            }
            i++
        }
        fields.add(current.toString())
        return fields
    }

    fun inferCategoryType(type: TransactionType): CategoryType =
        if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
}
