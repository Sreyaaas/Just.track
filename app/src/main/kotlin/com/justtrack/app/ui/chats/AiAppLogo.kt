package com.justtrack.app.ui.chats

import android.content.Context
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.justtrack.app.R
import com.justtrack.app.domain.AiApp
import com.justtrack.app.widget.logoTile

/** A white mark on the app's own colour, so a mixed list still looks like one set. */
private class LogoStyle(@DrawableRes val mark: Int, val colors: List<Long>, val size: Float = 0.6f) {
    val tile: Brush = if (colors.size == 1) SolidColor(Color(colors.first())) else Brush.linearGradient(colors.map { Color(it) })
}

private fun solid(color: Long) = listOf(color)
private fun blend(vararg colors: Long) = colors.toList()

/** The same logo for a widget; null for an app we have no logo for. */
internal fun logoBitmap(context: Context, app: AiApp, size: Dp): Bitmap? =
    fullIcon(app)?.let { res ->
        val px = (size.value * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)
        android.graphics.BitmapFactory.decodeResource(context.resources, res)?.let { Bitmap.createScaledBitmap(it, px, px, true).rounded(px * 0.28f) }
    } ?: styleFor(app)?.let { logoTile(context, it.mark, it.colors, it.size, size) }

/** The same corners as the other logos have. */
private fun Bitmap.rounded(radius: Float): Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { out ->
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    paint.shader = android.graphics.BitmapShader(this, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
    android.graphics.Canvas(out).drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, paint)
}

/** Apps whose logo is the whole app icon, as the app itself shows it (Gemini's coloured sparkle on white). */
@DrawableRes
private fun fullIcon(app: AiApp): Int? = when (app) {
    AiApp.GEMINI -> R.drawable.ai_gemini_app
    else -> null
}

private fun styleFor(app: AiApp): LogoStyle? = when (app) {
    AiApp.CHATGPT -> LogoStyle(R.drawable.ai_openai, solid(0xFF0D0D0D))
    AiApp.CLAUDE -> LogoStyle(R.drawable.ai_claude, solid(0xFFD97757), 0.58f)
    AiApp.GEMINI -> LogoStyle(R.drawable.ai_gemini, blend(0xFF3186FF, 0xFF6F7BF7, 0xFFB86CD9))
    AiApp.GOOGLE_AI_MODE -> LogoStyle(R.drawable.ai_google, solid(0xFF1A73E8), 0.52f)
    AiApp.DEEPSEEK -> LogoStyle(R.drawable.ai_deepseek, solid(0xFF4D6BFE), 0.66f)
    AiApp.KIMI -> LogoStyle(R.drawable.ai_kimi, solid(0xFF1B1B1F), 0.5f)
    AiApp.GROK -> LogoStyle(R.drawable.ai_grok, solid(0xFF000000))
    AiApp.PERPLEXITY -> LogoStyle(R.drawable.ai_perplexity, solid(0xFF1F7A86))
    AiApp.COPILOT -> LogoStyle(R.drawable.ai_copilot, blend(0xFF0588F7, 0xFF8C48FF, 0xFFF2598A))
    AiApp.META_AI -> LogoStyle(R.drawable.ai_metaai, blend(0xFF0A7CFF, 0xFF9553FF, 0xFFE541FF))
    AiApp.MISTRAL -> LogoStyle(R.drawable.ai_mistral, blend(0xFFFF8205, 0xFFE10500), 0.56f)
    AiApp.QWEN -> LogoStyle(R.drawable.ai_qwen, solid(0xFF5A45F2))
    AiApp.ZAI -> LogoStyle(R.drawable.ai_zai, solid(0xFF2D2D2D), 0.54f)
    AiApp.MINIMAX -> LogoStyle(R.drawable.ai_minimax, blend(0xFFE2167E, 0xFFFE603C))
    AiApp.DOUBAO -> LogoStyle(R.drawable.ai_doubao, solid(0xFF1E37FC))
    AiApp.MANUS -> LogoStyle(R.drawable.ai_manus, solid(0xFF34322D))
    AiApp.POE -> LogoStyle(R.drawable.ai_poe, blend(0xFF46A6F7, 0xFF8364FF, 0xFFCF4BFF))
    AiApp.NOTEBOOKLM -> LogoStyle(R.drawable.ai_notebooklm, solid(0xFF202124))
    AiApp.AI_STUDIO -> LogoStyle(R.drawable.ai_aistudio, solid(0xFF3B3F46))
    AiApp.HUGGING_CHAT -> LogoStyle(R.drawable.ai_huggingface, solid(0xFFE08A00), 0.66f)
    AiApp.PI -> LogoStyle(R.drawable.ai_inflection, solid(0xFF0B5A3C), 0.54f)
    AiApp.YUANBAO -> LogoStyle(R.drawable.ai_yuanbao, solid(0xFF00A35A))
    AiApp.OTHER -> null
}

@Composable
fun AiAppLogo(app: AiApp, size: Dp, modifier: Modifier = Modifier) {
    fullIcon(app)?.let { res ->
        androidx.compose.foundation.Image(
            painterResource(res), contentDescription = null,
            modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).border(1.dp, Color.Black.copy(alpha = 0.06f), RoundedCornerShape(size * 0.28f)),
        )
        return
    }
    val style = styleFor(app)
    val shape = RoundedCornerShape(size * 0.28f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(shape)
            .then(
                if (style != null) {
                    Modifier
                        .background(style.tile)
                        // Keeps the black tiles visible on a black background.
                        .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
                } else {
                    Modifier.background(MaterialTheme.colorScheme.secondaryContainer)
                },
            ),
    ) {
        if (style != null) {
            Icon(
                painter = painterResource(style.mark),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * style.size),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Forum,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(size * 0.52f),
            )
        }
    }
}
