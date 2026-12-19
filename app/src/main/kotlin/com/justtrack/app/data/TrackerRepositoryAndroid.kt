package com.justtrack.app.data

import android.content.Context
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.PresetCatalog
import com.justtrack.app.data.local.RecurringIouStore
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.data.local.inTransaction
import com.justtrack.app.data.transfer.MonefyCsvParseResult
import com.justtrack.app.data.transfer.MonefyCsvParser
import com.justtrack.app.domain.RecurringIou
import com.justtrack.app.notifications.ChatReminders

/** The repository with this phone's database and monthly settle-up rules. */
fun TrackerRepository(context: Context): TrackerRepository =
    TrackerRepository(
        db = JustTrackDatabase.getInstance(context),
        recurringIouStorage = object : RecurringIouStorage {
            override fun load(): List<RecurringIou> = RecurringIouStore.all(context)

            override fun save(rules: List<RecurringIou>) = RecurringIouStore.save(context, rules)
        },
        tripExtrasStorage = object : TripExtrasStorage {
            private val prefs = context.getSharedPreferences("just_track_trips", Context.MODE_PRIVATE)

            override fun load(): TripExtras = TripExtras.decode(prefs.getString("extras", null))

            override fun save(extras: TripExtras) {
                prefs.edit().putString("extras", extras.encode()).commit()
            }
        },
        onRestored = { ChatReminders.rearmAll(context) },
        noteModel = true,
    )

data class CsvImportSummary(
    val importedCount: Int,
    val skippedCount: Int,
    val createdAccounts: List<String>,
    val createdCategories: List<String>,
)

/** CSV import from other money apps. Android only for now. */
suspend fun TrackerRepository.importMonefyCsv(
    parseResult: MonefyCsvParseResult,
    replaceExisting: Boolean,
): CsvImportSummary {
    ensureSeeded()
    val createdAccounts = mutableListOf<String>()
    val createdCategories = mutableListOf<String>()

    db.inTransaction {
        if (replaceExisting) {
            keepCardBalances()
            db.transactionDao().deleteAll()
        }

        val accountCache = db.accountDao().getAll().associateBy { it.name.lowercase() }.toMutableMap()
        val categoryCache = db.categoryDao().getAll()
            .associateBy { "${it.name.lowercase()}::${it.type.name}" }
            .toMutableMap()

        var nextAccOrder = (accountCache.values.maxOfOrNull { it.sortOrder } ?: 0) + 1
        var nextCatOrder = (categoryCache.values.maxOfOrNull { it.sortOrder } ?: 0) + 1

        suspend fun getOrCreateAccount(name: String, currency: String): AccountEntity {
            val key = name.trim().lowercase()
            accountCache[key]?.let { return it }
            val insertedId = db.accountDao().insert(
                AccountEntity(
                    name = name.trim(),
                    initialBalanceMinor = 0L,
                    currency = currency,
                    iconKey = if ("cash" in key) "wallet" else "bank",
                    colorHex = PresetCatalog.colorForName(name),
                    sortOrder = nextAccOrder++,
                ),
            )
            val created = db.accountDao().findById(insertedId)!!
            accountCache[key] = created
            createdAccounts.add(created.name)
            return created
        }

        suspend fun getOrCreateCategory(name: String, type: CategoryType): CategoryEntity {
            val key = "${name.trim().lowercase()}::${type.name}"
            categoryCache[key]?.let { return it }
            val insertedId = db.categoryDao().insert(
                CategoryEntity(
                    name = name.trim(),
                    type = type,
                    iconKey = PresetCatalog.guessIconKey(name, type),
                    colorHex = PresetCatalog.colorForName(name),
                    isCustom = true,
                    isArchived = false,
                    pinnedForWidget = false,
                    sortOrder = nextCatOrder++,
                ),
            )
            val created = db.categoryDao().findById(insertedId)!!
            categoryCache[key] = created
            createdCategories.add(created.name)
            return created
        }

        // Detect Monefy transfer row pairs ("To 'Account'" paired with "From 'Account'")
        val consumedIndices = BooleanArray(parseResult.rows.size)
        val transferToRegex = Regex("""^To\s+'(.+)'$""", RegexOption.IGNORE_CASE)
        val transferFromRegex = Regex("""^From\s+'(.+)'$""", RegexOption.IGNORE_CASE)

        val toInsert = ArrayList<TransactionEntity>(parseResult.rows.size)
        val baseMillis = System.currentTimeMillis() - parseResult.rows.size.toLong()

        for (i in parseResult.rows.indices) {
            if (consumedIndices[i]) continue
            val row = parseResult.rows[i]
            val toMatch = transferToRegex.matchEntire(row.categoryName)
            if (toMatch != null && row.type == TransactionType.EXPENSE) {
                val targetAccName = toMatch.groupValues[1].trim()
                val pairIndex = ((i + 1) until parseResult.rows.size).firstOrNull { j ->
                    !consumedIndices[j] &&
                        parseResult.rows[j].date == row.date &&
                        parseResult.rows[j].amountMinor == row.amountMinor &&
                        parseResult.rows[j].type == TransactionType.INCOME &&
                        parseResult.rows[j].accountName.equals(targetAccName, ignoreCase = true) &&
                        transferFromRegex.matches(parseResult.rows[j].categoryName)
                }
                if (pairIndex != null) {
                    consumedIndices[i] = true
                    consumedIndices[pairIndex] = true
                    val fromAcc = getOrCreateAccount(row.accountName, row.currency)
                    val toAcc = getOrCreateAccount(targetAccName, row.currency)
                    toInsert.add(
                        TransactionEntity(
                            accountId = fromAcc.id,
                            categoryId = null,
                            type = TransactionType.TRANSFER,
                            transferAccountId = toAcc.id,
                            amountMinor = row.amountMinor,
                            currency = row.currency,
                            dateEpochDay = row.date.toEpochDay(),
                            createdAtMillis = baseMillis + i,
                            description = row.description,
                        ),
                    )
                    continue
                }
            }

            consumedIndices[i] = true
            if (row.type == TransactionType.TRANSFER && !row.transferToAccountName.isNullOrBlank()) {
                val fromAcc = getOrCreateAccount(row.accountName, row.currency)
                val toAcc = getOrCreateAccount(row.transferToAccountName, row.currency)
                toInsert.add(
                    TransactionEntity(
                        accountId = fromAcc.id,
                        categoryId = null,
                        type = TransactionType.TRANSFER,
                        transferAccountId = toAcc.id,
                        amountMinor = row.amountMinor,
                        currency = row.currency,
                        dateEpochDay = row.date.toEpochDay(),
                        createdAtMillis = row.timestampMillis ?: (baseMillis + i),
                        description = row.description,
                    ),
                )
                continue
            }

            val acc = getOrCreateAccount(row.accountName, row.currency)
            val catType = MonefyCsvParser.inferCategoryType(row.type)
            val cat = getOrCreateCategory(row.categoryName, catType)
            toInsert.add(
                TransactionEntity(
                    accountId = acc.id,
                    categoryId = cat.id,
                    type = row.type,
                    transferAccountId = null,
                    amountMinor = row.amountMinor,
                    currency = row.currency,
                    dateEpochDay = row.date.toEpochDay(),
                    createdAtMillis = row.timestampMillis ?: (baseMillis + i),
                    description = row.description,
                ),
            )
        }

        // Money Manager: starting balances (and balance corrections) per account.
        // Replacing sets each account's start to the backup's (importing the same file twice gives the same
        // balance); adding to what's here keeps the account's own start and adds the backup's on top.
        for ((name, minor) in parseResult.openingBalances) {
            if (minor == 0L && !replaceExisting) continue
            val key = name.trim().lowercase()
            if (minor == 0L && accountCache[key] == null) continue
            val acc = getOrCreateAccount(name, parseResult.rows.firstOrNull { it.accountName == name }?.currency ?: "INR")
            val fresh = db.accountDao().findById(acc.id) ?: acc
            db.accountDao().update(fresh.copy(initialBalanceMinor = if (replaceExisting) minor else fresh.initialBalanceMinor + minor))
        }

        db.transactionDao().insertAll(toInsert)
    }

    notifyChanged()
    return CsvImportSummary(
        importedCount = parseResult.rows.size,
        skippedCount = parseResult.skippedRows,
        createdAccounts = createdAccounts,
        createdCategories = createdCategories,
    )
}
