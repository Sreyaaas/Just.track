package com.justtrack.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.SettleReminderTimes
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toJavaLocalTime
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toKotlinLocalDateTime

private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.US)
private val TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

/** Pick a day, today included, and a time. [current] is the reminder already set, if any. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderPicker(
    title: String,
    current: LocalDateTime?,
    onPick: (LocalDateTime) -> Unit,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit,
    now: LocalDateTime = remember { LocalDateTime.now() },
) {
    val start = remember {
        current?.takeIf { it.isAfter(now) } ?: SettleReminderTimes.suggestion(now.toKotlinLocalDateTime()).toJavaLocalDateTime()
    }
    var day by remember { mutableStateOf(start.toLocalDate()) }
    var time by remember { mutableStateOf(start.toLocalTime().withSecond(0).withNano(0)) }
    var pickingDay by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }
    val today = now.toLocalDate()

    fun timesOn(d: LocalDate): List<LocalTime> =
        SettleReminderTimes.timesOn(d.toKotlinLocalDate(), now.toKotlinLocalDateTime()).map { it.toJavaLocalTime() }

    fun choose(d: LocalDate) {
        day = d
        // Moving to today shouldn't leave a time that has gone by.
        if (!d.atTime(time).isAfter(now)) {
            val soon = now.plusMinutes(45).let { it.withMinute(it.minute / 15 * 15).withSecond(0).withNano(0) }
            time = timesOn(d).firstOrNull() ?: soon.toLocalTime().takeIf { soon.toLocalDate() == d } ?: LocalTime.of(23, 59)
        }
    }

    if (pickingDay) DayDialog(day, today, onPick = { choose(it); pickingDay = false }, onDismiss = { pickingDay = false })
    if (pickingTime) TimeDialog(time, onPick = { time = it; pickingTime = false }, onDismiss = { pickingTime = false })

    val at = day.atTime(time)
    val ahead = at.isAfter(now)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (ahead) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                contentColor = if (ahead) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(18.dp),
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(26.dp))
                    Column {
                        Text(
                            SettleReminderTimes.describe(at.toKotlinLocalDateTime(), now.toKotlinLocalDateTime()),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        if (!ahead) Text("That time has gone. Pick a later one.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Day", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val days = listOf(today to "Today", today.plusDays(1) to "Tomorrow", today.plusDays(3) to "In 3 days", today.plusDays(7) to "In a week")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    days.forEach { (d, label) ->
                        FilterChip(selected = day == d, onClick = { choose(d) }, label = { Text(label) })
                    }
                    val other = days.none { it.first == day }
                    FilterChip(
                        selected = other,
                        onClick = { pickingDay = true },
                        label = { Text(if (other) day.format(DAY) else "Pick a day") },
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Time", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val times = timesOn(day)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    times.forEach { t ->
                        FilterChip(selected = time == t, onClick = { time = t }, label = { Text(t.format(TIME)) })
                    }
                    val other = time !in times
                    FilterChip(
                        selected = other,
                        onClick = { pickingTime = true },
                        label = { Text(if (other) time.format(TIME) else "Other time") },
                    )
                }
            }

            Button(
                // The sheet may have been open a while, so check against the clock again.
                enabled = ahead,
                onClick = { if (at.isAfter(LocalDateTime.now())) onPick(at) else onPick(LocalDateTime.now().plusMinutes(1)) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            ) { Text(if (current == null) "Set reminder" else "Change reminder") }
            if (onRemove != null) {
                TextButton(onClick = onRemove, modifier = Modifier.fillMaxWidth()) { Text("Remove reminder") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayDialog(day: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    fun millis(d: LocalDate) = d.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = millis(day),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= millis(today)
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedDateMillis != null,
                onClick = { state.selectedDateMillis?.let { onPick(LocalDate.ofEpochDay(it / 86_400_000L)) } },
            ) { Text("Done") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) { DatePicker(state = state) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(time: LocalTime, onPick: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("What time?") },
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onPick(LocalTime.of(state.hour, state.minute)) }) { Text("Done") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
