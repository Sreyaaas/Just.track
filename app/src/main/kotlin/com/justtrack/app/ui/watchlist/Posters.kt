package com.justtrack.app.ui.watchlist

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.justtrack.app.data.local.WatchItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Posters picked from the gallery, kept as small JPEGs in the app's own files. They're named by when the title
 * was added (it's set before the first save, so a new title can have one too) and aren't in backups.
 */
object Posters {
    private const val LONG_SIDE = 900

    /** Bumped on every change, so cards showing a poster read it again. */
    var version by mutableIntStateOf(0)
        private set

    private fun dir(context: Context) = File(context.filesDir, "posters").apply { mkdirs() }

    private fun file(context: Context, key: Long) = File(dir(context), "$key.jpg")

    fun key(item: WatchItemEntity): Long = item.createdAtMillis

    fun has(context: Context, key: Long): Boolean = file(context, key).isFile

    /** Copies [uri] in, shrunk and turned upright. False when it isn't a picture that can be read. */
    suspend fun save(context: Context, key: Long, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching false
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= LONG_SIDE) sample *= 2
            val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
                ?: return@runCatching false
            val turn = resolver.openInputStream(uri)?.use { when (android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
                6 -> 90
                3 -> 180
                8 -> 270
                else -> 0
            } } ?: 0
            val scale = minOf(1f, LONG_SIDE.toFloat() / maxOf(raw.width, raw.height))
            val matrix = Matrix().apply { postScale(scale, scale); postRotate(turn.toFloat()) }
            val ready = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            // Written beside it first, so a failure never leaves half a picture.
            val target = file(context, key)
            val temp = File(target.parentFile, "$key.tmp")
            temp.outputStream().use { ready.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            if (ready !== raw) raw.recycle()
            ready.recycle()
            temp.renameTo(target).also { if (!it) temp.delete() }
        }.getOrDefault(false).also { if (it) version++ }
    }

    fun move(context: Context, from: Long, to: Long) {
        if (from == to) return
        val source = file(context, from)
        if (source.isFile && source.renameTo(file(context, to))) version++
    }

    fun delete(context: Context, key: Long) {
        if (file(context, key).delete()) version++
    }

    fun load(context: Context, key: Long, maxSide: Int = LONG_SIDE): ImageBitmap? = runCatching {
        val path = file(context, key).takeIf { it.isFile }?.path ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    }.getOrNull()
}

/** The poster for [item], or null while loading and when there isn't one. */
@Composable
internal fun rememberPoster(item: WatchItemEntity, maxSide: Int = 600): ImageBitmap? {
    val context = LocalContext.current
    val key = Posters.key(item)
    val version = Posters.version
    return produceState<ImageBitmap?>(null, key, version) {
        value = withContext(Dispatchers.IO) { Posters.load(context, key, maxSide) }
    }.value
}
