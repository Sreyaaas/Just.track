package com.justtrack.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import com.justtrack.app.MainActivity
import com.justtrack.app.OpenChatActivity
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.data.local.WidgetStyle
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.domain.AiApp
import com.justtrack.app.domain.SettleReminderTimes
import com.justtrack.app.ui.chats.inReadingOrder
import com.justtrack.app.ui.chats.logoBitmap
import com.justtrack.app.ui.chats.savedAgo
import com.justtrack.app.ui.chats.sourceName
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.toKotlinLocalDateTime

internal data class ChatsWidgetData(val chats: List<SavedChatEntity>, val style: WidgetStyle)

/** Saved chats, each one a tap away from its own app. Shows as many as fit. */
internal class ChatsWidget : LiveWidget<ChatsWidgetData>() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val placedSize = DpSize(340.dp, 170.dp)

    override suspend fun load(context: Context): ChatsWidgetData = withContext(Dispatchers.IO) {
        ChatsWidgetData(
            chats = runCatching { JustTrackDatabase.getInstance(context).savedChatDao().getAll().inReadingOrder() }.getOrDefault(emptyList()),
            style = AppPreferences(context).state.value.widgetStyle,
        )
    }

    override fun sample(context: Context) = WidgetSamples.chats(context)

    @Composable
    override fun Content(context: Context, snapshot: ChatsWidgetData) {
        val ink = widgetInk(snapshot.style)
        val size = LocalSize.current
        val openAll = chatsIntent(context)

        if (snapshot.chats.isEmpty()) {
            Empty(context, ink, openAll)
            return
        }
        // One row of home screen is too short for a list, so the chats sit side by side as logos.
        if (size.height < 112.dp) {
            Row(
                modifier = cardModifier(ink, openAll, horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val count = ((size.width - 16.dp) / 76.dp).toInt().coerceIn(1, 4)
                snapshot.chats.take(count).forEach { chat ->
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .fillMaxHeight()
                            .clickable(actionStartActivity(OpenChatActivity.intent(context, chat)))
                            .padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Logo(context, ink, chat, (size.height - 42.dp).coerceIn(24.dp, 44.dp))
                        Spacer(GlanceModifier.height(4.dp))
                        WidgetText(chat.title, ink.text, 12.sp, FontWeight.Medium)
                    }
                }
            }
            return
        }

        // Two by two, big enough for a whole title.
        if (size.width >= 300.dp) {
            val across = if (size.width >= 480.dp) 3 else 2
            val lines = ((size.height - 24.dp - HEADER + GAP) / (TILE + GAP)).toInt().coerceIn(1, 5)
            val tileHeight = minOf((size.height - 24.dp - HEADER + GAP) / lines - GAP, 68.dp)
            Column(modifier = cardModifier(ink, openAll, horizontal = 12.dp)) {
                Row(modifier = GlanceModifier.fillMaxWidth().height(HEADER).padding(horizontal = 4.dp)) {
                    WidgetText("Saved chats", ink.muted, 12.sp, FontWeight.Medium, GlanceModifier.defaultWeight())
                    val hidden = snapshot.chats.size - lines * across
                    if (hidden > 0) WidgetText("$hidden more", ink.accent, 12.sp, FontWeight.Medium)
                }
                snapshot.chats.take(lines * across).chunked(across).forEachIndexed { n, row ->
                    if (n > 0) Spacer(GlanceModifier.height(GAP))
                    Row(modifier = GlanceModifier.fillMaxWidth().height(tileHeight)) {
                        row.forEachIndexed { i, chat ->
                            if (i > 0) Spacer(GlanceModifier.width(GAP))
                            Row(
                                modifier = GlanceModifier.defaultWeight().fillMaxHeight().roundedBg(ink.tile, 16.dp)
                                    .clickable(actionStartActivity(OpenChatActivity.intent(context, chat))).padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Logo(context, ink, chat, 28.dp)
                                Spacer(GlanceModifier.width(9.dp))
                                Column(modifier = GlanceModifier.defaultWeight()) {
                                    val due = chat.remindAtMillis != null && chat.remindedAtMillis != null
                                    WidgetText(chat.title, ink.text, 13.sp, FontWeight.Medium, maxLines = if (due) 1 else 2)
                                    if (due) WidgetText("Come back to this", ink.accent, 12.sp)
                                }
                            }
                        }
                        repeat(across - row.size) { Spacer(GlanceModifier.width(GAP)); Spacer(GlanceModifier.defaultWeight()) }
                    }
                }
            }
            return
        }

        val rows = ((size.height - 24.dp - HEADER) / SMALLEST_ROW).toInt().coerceIn(1, 8)
        // Rows share the height when the list is full; a short list stays at the top.
        val rowHeight = minOf((size.height - 24.dp - HEADER) / rows, 52.dp)
        val wide = size.width >= 200.dp
        Column(modifier = cardModifier(ink, openAll)) {
            Row(modifier = GlanceModifier.fillMaxWidth().height(HEADER)) {
                WidgetText("Saved chats", ink.muted, 12.sp, FontWeight.Medium, GlanceModifier.defaultWeight())
                val hidden = snapshot.chats.size - rows
                if (hidden > 0 && wide) WidgetText("$hidden more", ink.accent, 12.sp, FontWeight.Medium)
            }
            snapshot.chats.take(rows).forEach { chat ->
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .clickable(actionStartActivity(OpenChatActivity.intent(context, chat))),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Logo(context, ink, chat, 34.dp)
                    Spacer(GlanceModifier.width(12.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        WidgetText(chat.title, ink.text, 14.sp, FontWeight.Medium)
                        val (note, due) = secondLine(chat)
                        WidgetText(note, if (due) ink.accent else ink.muted, 12.sp)
                    }
                }
            }
        }
    }

    @Composable
    private fun Empty(context: Context, ink: WidgetInk, openAll: Intent) {
        Row(modifier = cardModifier(ink, openAll), verticalAlignment = Alignment.CenterVertically) {
            IconDisc(context, Icons.Rounded.Forum, ink.receive, 40.dp)
            Spacer(GlanceModifier.width(12.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetText("No chats saved yet", ink.text, 14.sp, FontWeight.Medium)
                WidgetText("Share one from ChatGPT, Claude or Gemini", ink.muted, 12.sp, maxLines = 2)
            }
        }
    }

    @Composable
    private fun Logo(context: Context, ink: WidgetInk, chat: SavedChatEntity, size: Dp) {
        val app = AiApp.fromUrl(chat.url)
        val bitmap = logoBitmap(context, app, size)
        if (bitmap == null) {
            IconDisc(context, Icons.Rounded.Forum, ink.receive, size)
        } else {
            Image(provider = ImageProvider(bitmap), contentDescription = app.label, modifier = GlanceModifier.size(size))
        }
    }

    /** The reminder if there is one, otherwise where it came from; true when it's due. */
    private fun secondLine(chat: SavedChatEntity): Pair<String, Boolean> {
        val remindAt = chat.remindAtMillis
        return when {
            remindAt != null && chat.remindedAtMillis != null -> "You asked to come back to this" to true
            remindAt != null -> {
                val at = LocalDateTime.ofInstant(Instant.ofEpochMilli(remindAt), ZoneId.systemDefault())
                "${sourceName(chat)} · reminder ${SettleReminderTimes.describe(at.toKotlinLocalDateTime(), LocalDateTime.now().toKotlinLocalDateTime()).replace("To", "to")}" to false
            }
            else -> "${sourceName(chat)} · ${savedAgo(chat.createdAtMillis)}" to false
        }
    }

    private companion object {
        val HEADER = 20.dp
        val SMALLEST_ROW = 41.dp
        val TILE = 48.dp
        val GAP = 6.dp
    }
}

internal fun chatsIntent(context: Context): Intent =
    Intent(Intent.ACTION_VIEW, "justtrack://chats".toUri(), context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

class ChatsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ChatsWidget()
}
