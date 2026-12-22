package com.justtrack.app.ui.sections

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Photos on their way to an AI app: copies in the app's cache, so the other app can be let in to read just these. */
internal object AiPhotos {
    const val MOST = 8
    private fun folder(context: Context) = File(context.cacheDir, "share/ai").apply { mkdirs() }

    private fun uri(context: Context, file: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)

    /** An empty file for the camera to fill. */
    fun blank(context: Context): Uri {
        clean(context)
        return uri(context, File(folder(context), "photo-${System.currentTimeMillis()}.jpg"))
    }

    suspend fun keep(context: Context, from: List<Uri>): List<Uri> = withContext(Dispatchers.IO) {
        clean(context)
        from.take(MOST).mapIndexedNotNull { i, source ->
            runCatching {
                val file = File(folder(context), "photo-${System.currentTimeMillis()}-$i." + if (context.contentResolver.getType(source) == "image/png") "png" else "jpg")
                val read = context.contentResolver.openInputStream(source)?.use { input -> file.outputStream().use { input.copyTo(it) } } ?: 0L
                if (read > 0L) uri(context, file) else null
            }.onFailure { android.util.Log.w("AiPhotos", "Couldn't keep a picture", it) }.getOrNull()
        }
    }

    /** Copies older than an hour have been sent, or never will be. */
    private fun clean(context: Context) {
        folder(context).listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 3_600_000L }?.forEach { it.delete() }
    }
}

/** Pick or take the photos that go along with a question. */
@Composable
internal fun PhotosRow(photos: List<Uri>, label: String = "Add photos or screenshots", onChange: (List<Uri>) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    var taking by rememberSaveable { mutableStateOf<Uri?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(AiPhotos.MOST)) { picked ->
        if (picked.isNotEmpty()) scope.launch {
            val kept = AiPhotos.keep(context, picked)
            if (kept.size < picked.size) Toast.makeText(context, "Couldn't open ${if (kept.isEmpty()) "that" else "every"} picture", Toast.LENGTH_SHORT).show()
            onChange((photos + kept).take(AiPhotos.MOST))
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { took ->
        taking?.takeIf { took }?.let { onChange((photos + it).take(AiPhotos.MOST)) }
        taking = null
    }
    Surface(
        onClick = { runCatching { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } },
        shape = RoundedCornerShape(14.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp)) {
            Icon(if (photos.isEmpty()) Icons.Rounded.AddPhotoAlternate else Icons.Rounded.CheckCircle, contentDescription = null, tint = cs.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(if (photos.isEmpty()) label else if (photos.size == 1) "1 photo goes with it" else "${photos.size} photos go with it", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (photos.isNotEmpty()) TextButton(onClick = { onChange(emptyList()) }) { Text("Clear") }
            IconButton(
                onClick = {
                    val to = AiPhotos.blank(context)
                    taking = to
                    runCatching { camera.launch(to) }.onFailure { taking = null; Toast.makeText(context, "No camera app on this phone", Toast.LENGTH_SHORT).show() }
                },
            ) { Icon(Icons.Rounded.PhotoCamera, contentDescription = "Take a photo", tint = cs.onSurfaceVariant) }
        }
    }
}
