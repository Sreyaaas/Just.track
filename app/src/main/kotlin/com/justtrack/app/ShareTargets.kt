package com.justtrack.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.Feature
import com.justtrack.app.ui.drawOn

/** Share-sheet entry that always saves to Saved chats, even for links from an AI app we don't know. */
const val CHAT_SHARE_SHORTCUT = "chat_share"
const val WISHLIST_SHARE_SHORTCUT = "wishlist_share"
const val PLACES_SHARE_SHORTCUT = "places_share"
const val WATCHLIST_SHARE_SHORTCUT = "watchlist_share"
const val LISTS_SHARE_SHORTCUT = "lists_share"

/** For payment screenshots. Android offers it only when a picture is shared. */
const val EXPENSE_SHARE_SHORTCUT = "expense_share"

/** For gift cards and vouchers shared as text or screenshots. */
const val CARDS_SHARE_SHORTCUT = "cards_share"

/** The app's sections in the system share sheet. */
object ShareTargets {
    /** The section picked in the share sheet, unless it was Saved chats or the app itself. */
    fun sectionOf(shortcutId: String?): Feature? = when (shortcutId) {
        WISHLIST_SHARE_SHORTCUT -> Feature.WISHLIST
        PLACES_SHARE_SHORTCUT -> Feature.PLACES
        WATCHLIST_SHARE_SHORTCUT -> Feature.WATCHLIST
        LISTS_SHARE_SHORTCUT -> Feature.LISTS
        else -> null
    }

    /**
     * Android doesn't say what is being shared, and when there's only room for one entry it shows the one
     * with the lowest rank, so Saved chats comes first. Pushing them one at a time gives the last one rank 0.
     */
    fun publish(context: Context) {
        if (com.justtrack.app.DemoMode.isOn(context)) return
        val prefs = AppPreferences(context).state.value
        // "Add to tickets" shows in the share sheet only while Tickets is on.
        runCatching {
            context.packageManager.setComponentEnabledSetting(
                android.content.ComponentName(context, "com.justtrack.app.AddToTickets"),
                if (prefs.shows(Feature.TICKETS)) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                android.content.pm.PackageManager.DONT_KILL_APP,
            )
        }
        // "Add gift card" shows in the share sheet only while Cards & coupons is on.
        runCatching {
            context.packageManager.setComponentEnabledSetting(
                android.content.ComponentName(context, "com.justtrack.app.AddToCards"),
                if (prefs.shows(Feature.CARDS)) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                android.content.pm.PackageManager.DONT_KILL_APP,
            )
        }
        runCatching {
            context.packageManager.setComponentEnabledSetting(
                android.content.ComponentName(context, "com.justtrack.app.AddToOnMe"),
                if (prefs.shows(Feature.ON_ME)) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                android.content.pm.PackageManager.DONT_KILL_APP,
            )
        }
        ShortcutManagerCompat.setDynamicShortcuts(
            context,
            listOfNotNull(
                target(context, CHAT_SHARE_SHORTCUT, "Saved chats", "Save this chat", "chats", "CHAT", Icons.Rounded.Forum, 0).takeIf { prefs.shows(Feature.CHATS) },
                target(context, WISHLIST_SHARE_SHORTCUT, "Wishlist", "Add to wishlist", "wishlist", "WISHLIST", Icons.Rounded.ShoppingBag, 1).takeIf { prefs.shows(Feature.WISHLIST) },
                target(context, PLACES_SHARE_SHORTCUT, "Places", "Save this place", "open?page=PLACES", "PLACES", Icons.Rounded.Place, 2).takeIf { prefs.shows(Feature.PLACES) },
                target(context, WATCHLIST_SHARE_SHORTCUT, "Watchlist", "Add to watchlist", "open?page=WATCHLIST", "WATCHLIST", Icons.Rounded.LiveTv, 3).takeIf { prefs.shows(Feature.WATCHLIST) },
                target(context, LISTS_SHARE_SHORTCUT, "Lists", "Add to a list", "open?page=LISTS", "LISTS", Icons.Rounded.Checklist, 4).takeIf { prefs.shows(Feature.LISTS) },
                target(context, CARDS_SHARE_SHORTCUT, "Gift card", "Add gift card", "open?page=CARDS", "CARDS", Icons.Rounded.CardGiftcard, 5).takeIf { prefs.shows(Feature.CARDS) },
                target(context, EXPENSE_SHARE_SHORTCUT, "New expense", "Add an expense", "entry?type=EXPENSE", "EXPENSE", Icons.Rounded.ReceiptLong, 6),
            ),
        )
    }

    private fun target(
        context: Context, id: String, name: String, longName: String, host: String, category: String, icon: ImageVector, rank: Int,
    ) = ShortcutInfoCompat.Builder(context, id)
        .setShortLabel(name)
        .setLongLabel(longName)
        .setIcon(IconCompat.createWithAdaptiveBitmap(tile(context, icon)))
        .setIntent(Intent(Intent.ACTION_VIEW, Uri.parse("justtrack://$host"), context, MainActivity::class.java))
        .setCategories(setOf("com.justtrack.app.category.$category"))
        .setLongLived(true)
        .setRank(rank)
        .build()

    /** The launcher cuts an adaptive icon to its own shape; only the middle 66 of 108dp is always visible. */
    private fun tile(context: Context, icon: ImageVector): Bitmap {
        val dp = context.resources.displayMetrics.density
        val size = (108 * dp).toInt()
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
            it.eraseColor(0xFF1F8A5B.toInt())
            icon.drawOn(Canvas(it), 36 * dp, 36 * dp, 36 * dp, android.graphics.Color.WHITE)
        }
    }
}
