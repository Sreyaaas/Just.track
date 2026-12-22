package com.justtrack.app.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.justtrack.app.ui.trips.forWhiteText
import kotlinx.coroutines.delay

/** The setting a search result was opened for, until its page has scrolled to it and lit it up. */
internal object SettingsJump {
    var to by mutableStateOf<String?>(null)
}

/** Marks a row or card as the setting called [title], so search can bring it into view and glow for a moment. */
internal fun Modifier.findable(title: String): Modifier = if (SettingsJump.to != title) this else composed {
    val into = remember { BringIntoViewRequester() }
    val glow = remember { Animatable(0f) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val room = with(LocalDensity.current) { 140.dp.toPx() }
    val color = MaterialTheme.colorScheme.primary
    LaunchedEffect(Unit) {
        // The page is still sliding in; its rows have no place on screen yet.
        delay(260)
        into.bringIntoView(Rect(0f, -room, size.width.toFloat(), size.height + room))
        repeat(2) {
            glow.animateTo(1f, tween(260))
            glow.animateTo(0f, tween(520))
        }
        SettingsJump.to = null
    }
    onSizeChanged { size = it }.bringIntoViewRequester(into).drawBehind {
        val out = 6.dp.toPx()
        drawRoundRect(
            color.copy(alpha = 0.26f * glow.value), androidx.compose.ui.geometry.Offset(-out, -out / 2),
            androidx.compose.ui.geometry.Size(this.size.width + 2 * out, this.size.height + out), CornerRadius(14.dp.toPx()),
        )
    }
}

/** A page in its own colour: its switches, chips, labels and buttons all follow it. */
@Composable
internal fun SettingsTint(tint: Color, content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val dark = cs.surface.luminance() < 0.5f
    val main = if (dark) lerp(tint, Color.White, 0.42f) else forWhiteText(tint)
    val soft = lerp(cs.surface, tint, if (dark) 0.34f else 0.2f)
    val onSoft = if (dark) lerp(tint, Color.White, 0.82f) else lerp(tint, Color.Black, 0.62f)
    MaterialTheme(
        colorScheme = cs.copy(
            primary = main, onPrimary = if (dark) Color(0xFF17131C) else Color.White,
            primaryContainer = soft, onPrimaryContainer = onSoft,
            secondaryContainer = soft, onSecondaryContainer = onSoft,
            surfaceContainerHighest = lerp(cs.surface, tint, if (dark) 0.2f else 0.13f),
            surfaceContainerLow = lerp(cs.surfaceContainerLow, tint, if (dark) 0.07f else 0.05f),
        ),
        shapes = MaterialTheme.shapes, typography = MaterialTheme.typography, content = content,
    )
}

/** The top of a page: the way back, its name as it read in the list, and what's on it. */
@Composable
internal fun SettingsPageHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 10.dp)) {
        IconButton(onClick = onBack, modifier = Modifier.padding(start = 4.dp, top = 8.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Text(title, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.padding(horizontal = 20.dp).semantics { heading() })
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
    }
}

/** A small picture for a switch, by its name, so a page of them can be scanned. None for ones not listed. */
internal fun settingIcon(title: String): ImageVector? = when (title) {
    "Animate background", "Animations" -> Icons.Rounded.Animation
    "Show percentages" -> Icons.Rounded.Percent
    "Budget rings", "Budget running out" -> Icons.Rounded.DataUsage
    "Category strip" -> Icons.Rounded.ViewCarousel
    "Helpful hints" -> Icons.Rounded.Lightbulb
    "Show month strip", "Last month" -> Icons.Rounded.CalendarMonth
    "Fill the chart with your budget" -> Icons.Rounded.WaterDrop
    "List groups by day" -> Icons.AutoMirrored.Rounded.FormatListBulleted
    "Suggest category from note" -> Icons.Rounded.AutoAwesome
    "Vibration feedback" -> Icons.Rounded.Vibration
    "Leave rent and EMIs out" -> Icons.Rounded.HomeWork
    "Lock the app" -> Icons.Rounded.Lock
    "Fingerprint too" -> Icons.Rounded.Fingerprint
    "Remind me to log spends", "Ticket reminders" -> Icons.Rounded.NotificationsActive
    "Renewal alerts", "Subscriptions you don't use" -> Icons.Rounded.Subscriptions
    "The evening before", "Quiet days" -> Icons.Rounded.NightsStay
    "Time to leave" -> Icons.Rounded.DirectionsRun
    "Stays" -> Icons.Rounded.Hotel
    "On the day of a late show" -> Icons.Rounded.TheaterComedy
    "Late payments for side work" -> Icons.Rounded.Work
    "On a trip", "Packing", "After a trip" -> Icons.Rounded.Luggage
    "Cards running low", "Credit cards", "Show friends' shares on credit cards" -> Icons.Rounded.CreditCard
    "Coupons ending" -> Icons.Rounded.LocalOffer
    "Multiple accounts" -> Icons.Rounded.AccountBalanceWallet
    "Payment requests" -> Icons.Rounded.QrCode2
    "Weekly auto-backup" -> Icons.Rounded.Backup
    "Lock auto-backups with a password" -> Icons.Rounded.Lock
    "Hide amounts" -> Icons.Rounded.VisibilityOff
    else -> null
}
