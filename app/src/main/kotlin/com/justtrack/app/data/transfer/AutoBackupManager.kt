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
        write(context, jsonContent, date).onSuccess {
            // Only once the new one is safely down. Not being able to tidy up isn't a failed backup.
            runCatching { prune(context, date) }
        }
    }

    /**
     * Which of [names] can go: auto-backups over [KEEP_DAYS] old, never any of the newest [KEEP_NEWEST] days'.
     * Anything not named exactly like an auto-backup is left alone.
     */
    internal fun tooOld(names: List<String>, today: LocalDate): List<String> {
        val dated = names.mapNotNull { name -> NAME.matchEntire(name)?.let { m -> runCatching { LocalDate.parse(m.groupValues[1]) }.getOrNull()?.let { name to it } } }
        val keep = dated.map { it.second }.distinct().sortedDescending().take(KEEP_NEWEST).toSet()
        return dated.filter { (_, day) -> day !in keep && day.isBefore(today.minusDays(KEEP_DAYS)) }.map { it.first }
    }

    private const val KEEP_NEWEST = 8
    private const val KEEP_DAYS = 56L
    // Android adds " (1)" to a second one on the same day.
    private val NAME = Regex("""JustTrack\.AutoBackup\.(\d{4}-\d{2}-\d{2})(?: \(\d+\))?\.json""")

    private fun prune(context: Context, today: LocalDate) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val found = mutableMapOf<Long, String>()
            // Android only lists files this app saved itself.
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME),
                "${MediaStore.Downloads.RELATIVE_PATH} = ?", arrayOf("${Environment.DIRECTORY_DOWNLOADS}/JustTrack/"), null,
            )?.use { c -> while (c.moveToNext()) found[c.getLong(0)] = c.getString(1).orEmpty() }
            val gone = tooOld(found.values.toList(), today).toSet()
            found.filterValues { it in gone }.keys.forEach { id ->
                context.contentResolver.delete(android.content.ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id), null, null)
            }
        } else {
            val dir = oldDir(context)
            tooOld(dir.list()?.toList().orEmpty(), today).forEach { File(dir, it).delete() }
        }
    }

    /** Before Android 10 the real Downloads folder needs a permission; without it, backups go with the app when it's removed. */
    fun needsFolderPermission(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
        androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED

    @Suppress("DEPRECATION")
    private fun oldDir(context: Context): File = File(
        if (needsFolderPermission(context)) context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        else Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
        "JustTrack",
    )

    private fun write(context: Context, jsonContent: String, date: LocalDate): Result<String> =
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
                val dir = oldDir(context)
                if (!dir.exists()) dir.mkdirs()
                val outFile = File(dir, fileName)
                outFile.writeText(jsonContent, Charsets.UTF_8)
                outFile.absolutePath
            }
        }
}
