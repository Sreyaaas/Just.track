package com.justtrack.app.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.Feature
import com.justtrack.app.data.local.PlaceEntity
import com.justtrack.app.data.local.PlaceKind
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.domain.SharedLinks
import com.justtrack.app.ui.places.PlaceEditor
import com.justtrack.app.ui.watchlist.WatchEditor

/** Something another app shared, and the section it's being saved to. */
data class SharedItem(val text: String, val subject: String?, val to: Feature)

/** The sections something shared can be saved to, in the order they're offered. */
internal val SHARE_TO = listOf(Feature.LISTS, Feature.PLACES, Feature.WATCHLIST, Feature.WISHLIST)

/** Picks where something shared goes. Hidden when there's nowhere else. */
@Composable
internal fun SaveTo(current: Feature, options: List<Feature>, onMove: (Feature) -> Unit) {
    if (options.size < 2) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel("Save to")
        Choices(options, current, { it.title }) { if (it != current) onMove(it) }
    }
}

@Composable
internal fun SharedItemSheet(
    item: SharedItem,
    options: List<Feature>,
    places: List<PlaceEntity>,
    watchlist: List<WatchItemEntity>,
    subscriptions: List<String>,
    onMove: (Feature) -> Unit,
    onDismiss: () -> Unit,
    onSavePlace: (PlaceEntity) -> Unit,
    onSaveTitle: (WatchItemEntity) -> Unit,
    lists: List<com.justtrack.app.data.local.TodoListEntity> = emptyList(),
    /** To a list by id, or to a new one by name. */
    onAddToList: (Long?, String, List<String>) -> Unit = { _, _, _ -> },
) = key(item) {
    val thing = SharedLinks.read(item.text, item.subject)
    val header: @Composable () -> Unit = { SaveTo(item.to, options, onMove) }
    when (item.to) {
        Feature.PLACES -> PlaceEditor(
            // Sharing the same link again opens what's already there.
            start = places.firstOrNull { it.url.isNotBlank() && it.url == thing.url } ?: PlaceEntity(
                name = thing.title, kind = thing.placeKind ?: PlaceKind.SIGHT, city = thing.city, note = thing.note, url = thing.url,
            ),
            onDismiss = onDismiss,
            onSave = onSavePlace,
            header = header,
        )
        Feature.WATCHLIST -> WatchEditor(
            // The same link, or the same title from another app, opens what's already there.
            start = watchlist.firstOrNull { it.url.isNotBlank() && it.url == thing.url }
                ?: com.justtrack.app.domain.Watchlist.sameTitle(watchlist, thing.title, thing.watchKind ?: WatchKind.MOVIE)?.let { it.copy(url = it.url.ifBlank { thing.url }, whereTo = it.whereTo.ifBlank { thing.service }) }
                ?: WatchItemEntity(
                title = thing.title, kind = thing.watchKind ?: WatchKind.MOVIE, whereTo = thing.service, url = thing.url,
            ),
            services = subscriptions,
            friends = com.justtrack.app.ui.watchlist.WatchFriends.names(watchlist),
            others = watchlist,
            onDismiss = onDismiss,
            onSave = onSaveTitle,
            header = header,
        )
        Feature.LISTS -> com.justtrack.app.ui.todo.ShareToListSheet(
            text = listOfNotNull(item.subject?.takeIf { s -> !item.text.contains(s) }, item.text).joinToString("\n"),
            lists = lists,
            onDismiss = onDismiss,
            onAdd = onAddToList,
            header = header,
        )
        else -> Unit
    }
}
