package com.justtrack.app.data.transfer

import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupAccountDto(
    val id: Long,
    val name: String,
    val initialBalanceMinor: Long,
    val currency: String,
    val iconKey: String,
    val colorHex: Long,
    val sortOrder: Int,
)

@Serializable
data class BackupCategoryDto(
    val id: Long,
    val name: String,
    val type: String,
    val iconKey: String,
    val colorHex: Long,
    val isCustom: Boolean,
    val isArchived: Boolean,
    val pinnedForWidget: Boolean,
    val sortOrder: Int,
)

@Serializable
data class BackupTransactionDto(
    val id: Long,
    val accountId: Long,
    val categoryId: Long?,
    val type: String,
    val transferAccountId: Long?,
    val amountMinor: Long,
    val currency: String,
    val dateEpochDay: Long,
    val createdAtMillis: Long,
    val description: String,
    val tripTag: String? = null,
    val excludeFromBudget: Boolean = false,
    val tripSplitWith: String? = null,
    val tripOwedMinor: Long = 0L,
    val tripSplitShares: String? = null,
    val tripPaidBy: String? = null,
    val tripSettledMinor: Long = 0L,
    val tripSettledShares: String? = null,
)

@Serializable
data class BackupInvestmentDto(
    val id: Long,
    val name: String,
    val kind: String,
    val investedMinor: Long,
    val currentValueMinor: Long,
    val currency: String,
    val dateEpochDay: Long,
    val notes: String,
    val updatedAtMillis: Long,
)

@Serializable
data class BackupTripDto(
    val id: Long,
    val name: String,
    val startDateEpochDay: Long? = null,
    val endDateEpochDay: Long? = null,
    val notes: String = "",
    val membersCsv: String = "",
    val budgetMinor: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Serializable
data class JustTrackBackupPayload(
    val version: Int = 4,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val accounts: List<BackupAccountDto>,
    val categories: List<BackupCategoryDto>,
    val transactions: List<BackupTransactionDto>,
    val investments: List<BackupInvestmentDto> = emptyList(),
    val trips: List<BackupTripDto> = emptyList(),
)

object JsonBackupManager {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private val csvDateFormat = DateTimeFormatter.ofPattern("dd-MM-yyyy")

    fun encodeBackup(
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>,
        transactions: List<TransactionEntity>,
        investments: List<InvestmentEntity> = emptyList(),
        trips: List<TripEntity> = emptyList(),
    ): String {
        val payload = JustTrackBackupPayload(
            accounts = accounts.map {
                BackupAccountDto(
                    id = it.id,
                    name = it.name,
                    initialBalanceMinor = it.initialBalanceMinor,
                    currency = it.currency,
                    iconKey = it.iconKey,
                    colorHex = it.colorHex,
                    sortOrder = it.sortOrder,
                )
            },
            categories = categories.map {
                BackupCategoryDto(
                    id = it.id,
                    name = it.name,
                    type = it.type.name,
                    iconKey = it.iconKey,
                    colorHex = it.colorHex,
                    isCustom = it.isCustom,
                    isArchived = it.isArchived,
                    pinnedForWidget = it.pinnedForWidget,
                    sortOrder = it.sortOrder,
                )
            },
            transactions = transactions.map {
                BackupTransactionDto(
                    id = it.id,
                    accountId = it.accountId,
                    categoryId = it.categoryId,
                    type = it.type.name,
                    transferAccountId = it.transferAccountId,
                    amountMinor = it.amountMinor,
                    currency = it.currency,
                    dateEpochDay = it.dateEpochDay,
                    createdAtMillis = it.createdAtMillis,
                    description = it.description,
                    tripTag = it.tripTag,
                    excludeFromBudget = it.excludeFromBudget,
                    tripSplitWith = it.tripSplitWith,
                    tripOwedMinor = it.tripOwedMinor,
                    tripSplitShares = it.tripSplitShares,
                    tripPaidBy = it.tripPaidBy,
                    tripSettledMinor = it.tripSettledMinor,
                    tripSettledShares = it.tripSettledShares,
                )
            },
            investments = investments.map {
                BackupInvestmentDto(
                    id = it.id,
                    name = it.name,
                    kind = it.kind.name,
                    investedMinor = it.investedMinor,
                    currentValueMinor = it.currentValueMinor,
                    currency = it.currency,
                    dateEpochDay = it.dateEpochDay,
                    notes = it.notes,
                    updatedAtMillis = it.updatedAtMillis,
                )
            },
            trips = trips.map {
                BackupTripDto(
                    id = it.id,
                    name = it.name,
                    startDateEpochDay = it.startDateEpochDay,
                    endDateEpochDay = it.endDateEpochDay,
                    notes = it.notes,
                    membersCsv = it.membersCsv,
                    budgetMinor = it.budgetMinor,
                    createdAtMillis = it.createdAtMillis,
                )
            },
        )
        return json.encodeToString(payload)
    }

    fun decodeBackup(rawJson: String): JustTrackBackupPayload =
        json.decodeFromString<JustTrackBackupPayload>(rawJson)

    fun exportMonefyCsv(
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>,
        transactions: List<TransactionEntity>,
    ): String {
        val accountMap = accounts.associateBy { it.id }
        val categoryMap = categories.associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine("date,account,category,amount,currency,converted amount,currency,description")
        transactions
            .sortedWith(compareByDescending<TransactionEntity> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
            .forEach { tx ->
                val dateStr = LocalDate.ofEpochDay(tx.dateEpochDay).format(csvDateFormat)
                val accName = accountMap[tx.accountId]?.name ?: "Bank account"
                val desc = escapeCsv(tx.description)
                when (tx.type) {
                    TransactionType.EXPENSE -> {
                        val catName = categoryMap[tx.categoryId]?.name ?: "Uncategorized"
                        val amt = formatAmountForCsv(-tx.amountMinor)
                        sb.appendLine("$dateStr,${escapeCsv(accName)},${escapeCsv(catName)},${escapeCsv(amt)},${tx.currency},${escapeCsv(amt)},${tx.currency},$desc")
                    }
                    TransactionType.INCOME -> {
                        val catName = categoryMap[tx.categoryId]?.name ?: "Other Income"
                        val amt = formatAmountForCsv(tx.amountMinor)
                        sb.appendLine("$dateStr,${escapeCsv(accName)},${escapeCsv(catName)},${escapeCsv(amt)},${tx.currency},${escapeCsv(amt)},${tx.currency},$desc")
                    }
                    TransactionType.TRANSFER -> {
                        val targetAcc = accountMap[tx.transferAccountId]?.name ?: "Account"
                        val outAmt = formatAmountForCsv(-tx.amountMinor)
                        val inAmt = formatAmountForCsv(tx.amountMinor)
                        sb.appendLine("$dateStr,${escapeCsv(accName)},${escapeCsv("To '$targetAcc'")},${escapeCsv(outAmt)},${tx.currency},${escapeCsv(outAmt)},${tx.currency},$desc")
                        sb.appendLine("$dateStr,${escapeCsv(targetAcc)},${escapeCsv("From '$accName'")},${escapeCsv(inAmt)},${tx.currency},${escapeCsv(inAmt)},${tx.currency},$desc")
                    }
                }
            }
        return sb.toString()
    }

    private fun formatAmountForCsv(signedMinor: Long): String {
        val sign = if (signedMinor < 0) "-" else ""
        val abs = kotlin.math.abs(signedMinor)
        val whole = abs / 100
        val frac = (abs % 100).toInt()
        return if (frac == 0) "$sign$whole" else "$sign$whole.${"%02d".format(frac)}"
    }

    private fun escapeCsv(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    fun parseCategoryType(raw: String): CategoryType =
        CategoryType.entries.firstOrNull { it.name == raw } ?: CategoryType.EXPENSE

    fun parseTransactionType(raw: String): TransactionType =
        TransactionType.entries.firstOrNull { it.name == raw } ?: TransactionType.EXPENSE

    fun parseInvestmentKind(raw: String): InvestmentKind =
        InvestmentKind.entries.firstOrNull { it.name == raw } ?: InvestmentKind.MUTUAL_FUND
}
