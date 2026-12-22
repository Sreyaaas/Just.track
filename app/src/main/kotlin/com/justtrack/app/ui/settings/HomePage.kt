package com.justtrack.app.ui.settings

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.Experiments
import com.justtrack.app.data.local.AppThemeStyle
import com.justtrack.app.data.local.BackdropIntensity
import com.justtrack.app.data.local.HomeBackdropStyle
import com.justtrack.app.data.local.LiquidStore
import com.justtrack.app.data.local.MainLayoutStyle
import com.justtrack.app.data.local.ThemeAppearanceMode
import com.justtrack.app.data.local.UserPreferences
import com.justtrack.app.ui.components.HomeBackdropPreviewTile
import com.justtrack.app.ui.theme.themePreviewSwatches

internal class HomeActions(
    val mode: (ThemeAppearanceMode) -> Unit,
    val theme: (AppThemeStyle) -> Unit,
    val layout: (MainLayoutStyle) -> Unit,
    val backdrop: (HomeBackdropStyle) -> Unit,
    val strength: (BackdropIntensity) -> Unit,
    val motion: (Boolean) -> Unit,
    val ringSlots: (Int) -> Unit,
    val percentages: (Boolean) -> Unit,
    val budgetRings: (Boolean) -> Unit,
    val strip: (Boolean) -> Unit,
    val monthStrip: (Boolean) -> Unit,
    val viaShown: (String, Boolean) -> Unit,
    val customVia: (String, String, Boolean) -> Unit,
    val hints: (Boolean) -> Unit,
    val resetHints: () -> Unit,
    val sundayFirst: (Boolean) -> Unit,
    val byDay: (Boolean) -> Unit,
)

/** How the app and its home screen look, on one page: a line for each setting, no boxes. The page itself is the preview. */
@Composable
internal fun ColumnScope.HomePage(prefs: UserPreferences, on: HomeActions) {
    Lines("Colours") {
        PickLine("Light or dark", ThemeAppearanceMode.entries, prefs.appearanceMode, { it.label }, on.mode, find = "Mode")
        Column(Modifier.fillMaxWidth().findable("Colours")) {
            NameAndValue("Theme", prefs.themeStyle.displayName)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp)) {
                AppThemeStyle.entries.forEach { t -> ThemeDot(t, t == prefs.themeStyle) { on.theme(t) } }
            }
        }
    }
    Lines("Background") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 6.dp).horizontalScroll(rememberScrollState())) {
            HomeBackdropStyle.offered.forEach { style ->
                HomeBackdropPreviewTile(style, prefs.homeBackdropIntensity.factor, prefs.homeBackdropStyle == style, { on.backdrop(style) })
            }
        }
        Text(prefs.homeBackdropStyle.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (prefs.homeBackdropStyle != HomeBackdropStyle.PLAIN) {
            PickLine("Strength", BackdropIntensity.entries, prefs.homeBackdropIntensity, { it.label }, on.strength)
            SwitchLine("Animate background", prefs.homeBackdropMotion, on.motion, if (prefs.animationsEnabled) null else "Needs Animations on, in Keypad & vibration")
        }
    }
    Lines("Home") {
        PickLine("Layout", MainLayoutStyle.entries, prefs.mainLayoutStyle, { it.displayName }, on.layout)
        PickLine("Icons around the chart", listOf(6, 8, 10, 12), prefs.chartRingSlots, { "$it" }, on.ringSlots)
        SwitchLine("Show percentages", prefs.showRingPercentages, on.percentages)
        SwitchLine("Budget rings", prefs.showBudgetRings, on.budgetRings, "Round the icons of categories with a budget")
        val context = LocalContext.current
        val liquid by remember { LiquidStore.flow(context) }.collectAsState()
        SwitchLine(
            "Budget liquid", liquid == true, { LiquidStore.save(context, it) },
            when {
                prefs.monthlyBudgetMinor <= 0L -> "Shows once you set a monthly budget"
                prefs.mainLayoutStyle != MainLayoutStyle.DONUT_RING && prefs.mainLayoutStyle != MainLayoutStyle.PIE_PLUS_RECENT -> "Shows on the layouts with a round chart"
                else -> "Fills the chart and drops as you spend"
            },
        )
        SwitchLine("Category strip", prefs.showBottomCategoryStrip, on.strip)
        SwitchLine("Show month strip", prefs.showMonthStrip, on.monthStrip, "Your pace and likely total, under the top bar")
        SwitchLine("List groups by day", prefs.defaultLedgerByDay, on.byDay, "Off groups it by category")
        PickLine("Weeks start on", listOf(false, true), prefs.weekStartsOnSunday, { if (it) "Sunday" else "Monday" }, on.sundayFirst)
        var menuPage by remember { mutableStateOf(false) }
        SideMenuOrderRow { menuPage = true }
        if (menuPage) SideMenuOrderPage(shows = { prefs.shows(it) }) { menuPage = false }
    }
    if (Experiments.ON) Lines("Adding expenses") {
        var appsPage by remember { mutableStateOf(false) }
        AppsOnExpensesRow(prefs.hiddenVia) { appsPage = true }
        if (appsPage) AppsOnExpensesPage(prefs.hiddenVia, on.viaShown, on.customVia) { appsPage = false }
        SwitchLine("Helpful hints", prefs.entryHints, on.hints, "When an entry looks like a payback, a refund or a transfer")
        if (prefs.entryHints && prefs.mutedHints.isNotEmpty()) TextButton(onClick = on.resetHints) { Text("Show hints again") }
    }
    Lines("App icon") { AppIcons() }
}

@Composable
private fun Lines(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().findable(title).padding(horizontal = 4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp).semantics { heading() })
        content()
    }
}

@Composable
private fun NameAndValue(name: String, value: String, modifier: Modifier = Modifier, end: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth().heightIn(min = 50.dp)) {
        Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        end()
    }
}

/** What it's set to, on the right. Tap to choose another. */
@Composable
internal fun <T> PickLine(name: String, options: List<T>, now: T, label: (T) -> String, onPick: (T) -> Unit, find: String = name) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().findable(find)) {
        NameAndValue(name, label(now), Modifier.clip(RoundedCornerShape(12.dp)).clickable { open = true }) {
            Icon(Icons.Rounded.UnfoldMore, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp).size(18.dp))
        }
        // Opens under the value, not under the name.
        Box(Modifier.align(Alignment.BottomEnd)) {
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { o ->
                    DropdownMenuItem(
                        text = { Text(label(o)) }, onClick = { open = false; onPick(o) },
                        trailingIcon = if (o == now) ({ Icon(Icons.Rounded.Check, contentDescription = "Chosen", modifier = Modifier.size(18.dp)) }) else null,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SwitchLine(name: String, checked: Boolean, onChange: (Boolean) -> Unit, note: String? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().findable(name).clip(RoundedCornerShape(12.dp)).toggleable(checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 50.dp).padding(vertical = 3.dp),
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null, modifier = Modifier.graphicsLayer { scaleX = 0.82f; scaleY = 0.82f })
    }
}

/** A theme as one round swatch: half its main colour, half its page. */
@Composable
private fun ThemeDot(theme: AppThemeStyle, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val swatches = themePreviewSwatches(theme)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(48.dp).clip(CircleShape).selectable(selected, role = Role.RadioButton, onClick = onClick).semantics { contentDescription = theme.displayName }
            .border(2.dp, if (selected) cs.primary else Color.Transparent, CircleShape),
    ) {
        Row(Modifier.size(36.dp).clip(CircleShape).border(1.dp, cs.outlineVariant, CircleShape)) {
            Box(Modifier.width(18.dp).fillMaxHeight().background(swatches[0]))
            Box(Modifier.width(18.dp).fillMaxHeight().background(swatches[2]))
        }
    }
}

@Composable
private fun AppIcons() {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var selected by remember { mutableStateOf(AppIconOption.current(context)) }
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(top = 8.dp)) {
        AppIconOption.entries.forEach { option ->
            val on = selected == option
            Column(
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.width(64.dp).clip(RoundedCornerShape(14.dp)).selectable(on, role = Role.RadioButton) {
                    if (!on) {
                        AppIconOption.apply(context, option)
                        selected = option
                        Toast.makeText(context, "Icon set to ${option.label}. Your home screen may take a moment to show it.", Toast.LENGTH_SHORT).show()
                    }
                },
            ) {
                // Adaptive icons are 108dp with a 66dp visible safe zone, so zoom about 1.5x inside the clipped tile.
                Box(Modifier.border(2.dp, if (on) cs.primary else Color.Transparent, RoundedCornerShape(17.dp)).padding(4.dp).size(48.dp).clip(RoundedCornerShape(13.dp)).border(1.dp, cs.outlineVariant, RoundedCornerShape(13.dp))) {
                    listOf(option.backgroundRes, option.foregroundRes).forEach { res ->
                        Image(painterResource(res), contentDescription = null, modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.48f; scaleY = 1.48f })
                    }
                }
                Text(option.label, style = MaterialTheme.typography.labelMedium, color = if (on) cs.onSurface else cs.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
