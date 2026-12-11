package com.justtrack.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailabilityLight
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.MlKit
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.justtrack.app.diagnostics.AppLog
import com.justtrack.app.domain.GrayPicture
import com.justtrack.app.domain.SeenLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Reads the text in a picture on the phone, with the reader that's part of Google Play services. The app has no
 * internet permission and the library's reporting services are taken out in the manifest, so nothing can be sent.
 */
object PictureText {
    sealed interface Result {
        class Found(val lines: List<SeenLine>, val picture: GrayPicture) : Result

        /** Android is downloading the reader. It only does that once. */
        data object NotReady : Result

        /** This phone doesn't have Google Play services. */
        data object Unavailable : Result

        /** The picture couldn't be opened. */
        data object Unreadable : Result
    }

    suspend fun read(context: Context, uri: Uri): Result = withContext(Dispatchers.IO) {
        val bitmap = try {
            open(context, uri)
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        } ?: return@withContext Result.Unreadable
        if (GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(context) != ConnectionResult.SUCCESS) {
            return@withContext Result.Unavailable
        }
        try {
            runCatching { MlKit.initialize(context) }
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { reader ->
                val modules = ModuleInstall.getClient(context)
                if (!modules.areModulesAvailable(reader).await().areModulesAvailable()) {
                    modules.installModules(ModuleInstallRequest.newBuilder().addApi(reader).build()).await()
                    return@withContext Result.NotReady
                }
                val lines = reader.process(InputImage.fromBitmap(bitmap, 0)).await().textBlocks.flatMap { it.lines }.mapNotNull { line ->
                    val box = line.boundingBox ?: return@mapNotNull null
                    val first = line.elements.firstOrNull()?.symbols?.firstOrNull()?.boundingBox
                    SeenLine(line.text, box.left, box.top, box.right, box.bottom, first?.right ?: box.left)
                }
                Result.Found(lines, Picture(bitmap))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w("Picture", "Couldn't read a shared picture", e)
            Result.NotReady
        }
    }

    private class Picture(private val bitmap: Bitmap) : GrayPicture {
        override val width = bitmap.width
        override val height = bitmap.height
        override fun at(x: Int, y: Int): Int {
            val c = bitmap.getPixel(x, y)
            return ((c shr 16 and 255) * 299 + (c shr 8 and 255) * 587 + (c and 255) * 114) / 1000
        }
    }

    /** Opens the picture the right way up, made smaller only when it's far bigger than a screenshot. */
    private fun open(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, size) }
        if (size.outWidth <= 0 || size.outHeight <= 0) return null
        var sample = 1
        while (size.outWidth.toLong() / sample * (size.outHeight / sample) > MOST_PIXELS) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val turned = runCatching {
            resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        }.getOrNull()
        val degrees = when (turned) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
    }

    private const val MOST_PIXELS = 12_000_000L

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { waiting ->
        addOnSuccessListener { waiting.resume(it) }
        addOnFailureListener { waiting.resumeWithException(it) }
        addOnCanceledListener { waiting.cancel() }
    }
}
