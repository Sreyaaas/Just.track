package com.justtrack.app.data.local

import com.justtrack.app.diagnostics.AppLog
import java.io.File

/**
 * Small files that hold things only this phone has (tickets, promises, returns, scanned bills). Each keeps the copy
 * before it, and one that can't be read is put aside, never taken for empty and written over.
 */
object SafeFile {
    private fun before(file: File) = File(file.parentFile, file.name + ".bak")

    /** What's in [file]; else in the copy before it; else [empty]. [decode] gives null for text it can't read. */
    fun <T> read(file: File, empty: T, decode: (String) -> T?): T {
        if (file.exists()) {
            runCatching { file.readText() }.getOrNull()?.let { text ->
                decode(text)?.let { return it }
                // Kept under another name so the next save can't replace it.
                val aside = File(file.parentFile, "${file.name}.unreadable-${System.currentTimeMillis()}")
                val moved = file.renameTo(aside)
                AppLog.i("Files", "${file.name} couldn't be read; ${if (moved) "kept aside" else "left where it is"}")
            }
        }
        val copy = before(file)
        if (!copy.exists()) return empty
        return runCatching { copy.readText() }.getOrNull()?.let(decode) ?: empty
    }

    /** Written whole beside it first, then swapped in, with the one before kept. False when it couldn't be saved. */
    @Synchronized
    fun write(file: File, text: String): Boolean = runCatching {
        val next = File(file.parentFile, file.name + ".tmp")
        next.writeText(text)
        if (file.exists()) file.copyTo(before(file), overwrite = true)
        if (!next.renameTo(file)) {
            next.copyTo(file, overwrite = true)
            next.delete()
        }
        true
    }.getOrElse { AppLog.i("Files", "${file.name} couldn't be saved: ${it.javaClass.simpleName}"); false }
}
