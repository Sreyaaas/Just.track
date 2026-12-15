package com.justtrack.app.data.local

import android.content.Context
import com.justtrack.app.domain.ReturnItem
import com.justtrack.app.domain.Returns
import java.io.File

/** Returns, kept on the phone in files/returns.json (not in backups yet). Written whole, through a temp file. */
object ReturnsStore {
    private fun file(context: Context) = File(context.filesDir, "returns.json")

    fun read(context: Context): List<ReturnItem> = runCatching { Returns.decode(file(context).readText()) }.getOrDefault(emptyList())

    fun write(context: Context, items: List<ReturnItem>) {
        runCatching {
            val tmp = File(context.filesDir, "returns.tmp")
            tmp.writeText(Returns.encode(items))
            tmp.renameTo(file(context))
        }
    }
}
