package com.justtrack.app.ui.subscriptions

import com.justtrack.app.ui.components.ModalBottomSheet
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.ui.components.sheetScroll
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RefundEntity
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private fun day(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("d MMM"))

/** A free trial: cancel it in time, or keep it as a normal subscription. */
@Composable
internal fun TrialRow(
    bill: RecurringBillEntity,
    todayEpoch: Long,
    onOpen: () -> Unit,
    onCancelled: () -> Unit,
    onKeep: () -> Unit,
    onCharged: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTrackerColors.current
    val daysLeft = bill.nextDueEpochDay - todayEpoch
    val over = daysLeft < 0L
    val soon = daysLeft <= bill.reminderDaysBefore
    val price = MoneyFormat.format(bill.amountMinor, bill.currency, masked = LocalPrivacyBlur.current)
    ActionCard(
        logo = billLogo(bill),
        icon = Icons.Rounded.HourglassTop,
        title = bill.name,
        subtitle = when {
            over -> "Ended ${day(bill.nextDueEpochDay)}. Did it charge you $price?"
            daysLeft == 0L -> "Charges $price today"
            daysLeft == 1L -> "Charges $price tomorrow"
            else -> "Charges $price on ${day(bill.nextDueEpochDay)}, in $daysLeft days"
        },
        urgent = soon,
        color = if (soon) colors.expenseContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLow,
        onOpen = onOpen,
        modifier = modifier,
    ) {
        if (over) {
            SmallButton("Yes, log it", onCharged)
            SmallButton("No, I cancelled", onCancelled, filled = false)
        } else {
            SmallButton("I cancelled it", onCancelled)
            SmallButton("Keep it", onKeep, filled = false)
        }
    }
}

/** A refund you're waiting for, or one that has arrived. */
@Composable
internal fun RefundRow(
    refund: RefundEntity,
    todayEpoch: Long,
    onOpen: () -> Unit,
    onCame: () -> Unit,
    onCameDontLog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTrackerColors.current
    val late = todayEpoch - refund.expectedEpochDay
    val price = MoneyFormat.format(refund.amountMinor, refund.currency, masked = LocalPrivacyBlur.current)
    val received = refund.receivedEpochDay
    val overdue = received == null && late > 0L
    ActionCard(
        logo = com.justtrack.app.ui.components.brandLogoFor(refund.title, refund.notes),
        icon = Icons.Rounded.SettingsBackupRestore,
        title = refund.title,
        subtitle = when {
            received != null -> "$price came back ${day(received)}"
            late > 1L -> "$price, $late days late"
            late == 1L -> "$price, 1 day late"
            late == 0L -> "$price, expected today"
            else -> "$price, expected by ${day(refund.expectedEpochDay)}"
        },
        urgent = overdue,
        color = if (overdue) colors.expenseContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLow,
        onOpen = onOpen,
        modifier = modifier,
    ) {
        if (received == null) {
            SmallButton("It came", onCame)
            SmallButton("Came, don't log it", onCameDontLog, filled = false)
        }
    }
}

@Composable
private fun SmallButton(label: String, onClick: () -> Unit, filled: Boolean = true) {
    val padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
    if (filled) {
        FilledTonalButton(onClick = onClick, shape = RoundedCornerShape(12.dp), contentPadding = padding) { Text(label) }
    } else {
        TextButton(onClick = onClick, contentPadding = padding) { Text(label) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionCard(
    logo: com.justtrack.app.ui.components.BrandLogo?,
    icon: ImageVector,
    title: String,
    subtitle: String,
    urgent: Boolean,
    color: Color,
    onOpen: () -> Unit,
    modifier: Modifier,
    buttons: @Composable () -> Unit,
) {
    Surface(shape = RoundedCornerShape(18.dp), color = color, onClick = onOpen, modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (logo != null) com.justtrack.app.ui.components.BrandLogoImage(logo, 40.dp) else Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (urgent) LocalTrackerColors.current.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(start = 52.dp)) { buttons() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun RefundEditorSheet(
    initial: RefundEntity?,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (RefundEntity) -> Unit,
    onDelete: (RefundEntity) -> Unit,
    onNotReceived: (RefundEntity) -> Unit,
) {
    var deleting by remember { mutableStateOf(false) }
    if (deleting && initial != null) com.justtrack.app.ui.sections.ConfirmDelete("Delete this refund?", "You won't be reminded about it any more. This can't be undone.", { deleting = false }) { onDelete(initial) }
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var amount by remember { mutableStateOf(initial?.let { MoneyFormat.formatPlainNumber(it.amountMinor) }.orEmpty()) }
    var expected by remember { mutableLongStateOf(initial?.expectedEpochDay ?: LocalDate.now().plusDays(7).toEpochDay()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var picking by remember { mutableStateOf(false) }
    val amountMinor = amount.trim().replace(",", "").toBigDecimalOrNull()
        ?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong() ?: 0L

    if (picking) {
        val state = rememberDatePickerState(LocalDate.ofEpochDay(expected).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { expected = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .sheetScroll()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Text(
                if (initial == null) "Waiting for a refund" else "Edit refund",
                style = MaterialTheme.typography.titleLarge,
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("What for") },
                placeholder = { Text("Shoes from Myntra") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Amount (${MoneyFormat.symbolFor(initial?.currency ?: currency).trim()})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Expected by", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val today = LocalDate.now().toEpochDay()
                listOf(5L, 7L, 14L).forEach { days ->
                    FilterChip(selected = expected == today + days, onClick = { expected = today + days }, label = { Text("$days days") })
                }
                OutlinedButton(
                    onClick = { picking = true },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(LocalDate.ofEpochDay(expected).format(DateTimeFormatter.ofPattern("d MMM yyyy")))
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Order number or note (optional)") },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                enabled = title.isNotBlank() && amountMinor > 0L,
                onClick = {
                    onSave(
                        (initial ?: RefundEntity(title = "", amountMinor = 0L, currency = currency, expectedEpochDay = expected)).copy(
                            title = title.trim(), amountMinor = amountMinor, expectedEpochDay = expected, notes = notes.trim(),
                        ),
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) { Text("Save") }
            if (initial != null) {
                Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    if (initial.receivedEpochDay != null) {
                        TextButton(onClick = { onNotReceived(initial) }) { Text("Still waiting for it") }
                    }
                    TextButton(onClick = { deleting = true }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete")
                    }
                }
            }
        }
    }
}
