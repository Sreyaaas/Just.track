package com.justtrack.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import kotlinx.serialization.Serializable

enum class CategoryType {
    EXPENSE,
    INCOME,
}

enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER,
}

@Entity(
    tableName = "accounts",
    indices = [Index(value = ["name"], unique = true)],
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val initialBalanceMinor: Long = 0L,
    val currency: String = "INR",
    val iconKey: String = "bank",
    val colorHex: Long = 0xFF1E88E5L,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["name", "type"], unique = true)],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: CategoryType,
    val iconKey: String,
    val colorHex: Long,
    val isCustom: Boolean = false,
    val isArchived: Boolean = false,
    val pinnedForWidget: Boolean = false,
    val sortOrder: Int = 0,
)

@Serializable
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["accountId"]),
        Index(value = ["categoryId"]),
        Index(value = ["dateEpochDay"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val accountId: Long,
    val categoryId: Long? = null,
    val type: TransactionType,
    val transferAccountId: Long? = null,
    val amountMinor: Long,
    val currency: String = "INR",
    val dateEpochDay: Long,
    val createdAtMillis: Long = nowMillis(),
    val description: String = "",
    val tripTag: String? = null,
    val excludeFromBudget: Boolean = false,
    val tripSplitWith: String? = null,
    val tripOwedMinor: Long = 0L,
    val tripSplitShares: String? = null,
    val tripPaidBy: String? = null,
    val tripSettledMinor: Long = 0L,
    val tripSettledShares: String? = null,
    /** The card it was paid with, whose balance it comes out of. */
    val cardId: Long? = null,
    /** The side job it was paid for, or that it was a cost of. */
    val jobId: Long? = null,
    /** The bill or subscription this paid, so the bill can show its payments. */
    val billId: Long? = null,
    /** The app or way it went through, like "swiggy" or "rapido" (see SpendVia). */
    val via: String? = null,
    /**
     * Where friends' paybacks for this expense came in. Null: the account it was paid from, or for
     * a credit card the first ordinary account. The card itself: they paid the card directly.
     */
    val paybackAccountId: Long? = null,
    /**
     * The trip it was bought for, like trekking shoes for Himachal. Not part of the trip's cost or
     * split: your own spending, only tagged so the trip can show what you bought for it.
     */
    val boughtForTrip: String? = null,
    /** A metro ride's stations, as Metro.stopKey gives them ("bengaluru:mg-road"); null when not said. */
    val fromStop: String? = null,
    val toStop: String? = null,
)

enum class InvestmentKind(val label: String) {
    MUTUAL_FUND("Mutual Fund"),
    STOCK("Stock"),
    OTHER("Other"),
    FIXED_DEPOSIT("Fixed deposit"),
    RECURRING_DEPOSIT("Recurring deposit"),
    PPF("PPF"),
    EPF("EPF / VPF"),
    NPS("NPS"),
    GOLD("Gold"),
    BONDS("Bonds"),
    CRYPTO("Crypto"),
}

@Entity(tableName = "investments")
data class InvestmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val kind: InvestmentKind,
    val investedMinor: Long,
    val currentValueMinor: Long,
    val currency: String = "INR",
    val dateEpochDay: Long,
    val notes: String = "",
    val updatedAtMillis: Long = nowMillis(),
    /** For an IPO: where the application stands. Null for anything else. */
    val ipoStatus: IpoStatus? = null,
    /** For an IPO: the day it lists (or the result comes). */
    val ipoListingEpochDay: Long? = null,
    /** For an IPO: what was applied for, blocked in the account until the result. */
    val ipoAppliedMinor: Long? = null,
    /** A SIP: this much goes in every month. Null when there's no SIP. */
    val sipAmountMinor: Long? = null,
    /** A SIP's day of the month (1–28). */
    val sipDay: Int? = null,
    /** The account a SIP is paid from. */
    val sipAccountId: Long? = null,
    /** The last day a SIP instalment was put in, so none is added twice. */
    val sipLastEpochDay: Long? = null,
    /** The app it's held in, like "Kite" or "Groww"; null when not said. */
    val platform: String? = null,
    /** A deposit's interest a year, in percent (7.1). Its worth is worked out from this. */
    val ratePercent: Double? = null,
    /** When a deposit matures, or a lock-in ends (PPF, NPS). */
    val maturityEpochDay: Long? = null,
)

/** An IPO application: money blocked, then allotted or refunded. */
enum class IpoStatus { APPLIED, ALLOTTED, NOT_ALLOTTED }

/**
 * Money put into an investment, or taken back out when it's below zero. It comes off [accountId] without being an
 * expense. No account means it was already paid some other way.
 */
@Serializable
@Entity(tableName = "investment_moves", indices = [Index(value = ["investmentId"]), Index(value = ["accountId"])])
data class InvestmentMoveEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val investmentId: Long,
    val accountId: Long? = null,
    val amountMinor: Long,
    val dateEpochDay: Long,
    val createdAtMillis: Long = nowMillis(),
)

@Serializable
@Entity(
    tableName = "trips",
    indices = [Index(value = ["name"], unique = true)],
)
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val startDateEpochDay: Long? = null,
    val endDateEpochDay: Long? = null,
    val notes: String = "",
    val membersCsv: String = "",
    val budgetMinor: Long? = null,
    val createdAtMillis: Long = nowMillis(),
    /** Amount to save up before the trip; null when the trip has no savings goal. */
    val savingsGoalMinor: Long? = null,
    /** Put aside so far. Only a record; no money moves. */
    val savedMinor: Long = 0L,
    /** Save by this day; null means by the trip's start date. */
    val savingsByEpochDay: Long? = null,
)

/**
 * Money that changed hands to settle a trip. An empty name is you. What a friend pays back on a
 * bill you paid is kept on that bill instead (tripSettledShares), so it isn't repeated here. It goes
 * into backups as it is, so every field added later needs a default.
 */
@Serializable
@Entity(tableName = "trip_payments")
data class TripPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val tripName: String,
    val fromName: String,
    val toName: String,
    val amountMinor: Long,
    val currency: String = "INR",
    val dateEpochDay: Long,
    /** Also says which payment is which when a trip is shared between phones. */
    val createdAtMillis: Long = nowMillis(),
    val note: String = "",
)

enum class WishlistStatus(val label: String) {
    WAITING("Thinking"),
    BOUGHT("Bought"),
    SKIPPED("Skipped"),
}

@Entity(tableName = "wishlist_items")
data class WishlistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val storeName: String = "",
    val url: String = "",
    val priceMinor: Long,
    val currency: String = "INR",
    val status: WishlistStatus = WishlistStatus.WAITING,
    val coolDownDays: Int = 7,
    val createdAtEpochDay: Long,
    val resolvedAtEpochDay: Long? = null,
    val notes: String = "",
)

/** A chat with an AI app, kept as a link to come back to. Which app it is comes from the link. */
@Entity(tableName = "saved_chats")
data class SavedChatEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val url: String,
    val notes: String = "",
    val isPinned: Boolean = false,
    val createdAtMillis: Long = nowMillis(),
    val lastOpenedAtMillis: Long? = null,
    /** When to be reminded; stays set after the notification until the chat is opened. */
    val remindAtMillis: Long? = null,
    /** When the notification was shown, so a restart doesn't show it again. */
    val remindedAtMillis: Long? = null,
)

@Entity(
    tableName = "saved_item_presets",
    indices = [Index(value = ["normalizedKey"], unique = true)],
)
data class SavedItemPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val normalizedKey: String,
    val categoryId: Long? = null,
    val txType: TransactionType = TransactionType.EXPENSE,
    val defaultAmountMinor: Long = 0L,
    val currency: String = "INR",
    val useCount: Int = 1,
    val isPinned: Boolean = false,
    val lastUsedMillis: Long = nowMillis(),
)

enum class RecurringBillKind(val label: String) {
    SUBSCRIPTION("Subscription"),
    RECURRING_BILL("Recurring Bill"),
    RECHARGE("Recharge"),
}

enum class BillingCycle(val label: String) {
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    QUARTERLY("Quarterly"),
    YEARLY("Yearly"),
}

@Entity(tableName = "recurring_bills")
data class RecurringBillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val kind: RecurringBillKind = RecurringBillKind.SUBSCRIPTION,
    val amountMinor: Long,
    val currency: String = "INR",
    val categoryId: Long? = null,
    val accountId: Long = 1L,
    val billingCycle: BillingCycle = BillingCycle.MONTHLY,
    val nextDueEpochDay: Long,
    val lastPaidEpochDay: Long? = null,
    val reminderDaysBefore: Int = 2,
    val isActive: Boolean = true,
    val notes: String = "",
    val createdAtMillis: Long = nowMillis(),
    /** Day of the month a monthly/quarterly/yearly bill is due on, so short months don't move it. */
    val anchorDayOfMonth: Int? = null,
    /** A free trial: [nextDueEpochDay] is the day it starts charging. Paying or keeping it ends the trial. */
    val isTrial: Boolean = false,
    /** A recharge's operator, by [com.justtrack.app.domain.RechargeOperator] name (JIO, TATA_PLAY…). */
    val rechargeOperator: String? = null,
    /** The mobile number or DTH subscriber id it's for. */
    val rechargeNumber: String? = null,
    /** How many days a recharge lasts; the next one is due this many days after paying. */
    val validityDays: Int? = null,
    /** What the plan gives, like "2 GB/day" or "Unlimited". */
    val dataPerDay: String? = null,
)

/** Money a shop owes you back. [receivedEpochDay] is null while you're still waiting. */
@Entity(tableName = "refunds")
data class RefundEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val amountMinor: Long,
    val currency: String = "INR",
    val expectedEpochDay: Long,
    val receivedEpochDay: Long? = null,
    val notes: String = "",
    val createdAtMillis: Long = nowMillis(),
)

class RoomConverters {
    @TypeConverter
    fun fromCategoryType(value: CategoryType): String = value.name

    @TypeConverter
    fun toCategoryType(value: String): CategoryType = CategoryType.valueOf(value)

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = TransactionType.valueOf(value)

    @TypeConverter
    fun fromInvestmentKind(value: InvestmentKind): String = value.name

    @TypeConverter
    fun toInvestmentKind(value: String): InvestmentKind = InvestmentKind.valueOf(value)

    @TypeConverter
    fun fromIpoStatus(value: IpoStatus?): String? = value?.name

    @TypeConverter
    fun toIpoStatus(value: String?): IpoStatus? = value?.let { v -> IpoStatus.entries.firstOrNull { it.name == v } }

    @TypeConverter
    fun fromWishlistStatus(value: WishlistStatus): String = value.name

    @TypeConverter
    fun toWishlistStatus(value: String): WishlistStatus = WishlistStatus.valueOf(value)

    @TypeConverter
    fun fromRecurringBillKind(value: RecurringBillKind): String = value.name

    @TypeConverter
    fun toRecurringBillKind(value: String): RecurringBillKind = RecurringBillKind.valueOf(value)

    @TypeConverter
    fun fromBillingCycle(value: BillingCycle): String = value.name

    @TypeConverter
    fun toBillingCycle(value: String): BillingCycle = BillingCycle.valueOf(value)
}
