package com.justtrack.app.shared

import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** This month's money in and out. */
data class MonthSummary(val spentMinor: Long, val incomeMinor: Long, val currency: String)

/** Stops a [JustTrackStore.watchRecent] subscription. */
class Watcher internal constructor(private val scope: CoroutineScope) {
    fun close() = scope.cancel()
}

/**
 * A small, Swift-friendly entry point to the shared database. Suspend functions show up in Swift as
 * async functions; [watchRecent] calls back on the main thread whenever entries change.
 */
class JustTrackStore(private val db: JustTrackDatabase) {

    @OptIn(ExperimentalTime::class)
    private fun today(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

    /** A first launch gets a Cash account and a few everyday categories. */
    suspend fun ensureStarterData() {
        if (db.accountDao().getAll().isEmpty()) {
            db.accountDao().insert(AccountEntity(name = "Cash", iconKey = "cash"))
        }
        if (db.categoryDao().getAll().isEmpty()) {
            db.categoryDao().insertAll(STARTER_CATEGORIES)
        }
    }

    suspend fun expenseCategories(): List<CategoryEntity> =
        db.categoryDao().getAll().filter { it.type == CategoryType.EXPENSE && !it.isArchived }

    suspend fun monthSummary(): MonthSummary {
        val today = today()
        val start = LocalDate(today.year, today.month, 1).toEpochDays().toLong()
        val totals = db.transactionDao().getPeriodTotalsOnce(start, today.toEpochDays().toLong())
        val currency = db.accountDao().getAll().firstOrNull()?.currency ?: "INR"
        return MonthSummary(totals.expenseMinor, totals.incomeMinor, currency)
    }

    suspend fun recent(limit: Int): List<TransactionDetailRow> =
        db.transactionDao().observeAllDetails(null).first().take(limit)

    fun watchRecent(limit: Int, onChange: (List<TransactionDetailRow>) -> Unit): Watcher {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        db.transactionDao().observeAllDetails(null)
            .onEach { onChange(it.take(limit)) }
            .launchIn(scope)
        return Watcher(scope)
    }

    /** Logs an expense for today in the first account. Returns the new entry's id. */
    suspend fun addExpense(amountMinor: Long, categoryId: Long?, note: String): Long {
        require(amountMinor > 0L) { "Amount must be more than zero" }
        val account = db.accountDao().getAll().firstOrNull()
            ?: AccountEntity(name = "Cash", iconKey = "cash").let { it.copy(id = db.accountDao().insert(it)) }
        return db.transactionDao().insert(
            TransactionEntity(
                accountId = account.id,
                categoryId = categoryId,
                type = TransactionType.EXPENSE,
                amountMinor = amountMinor,
                currency = account.currency,
                dateEpochDay = today().toEpochDays().toLong(),
                description = note.trim(),
            ),
        )
    }

    suspend fun delete(transactionId: Long) = db.transactionDao().deleteById(transactionId)

    private companion object {
        val STARTER_CATEGORIES = listOf(
            CategoryEntity(name = "Food", type = CategoryType.EXPENSE, iconKey = "restaurant", colorHex = 0xFFE57373, sortOrder = 0),
            CategoryEntity(name = "Transport", type = CategoryType.EXPENSE, iconKey = "car", colorHex = 0xFF64B5F6, sortOrder = 1),
            CategoryEntity(name = "Groceries", type = CategoryType.EXPENSE, iconKey = "cart", colorHex = 0xFF81C784, sortOrder = 2),
            CategoryEntity(name = "Bills", type = CategoryType.EXPENSE, iconKey = "receipt", colorHex = 0xFFFFB74D, sortOrder = 3),
            CategoryEntity(name = "Shopping", type = CategoryType.EXPENSE, iconKey = "bag", colorHex = 0xFFBA68C8, sortOrder = 4),
            CategoryEntity(name = "Salary", type = CategoryType.INCOME, iconKey = "wallet", colorHex = 0xFF4DB6AC, sortOrder = 5),
        )
    }
}
