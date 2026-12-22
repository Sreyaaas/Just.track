package com.justtrack.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import com.justtrack.app.MainActivity
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.TodoItemEntity
import com.justtrack.app.data.local.TodoListEntity
import com.justtrack.app.data.local.WidgetStyle
import com.justtrack.app.data.local.getInstance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class ListWidgetData(
    val list: TodoListEntity?,
    /** Not done yet, in the list's order. */
    val left: List<TodoItemEntity>,
    val done: Int,
    val style: WidgetStyle,
)

/** A list on the home screen: tick things off right there. Shows the pinned list, or the one with most to do. */
internal class ListWidget : LiveWidget<ListWidgetData>() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val placedSize = DpSize(340.dp, 170.dp)

    override suspend fun load(context: Context): ListWidgetData = withContext(Dispatchers.IO) {
        val style = AppPreferences(context).state.value.widgetStyle
        runCatching {
            val dao = JustTrackDatabase.getInstance(context).todoDao()
            val lists = dao.getLists().filter { !it.isArchived }
            val items = dao.getItems().groupBy { it.listId }
            val list = lists.filter { it.isPinned }.maxByOrNull { it.createdAtMillis }
                ?: lists.maxByOrNull { l -> items[l.id].orEmpty().count { !it.isDone } }
            val mine = list?.let { items[it.id] }.orEmpty()
            ListWidgetData(list, mine.filter { !it.isDone }.sortedWith(compareBy({ it.sortOrder }, { it.id })), mine.count { it.isDone }, style)
        }.getOrDefault(ListWidgetData(null, emptyList(), 0, style))
    }

    override fun sample(context: Context) = WidgetSamples.list(context)

    @Composable
    override fun Content(context: Context, snapshot: ListWidgetData) {
        val ink = widgetInk(snapshot.style)
        val size = LocalSize.current
        val list = snapshot.list
        val open = listIntent(context, list?.id)
        if (list == null) {
            Row(modifier = cardModifier(ink, open), verticalAlignment = Alignment.CenterVertically) {
                WidgetText("📝", ink.text, 26.sp)
                Spacer(GlanceModifier.width(12.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    WidgetText("No lists yet", ink.text, 14.sp, FontWeight.Medium)
                    WidgetText("Make one in the app", ink.muted, 12.sp)
                }
            }
            return
        }
        val total = snapshot.left.size + snapshot.done
        val title = "${list.emoji.ifEmpty { "📝" }} ${list.name}"
        val count = if (snapshot.left.isEmpty()) "All done" else "${snapshot.left.size} left"
        // One row of home screen: the name and what's next.
        if (size.height < 112.dp) {
            Row(modifier = cardModifier(ink, open, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                snapshot.left.firstOrNull()?.let { Tick(context, ink, it, 36.dp) }
                Column(modifier = GlanceModifier.defaultWeight().padding(start = 6.dp)) {
                    WidgetText(snapshot.left.firstOrNull()?.text ?: "All done 🎉", ink.text, 14.sp, FontWeight.Medium)
                    WidgetText("$title · $count", ink.muted, 12.sp)
                }
            }
            return
        }
        val rows = ((size.height - 24.dp - HEADER) / ROW).toInt().coerceIn(1, 9)
        Column(modifier = cardModifier(ink, open)) {
            Row(modifier = GlanceModifier.fillMaxWidth().height(HEADER), verticalAlignment = Alignment.CenterVertically) {
                WidgetText(title, ink.text, 14.sp, FontWeight.Medium, GlanceModifier.defaultWeight())
                WidgetText(if (total == 0) "Empty" else count, ink.muted, 12.sp, FontWeight.Medium)
                if (total > 0) {
                    Spacer(GlanceModifier.width(8.dp))
                    // Fills as things get ticked.
                    Ring(context, snapshot.done / total.toFloat(), ink.accent, ink.track, 18.dp, 4.dp, "${snapshot.done} of $total done") {}
                }
            }
            if (snapshot.left.isEmpty()) {
                Spacer(GlanceModifier.height(6.dp))
                WidgetText(if (total == 0) "Add things in the app" else "All done 🎉", ink.muted, 13.sp)
            }
            snapshot.left.take(rows).forEach { item ->
                Row(modifier = GlanceModifier.fillMaxWidth().height(ROW), verticalAlignment = Alignment.CenterVertically) {
                    Tick(context, ink, item, ROW)
                    WidgetText(item.text, ink.text, 14.sp, modifier = GlanceModifier.defaultWeight().padding(start = 4.dp))
                    item.priceMinor?.let { WidgetText(com.justtrack.app.ui.todo.rupees(it), ink.muted, 12.sp) }
                }
            }
        }
    }

    /** The circle: tapping it ticks the thing off without opening the app. */
    @Composable
    private fun Tick(context: Context, ink: WidgetInk, item: TodoItemEntity, size: androidx.compose.ui.unit.Dp) {
        Box(
            modifier = GlanceModifier.size(size).clickable(actionRunCallback<TickListItem>(actionParametersOf(ItemKey to item.id))),
            contentAlignment = Alignment.Center,
        ) {
            OpenCircle(context, ink.accent, 18.dp)
        }
    }

    companion object {
        val HEADER = 22.dp
        val ROW = 32.dp
    }
}

private val ItemKey = ActionParameters.Key<Long>("item")

/** Ticks one item off from the widget. */
class TickListItem : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ItemKey] ?: return
        val dao = JustTrackDatabase.getInstance(context).todoDao()
        val item = dao.findItem(id) ?: return
        if (!item.isDone) {
            dao.setDone(id, true, System.currentTimeMillis())
            if (item.repeatDaily) dao.addToStreak(id, 1)
            com.justtrack.app.notifications.ListReminders.cancel(context, id)
        }
        JustTrackWidgetUpdater.refreshAll(context)
    }
}

internal fun listIntent(context: Context, id: Long?): Intent =
    Intent(Intent.ACTION_VIEW, (if (id == null) "justtrack://open?page=LISTS" else "justtrack://list?id=$id").toUri(), context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

class ListWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ListWidget()
}
