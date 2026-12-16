package com.justtrack.app.data.transfer

import android.database.sqlite.SQLiteDatabase
import com.justtrack.app.data.local.TransactionType
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Reads a Money Manager (Realbyte) .mmbak backup, which is a SQLite database.
 * DO_TYPE: 0 income, 1 expense, 3 transfer out, 4 transfer in, 7/8 balance up/down.
 * Fees and card instalments are ordinary expense rows; deleted rows have IS_DEL = 1.
 */
object MoneyManagerBackupReader {
    fun read(file: File): MonefyCsvParseResult {
        val db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
        db.use { return parse(it) }
    }

    private fun parse(db: SQLiteDatabase): MonefyCsvParseResult {
        val warnings = mutableListOf<String>()
        val accounts = HashMap<String, String>()
        val accountCurrency = HashMap<String, String>()
        db.rawQuery("SELECT uid, NIC_NAME, currencyUid FROM ASSETS", null).use { c ->
            while (c.moveToNext()) {
                val uid = c.getString(0) ?: continue
                accounts[uid] = c.getString(1)?.trim().takeUnless { it.isNullOrEmpty() } ?: "Account $uid"
                accountCurrency[uid] = currencyOf(c.getString(2))
            }
        }
        // Two accounts with the same name stay apart.
        val seen = HashMap<String, Int>()
        accounts.keys.sorted().forEach { uid ->
            val name = accounts.getValue(uid)
            val n = (seen[name.lowercase()] ?: 0) + 1
            seen[name.lowercase()] = n
            if (n > 1) accounts[uid] = "$name ($n)"
        }

        data class Cat(val name: String, val parent: String?)
        val cats = HashMap<String, Cat>()
        db.rawQuery("SELECT uid, NAME, pUid FROM ZCATEGORY", null).use { c ->
            while (c.moveToNext()) {
                val uid = c.getString(0) ?: continue
                cats[uid] = Cat(c.getString(1)?.trim().orEmpty(), c.getString(2)?.takeUnless { it.isBlank() || it == "0" })
            }
        }

        val rows = ArrayList<ParsedMonefyRow>()
        val opening = HashMap<String, Long>()
        val expenseCats = linkedSetOf<String>()
        val incomeCats = linkedSetOf<String>()
        var skipped = 0
        var transfers = 0
        var corrections = 0
        val outs = HashSet<String>()
        val zone = ZoneId.systemDefault()

        val cols = "assetUid, toAssetUid, ctgUid, DO_TYPE, ZMONEY, ZCONTENT, ZDATA, WDATE, ZDATE, IS_DEL, txUidTrans, currencyUid, CARD_DIVIDE_MONTH_STR"
        val all = ArrayList<Array<Any?>>()
        db.rawQuery("SELECT $cols FROM INOUTCOME ORDER BY ZDATE, AID", null).use { c ->
            while (c.moveToNext()) {
                all += Array(13) { i -> if (i == 4) c.getDouble(i) else if (i == 3 || i == 8 || i == 9) c.getLong(i) else c.getString(i) }
            }
        }
        all.filter { (it[3] as Long) == 3L && (it[9] as Long) == 0L }.mapNotNullTo(outs) { it[10] as String? }

        for (r in all) {
            if ((r[9] as Long) != 0L) { skipped++; continue }
            val asset = r[0] as String?
            val accName = accounts[asset] ?: if (asset == null) { skipped++; continue } else "Account $asset".also { accounts[asset] = it }
            val doType = (r[3] as Long).toInt()
            val minor = (abs(r[4] as Double) * 100).roundToLong()
            val note = (r[5] as String?)?.trim().orEmpty()
            val desc = (r[6] as String?)?.trim().orEmpty()
            val millis = r[8] as Long
            val date = (r[7] as String?)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
            val currency = currencyOf(r[11] as String?).ifEmpty { accountCurrency[asset] ?: "INR" }
            val inst = (r[12] as String?)?.trim().orEmpty()
            val text = listOf(note, desc, inst).filter { it.isNotEmpty() }.joinToString(" · ")
            when (doType) {
                7, 8 -> { corrections++; opening[accName] = (opening[accName] ?: 0L) + if (doType == 7) minor else -minor }
                3 -> {
                    val to = accounts[r[1] as String?] ?: run { skipped++; null } ?: continue
                    transfers++
                    rows += ParsedMonefyRow(date, accName, "", minor, TransactionType.TRANSFER, currency, text, to, millis)
                }
                4 -> {
                    if ((r[10] as String?) in outs) continue
                    val from = accounts[r[1] as String?]
                    if (from != null) {
                        transfers++
                        rows += ParsedMonefyRow(date, from, "", minor, TransactionType.TRANSFER, currency, text, accName, millis)
                    } else {
                        rows += ParsedMonefyRow(date, accName, "Transfer in", minor, TransactionType.INCOME, currency, text, null, millis)
                        incomeCats += "Transfer in"
                    }
                }
                0, 1 -> {
                    val cat = cats[r[2] as String?]
                    val parent = cat?.parent?.let { cats[it] }
                    val catName = (parent?.name ?: cat?.name).takeUnless { it.isNullOrBlank() } ?: "Other"
                    val sub = if (parent != null) cat?.name.orEmpty() else ""
                    val full = listOf(sub, text).filter { it.isNotEmpty() }.joinToString(" · ")
                    val type = if (doType == 0) TransactionType.INCOME else TransactionType.EXPENSE
                    if (doType == 0) incomeCats += catName else expenseCats += catName
                    rows += ParsedMonefyRow(date, accName, catName, minor, type, currency, full, null, millis)
                }
                else -> { skipped++; warnings += "Skipped an entry of an unknown kind ($doType)" }
            }
        }
        val repeats = count(db, "SELECT count(*) FROM REPEATTRANSACTION WHERE IS_DEL = 0")
        if (repeats > 0) warnings += "$repeats repeating entries: their past entries are imported; add the future ones as bills"
        if (corrections > 0) warnings += "$corrections balance corrections went into the starting balances"
        if (count(db, "SELECT count(*) FROM PHOTO WHERE IS_DEL = 0") > 0) warnings += "Photos aren't inside the backup file, so they weren't brought over"
        return MonefyCsvParseResult(
            rows = rows,
            skippedRows = skipped,
            accountsFound = accounts.values.toSet(),
            expenseCategoriesFound = expenseCats,
            incomeCategoriesFound = incomeCats,
            earliestDate = rows.minOfOrNull { it.date },
            latestDate = rows.maxOfOrNull { it.date },
            warnings = warnings.distinct(),
            sourceName = "Money Manager",
            transfersCount = transfers,
            openingBalances = opening,
        )
    }

    private fun count(db: SQLiteDatabase, sql: String): Int =
        runCatching { db.rawQuery(sql, null).use { if (it.moveToFirst()) it.getInt(0) else 0 } }.getOrDefault(0)

    private fun currencyOf(uid: String?): String = uid?.substringBefore('_')?.uppercase()?.takeIf { it.length == 3 } ?: ""
}
