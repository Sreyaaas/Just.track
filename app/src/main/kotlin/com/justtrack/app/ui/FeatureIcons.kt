package com.justtrack.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.DirectionsSubway
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.ui.graphics.vector.ImageVector
import com.justtrack.app.data.local.Feature

internal val Feature.icon: ImageVector
    get() = when (this) {
        Feature.TRIPS -> Icons.Rounded.FlightTakeoff
        Feature.SETTLE_UP -> Icons.Rounded.Handshake
        Feature.BILLS -> Icons.Rounded.EventRepeat
        Feature.CARDS -> Icons.Rounded.CreditCard
        Feature.SIDE_INCOME -> Icons.Rounded.Work
        Feature.LISTS -> Icons.Rounded.Checklist
        Feature.WISHLIST -> Icons.Rounded.BookmarkAdded
        Feature.INVESTMENTS -> Icons.AutoMirrored.Rounded.TrendingUp
        Feature.CHATS -> Icons.Rounded.Forum
        Feature.PLACES -> Icons.Rounded.Place
        Feature.WATCHLIST -> Icons.Rounded.LiveTv
        Feature.TICKETS -> Icons.Rounded.ConfirmationNumber
        Feature.ON_ME -> Icons.Rounded.TaskAlt
        Feature.METRO -> Icons.Rounded.DirectionsSubway
        Feature.TRENDS -> Icons.Rounded.BarChart
    }

/** On me's icon, for its chip on Home. */
internal val onMeIcon: ImageVector get() = Icons.Rounded.TaskAlt
