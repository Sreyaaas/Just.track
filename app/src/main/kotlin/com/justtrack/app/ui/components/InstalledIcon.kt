package com.justtrack.app.ui.components

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.drawable.toBitmap

/**
 * The real icon of an app that's on this phone, read from Android, so a brand is drawn as itself without the app
 * carrying a copy. Null when it isn't installed; the caller then draws its own mark.
 */
object InstalledIcon {
    private val cache = HashMap<String, ImageBitmap?>()

    fun of(context: Context, pkg: String): ImageBitmap? = synchronized(cache) {
        cache.getOrPut(pkg) {
            runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(144, 144).asImageBitmap() }.getOrNull()
        }
    }
}

/** Draws [pkg]'s icon if installed and returns true; false and nothing drawn otherwise. */
@Composable
fun InstalledAppIcon(pkg: String?, size: Dp, modifier: Modifier = Modifier): Boolean {
    if (pkg == null) return false
    val context = LocalContext.current
    val icon = remember(pkg) { InstalledIcon.of(context, pkg) } ?: return false
    Image(icon, contentDescription = null, modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.28f)))
    return true
}
