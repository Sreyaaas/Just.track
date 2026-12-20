package com.justtrack.app.data.transfer

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AutoBackupManager {
    private val stampFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    /**
     * Saves [jsonContent] to `Downloads/JustTrack/JustTrack.AutoBackup.<date>.json`
     * without requiring extra storage permissions (uses MediaStore on Android 10+).
     */
    suspend fun writeBackupToDownloads(
        context: Context,
        jsonContent: String,
        date: LocalDate = LocalDate.now(),
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            // Never a backup of the sample data, which could stand in for the real one.
            check(!com.justtrack.app.DemoMode.isOn(context)) { "Not while show mode is on" }
            val fileName = "JustTrack.AutoBackup.${date.format(stampFmt)}.json"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/json")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/JustTrack")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create MediaStore download entry")
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonContent.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open output stream")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (e: Throwable) {
                    resolver.delete(uri, null, null)
                    throw e
                }
                "Downloads/JustTrack/$fileName"
            } else {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
                    "JustTrack",
                )
                if (!dir.exists()) dir.mkdirs()
                val outFile = File(dir, fileName)
                outFile.writeText(jsonContent, Charsets.UTF_8)
                outFile.absolutePath
            }
        }
    }
}
