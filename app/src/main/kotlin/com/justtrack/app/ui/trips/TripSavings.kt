package com.justtrack.app.ui.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.TripSavingsPlan
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val dayFmt = DateTimeFormatter.ofPattern("d MMM yyyy")

private fun parseMinor(raw: String): Long? =
    raw.trim().replace(",", "").toBigDecimalOrNull()
        ?.takeIf { it.signum() >= 0 }
        ?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong()

fun TripEntity.savingsPlan(today: LocalDate = LocalDate.now()): TripSavingsPlan? {
    val goal = savingsGoalMinor ?: return null
    val deadline = TripSavingsPlan.deadline(
        savingsByEpochDay?.let(LocalDate::ofEpochDay),
        startDateEpochDay?.let(LocalDate::ofEpochDay),
    )
    return TripSavingsPlan(goal, savedMinor, deadline, today)
}

/** Savings progress for a trip, or an invitation to set a goal for trips that haven't started. */
@Composable
fun TripSavingsCard(
    trip: TripEntity,
    currency: String,
    privacyBlur: Boolean,
    onEditGoal: () -> Unit,
    onAddSavings: () -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val plan = trip.savingsPlan()
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = privacyBlur)

    val started = trip.startDateEpochDay?.let { it <= LocalDate.now().toEpochDay() } == true
    if (plan == null) {
        if (started) return
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(16.dp),
            ) {
                Icon(Icons.Rounded.Savings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Save up for this trip", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Text(
                        "Set an amount and see how much to put aside each day.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onEditGoal) { Text("Set goal") }
            }
        }
        return
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Savings, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Savings goal",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onEditGoal) { Text("Edit") }
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    money(plan.savedMinor),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    " of ${money(plan.goalMinor)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
            LinearProgressIndicator(
                progress = { plan.progress },
                color = if (plan.reached) trackerColors.income else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
            val pace = when {
                plan.reached -> "Goal reached. Enjoy the trip!"
                plan.byDate == null -> "${money(plan.remainingMinor)} to go. Add a trip date to see a daily amount."
                plan.outOfTime -> "${money(plan.remainingMinor)} short of the goal."
                plan.perDayMinor != null && (plan.daysLeft ?: 0) > 21 ->
                    "Save ${money(plan.perDayMinor!!)}/day (${money(plan.perWeekMinor!!)}/week) to make it by ${plan.byDate.format(dayFmt)}"
                else -> "Save ${money(plan.perDayMinor ?: plan.remainingMinor)}/day to make it by ${plan.byDate.format(dayFmt)}"
            }
            Text(
                pace,
                style = MaterialTheme.typography.bodyMedium,
                color = when {
                    plan.reached -> trackerColors.income
                    plan.outOfTime -> trackerColors.expense
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
            if (!plan.reached || trip.savedMinor > 0L) {
                OutlinedButton(
                    onClick = onAddSavings,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add savings")
                }
            }
        }
    }
}

/**
 * Dialogs for the savings card. They live at screen level, outside the scrolling list, so opening
 * the keyboard (which re-lays out the list) can't close them.
 */
@Composable
fun AddSavingsDialog(
    tripName: String,
    currency: String,
    maxTakeOutMinor: Long,
    onDismiss: () -> Unit,
    onConfirm: (deltaMinor: Long) -> Unit,
) {
    var amount by remember { mutableStateOf("") }
    var takingOut by remember { mutableStateOf(false) }
    val minor = parseMinor(amount) ?: 0L
    val tooMuch = takingOut && minor > maxTakeOutMinor
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (takingOut) "Take out of $tripName savings" else "Add to $tripName savings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (maxTakeOutMinor > 0L) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !takingOut, onClick = { takingOut = false }, label = { Text("Put aside") })
                        FilterChip(selected = takingOut, onClick = { takingOut = true }, label = { Text("Take out") })
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (${MoneyFormat.symbolFor(currency)})") },
                    singleLine = true,
                    isError = tooMuch,
                    supportingText = if (tooMuch) {
                        { Text("Only ${MoneyFormat.format(maxTakeOutMinor, currency)} saved") }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "This only keeps count. It doesn't move money or change your spending.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(enabled = minor > 0L && !tooMuch, onClick = { onConfirm(if (takingOut) -minor else minor) }) {
                Text(if (takingOut) "Take out" else "Add")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SavingsGoalDialog(
    trip: TripEntity,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (goalMinor: Long?, savedMinor: Long, byEpochDay: Long?) -> Unit,
) {
    fun plain(minor: Long?) = minor?.takeIf { it > 0L }?.let { MoneyFormat.formatPlainNumber(it) } ?: ""
    var goal by remember { mutableStateOf(plain(trip.savingsGoalMinor)) }
    var saved by remember { mutableStateOf(plain(trip.savedMinor)) }
    var byEpochDay by remember { mutableStateOf(trip.savingsByEpochDay) }
    var pickingDate by remember { mutableStateOf(false) }
    val tripStart = trip.startDateEpochDay?.let(LocalDate::ofEpochDay)
    val goalMinor = parseMinor(goal)
    val savedMinor = if (saved.isBlank()) 0L else parseMinor(saved)

    if (pickingDate) {
        val tomorrowUtc = LocalDate.now().plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (byEpochDay ?: trip.startDateEpochDay)?.let { it * 86_400_000L } ?: tomorrowUtc,
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= tomorrowUtc
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { byEpochDay = it / 86_400_000L }
                    pickingDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Savings goal for ${trip.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = goal,
                    onValueChange = { goal = it },
                    label = { Text("Goal (${MoneyFormat.symbolFor(currency)})") },
                    placeholder = { Text("30,000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = saved,
                    onValueChange = { saved = it },
                    label = { Text("Saved so far (${MoneyFormat.symbolFor(currency)})") },
                    singleLine = true,
                    isError = savedMinor == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Save by", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (tripStart != null) {
                        FilterChip(
                            selected = byEpochDay == null,
                            onClick = { byEpochDay = null },
                            label = { Text("Trip start, ${tripStart.format(DateTimeFormatter.ofPattern("d MMM"))}") },
                        )
                    }
                    FilterChip(
                        selected = byEpochDay != null,
                        onClick = { pickingDate = true },
                        label = {
                            Text(
                                byEpochDay?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("d MMM yyyy")) } ?: "Other date",
                                maxLines = 1,
                            )
                        },
                    )
                }
                if (tripStart == null && byEpochDay == null) {
                    Text(
                        "Without a date you'll see what's left, but not a daily amount.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = goalMinor != null && goalMinor > 0L && savedMinor != null,
                onClick = { onSave(goalMinor, savedMinor ?: 0L, byEpochDay) },
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (trip.savingsGoalMinor != null) {
                    TextButton(onClick = { onSave(null, 0L, null) }) { Text("Remove") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
