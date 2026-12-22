package com.justtrack.app.data.local

import android.content.Context
import com.justtrack.app.domain.ReturnItem
import com.justtrack.app.domain.Returns
import java.io.File

/** Returns, kept on the phone in files/returns.json and in backups. See [SafeFile] for how it's kept safe. */
object ReturnsStore {
    private fun file(context: Context) = File(context.filesDir, "returns.json")

    fun read(context: Context): List<ReturnItem> = SafeFile.read(file(context), emptyList()) { Returns.decodeOrNull(it) }

    fun write(context: Context, items: List<ReturnItem>) {
        SafeFile.write(file(context), Returns.encode(items))
    }
}
