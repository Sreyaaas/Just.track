package com.justtrack.app.data.transfer

import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardMoveEntity
import com.justtrack.app.data.local.CouponEntity
import com.justtrack.app.data.local.PlaceEntity
import com.justtrack.app.data.local.PlaceVisitEntity
import com.justtrack.app.data.local.TodoItemEntity
import com.justtrack.app.data.local.TodoListEntity
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.SideJobEntity
import com.justtrack.app.data.local.BillingCycle
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RecurringBillKind
import com.justtrack.app.data.local.RefundEntity
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.data.local.SavedItemPresetEntity
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.data.local.WishlistStatus
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import com.justtrack.app.data.local.InvestmentMoveEntity
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.data.local.TripPaymentEntity
import com.justtrack.app.data.TripExtras
import com.justtrack.app.data.local.nowMillis
import com.justtrack.app.domain.DateText
import com.justtrack.app.domain.dateOfEpochDay
import com.justtrack.app.domain.mySpendMinor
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
    val cardId: Long? = null,
    val jobId: Long? = null,
    val billId: Long? = null,
    val via: String? = null,
    val paybackAccountId: Long? = null,
    val boughtForTrip: String? = null,
    val fromStop: String? = null,
    val toStop: String? = null,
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
    val ipoStatus: String? = null,
    val ipoListingEpochDay: Long? = null,
    val ipoAppliedMinor: Long? = null,
    val sipAmountMinor: Long? = null,
    val sipDay: Int? = null,
    val sipAccountId: Long? = null,
    val sipLastEpochDay: Long? = null,
    val platform: String? = null,
    val ratePercent: Double? = null,
    val maturityEpochDay: Long? = null,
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
    val createdAtMillis: Long = nowMillis(),
    val savingsGoalMinor: Long? = null,
    val savedMinor: Long = 0L,
    val savingsByEpochDay: Long? = null,
)

@Serializable
data class BackupRecurringBillDto(
    val id: Long,
    val name: String,
    val kind: String,
    val amountMinor: Long,
    val currency: String,
    val categoryId: Long? = null,
    val accountId: Long,
    val billingCycle: String,
    val nextDueEpochDay: Long,
    val lastPaidEpochDay: Long? = null,
    val reminderDaysBefore: Int = 2,
    val isActive: Boolean = true,
    val notes: String = "",
    val createdAtMillis: Long = nowMillis(),
    val anchorDayOfMonth: Int? = null,
    val isTrial: Boolean = false,
    val rechargeOperator: String? = null,
    val rechargeNumber: String? = null,
    val validityDays: Int? = null,
    val dataPerDay: String? = null,
)

@Serializable
data class BackupRefundDto(
    val title: String,
    val amountMinor: Long,
    val currency: String = "INR",
    val expectedEpochDay: Long,
    val receivedEpochDay: Long? = null,
    val notes: String = "",
    val createdAtMillis: Long = 0L,
)

@Serializable
data class BackupWishlistItemDto(
    val title: String,
    val storeName: String = "",
    val url: String = "",
    val priceMinor: Long,
    val currency: String = "INR",
    val status: String = "WAITING",
    val coolDownDays: Int = 7,
    val createdAtEpochDay: Long,
    val resolvedAtEpochDay: Long? = null,
    val notes: String = "",
)

@Serializable
data class BackupSavedNoteDto(
    val title: String,
    val normalizedKey: String,
    val categoryId: Long? = null,
    val txType: String = "EXPENSE",
    val defaultAmountMinor: Long = 0L,
    val currency: String = "INR",
    val useCount: Int = 1,
    val isPinned: Boolean = false,
    val lastUsedMillis: Long = 0L,
)

@Serializable
data class BackupSavedChatDto(
    val title: String,
    val url: String,
    val notes: String = "",
    val isPinned: Boolean = false,
    val createdAtMillis: Long = 0L,
    val lastOpenedAtMillis: Long? = null,
    val remindAtMillis: Long? = null,
    val remindedAtMillis: Long? = null,
)

/**
 * Version 5 added bills, wishlist and saved notes. They are null in older backups, which then
 * leave the phone's current ones untouched on restore. Version 6 added saved chats the same way,
 * version 7 refunds, version 8 cards, coupons, places, the watchlist and side income, and version 9
 * payments between people on a trip. Trips are always replaced, so an older backup clears those.
 */
@Serializable
data class JustTrackBackupPayload(
    val version: Int = 9,
    val exportedAtMillis: Long = nowMillis(),
    val accounts: List<BackupAccountDto>,
    val categories: List<BackupCategoryDto>,
    val transactions: List<BackupTransactionDto>,
    val investments: List<BackupInvestmentDto> = emptyList(),
    val trips: List<BackupTripDto> = emptyList(),
    val recurringBills: List<BackupRecurringBillDto>? = null,
    val wishlist: List<BackupWishlistItemDto>? = null,
    val savedNotes: List<BackupSavedNoteDto>? = null,
    val savedChats: List<BackupSavedChatDto>? = null,
    val refunds: List<BackupRefundDto>? = null,
    val cards: List<CardEntity>? = null,
    val cardMoves: List<CardMoveEntity>? = null,
    val investmentMoves: List<InvestmentMoveEntity>? = null,
    val coupons: List<CouponEntity>? = null,
    val places: List<PlaceEntity>? = null,
    val placeVisits: List<PlaceVisitEntity>? = null,
    val watchlist: List<WatchItemEntity>? = null,
    val sideJobs: List<SideJobEntity>? = null,
    val tripPayments: List<TripPaymentEntity>? = null,
    val tripExtras: TripExtras? = null,
    val todoLists: List<TodoListEntity>? = null,
    val todoItems: List<TodoItemEntity>? = null,
    /** Tickets, promises, returns, scanned bills and settings, which live outside the database. */
    val extras: BackupExtras? = null,
)

object JsonBackupManager {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }


    fun encodeBackup(
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>,
        transactions: List<TransactionEntity>,
        investments: List<InvestmentEntity> = emptyList(),
        trips: List<TripEntity> = emptyList(),
        recurringBills: List<RecurringBillEntity> = emptyList(),
        wishlist: List<WishlistItemEntity> = emptyList(),
        savedNotes: List<SavedItemPresetEntity> = emptyList(),
        savedChats: List<SavedChatEntity> = emptyList(),
        refunds: List<RefundEntity> = emptyList(),
        cards: List<CardEntity> = emptyList(),
        cardMoves: List<CardMoveEntity> = emptyList(),
        investmentMoves: List<InvestmentMoveEntity> = emptyList(),
        coupons: List<CouponEntity> = emptyList(),
        places: List<PlaceEntity> = emptyList(),
        placeVisits: List<PlaceVisitEntity> = emptyList(),
        watchlist: List<WatchItemEntity> = emptyList(),
        sideJobs: List<SideJobEntity> = emptyList(),
        tripPayments: List<TripPaymentEntity> = emptyList(),
        tripExtras: TripExtras? = null,
        todoLists: List<TodoListEntity> = emptyList(),
        todoItems: List<TodoItemEntity> = emptyList(),
        extras: BackupExtras? = null,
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
                    cardId = it.cardId,
                    jobId = it.jobId,
                    billId = it.billId,
                    via = it.via,
                    paybackAccountId = it.paybackAccountId,
                    boughtForTrip = it.boughtForTrip,
                    fromStop = it.fromStop,
                    toStop = it.toStop,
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
                    ipoStatus = it.ipoStatus?.name,
                    ipoListingEpochDay = it.ipoListingEpochDay,
                    ipoAppliedMinor = it.ipoAppliedMinor,
                    sipAmountMinor = it.sipAmountMinor,
                    sipDay = it.sipDay,
                    sipAccountId = it.sipAccountId,
                    sipLastEpochDay = it.sipLastEpochDay,
                    platform = it.platform,
                    ratePercent = it.ratePercent,
                    maturityEpochDay = it.maturityEpochDay,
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
                    savingsGoalMinor = it.savingsGoalMinor,
                    savedMinor = it.savedMinor,
                    savingsByEpochDay = it.savingsByEpochDay,
                )
            },
            recurringBills = recurringBills.map {
                BackupRecurringBillDto(
                    id = it.id,
                    name = it.name,
                    kind = it.kind.name,
                    amountMinor = it.amountMinor,
                    currency = it.currency,
                    categoryId = it.categoryId,
                    accountId = it.accountId,
                    billingCycle = it.billingCycle.name,
                    nextDueEpochDay = it.nextDueEpochDay,
                    lastPaidEpochDay = it.lastPaidEpochDay,
                    reminderDaysBefore = it.reminderDaysBefore,
                    isActive = it.isActive,
                    notes = it.notes,
                    createdAtMillis = it.createdAtMillis,
                    anchorDayOfMonth = it.anchorDayOfMonth,
                    isTrial = it.isTrial,
                    rechargeOperator = it.rechargeOperator,
                    rechargeNumber = it.rechargeNumber,
                    validityDays = it.validityDays,
                    dataPerDay = it.dataPerDay,
                )
            },
            wishlist = wishlist.map {
                BackupWishlistItemDto(
                    title = it.title,
                    storeName = it.storeName,
                    url = it.url,
                    priceMinor = it.priceMinor,
                    currency = it.currency,
                    status = it.status.name,
                    coolDownDays = it.coolDownDays,
                    createdAtEpochDay = it.createdAtEpochDay,
                    resolvedAtEpochDay = it.resolvedAtEpochDay,
                    notes = it.notes,
                )
            },
            savedNotes = savedNotes.map {
                BackupSavedNoteDto(
                    title = it.title,
                    normalizedKey = it.normalizedKey,
                    categoryId = it.categoryId,
                    txType = it.txType.name,
                    defaultAmountMinor = it.defaultAmountMinor,
                    currency = it.currency,
                    useCount = it.useCount,
                    isPinned = it.isPinned,
                    lastUsedMillis = it.lastUsedMillis,
                )
            },
            savedChats = savedChats.map {
                BackupSavedChatDto(
                    title = it.title,
                    url = it.url,
                    notes = it.notes,
                    isPinned = it.isPinned,
                    createdAtMillis = it.createdAtMillis,
                    lastOpenedAtMillis = it.lastOpenedAtMillis,
                    remindAtMillis = it.remindAtMillis,
                    remindedAtMillis = it.remindedAtMillis,
                )
            },
            refunds = refunds.map {
                BackupRefundDto(
                    title = it.title,
                    amountMinor = it.amountMinor,
                    currency = it.currency,
                    expectedEpochDay = it.expectedEpochDay,
                    receivedEpochDay = it.receivedEpochDay,
                    notes = it.notes,
                    createdAtMillis = it.createdAtMillis,
                )
            },
            cards = cards,
            cardMoves = cardMoves,
            investmentMoves = investmentMoves,
            coupons = coupons,
            places = places,
            placeVisits = placeVisits,
            watchlist = watchlist,
            sideJobs = sideJobs,
            tripPayments = tripPayments,
            tripExtras = tripExtras,
            todoLists = todoLists,
            todoItems = todoItems,
            extras = extras,
        )
        return json.encodeToString(payload)
    }

    fun decodeBackup(rawJson: String): JustTrackBackupPayload =
        json.decodeFromString<JustTrackBackupPayload>(rawJson)

    /** One line per expense with what it cost you, so the file adds up to the same spending as the app. */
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
            .filterNot { it.type == TransactionType.EXPENSE && it.amountMinor > 0L && it.mySpendMinor == 0L }
            .sortedWith(compareByDescending<TransactionEntity> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
            .forEach { tx ->
                val dateStr = DateText.ddMMyyyy(dateOfEpochDay(tx.dateEpochDay))
                val accName = accountMap[tx.accountId]?.name ?: "Bank account"
                val desc = escapeCsv(tx.description)
                when (tx.type) {
                    TransactionType.EXPENSE -> {
                        val catName = categoryMap[tx.categoryId]?.name ?: "Uncategorized"
                        val amt = formatAmountForCsv(-tx.mySpendMinor)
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
        return if (frac == 0) "$sign$whole" else "$sign$whole.${frac.toString().padStart(2, '0')}"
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

    fun parseBillKind(raw: String): RecurringBillKind =
        RecurringBillKind.entries.firstOrNull { it.name == raw } ?: RecurringBillKind.SUBSCRIPTION

    fun parseBillingCycle(raw: String): BillingCycle =
        BillingCycle.entries.firstOrNull { it.name == raw } ?: BillingCycle.MONTHLY

    fun parseWishlistStatus(raw: String): WishlistStatus =
        WishlistStatus.entries.firstOrNull { it.name == raw } ?: WishlistStatus.WAITING
}
