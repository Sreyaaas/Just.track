package com.justtrack.app.ui.trips

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.math.RoundingMode
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.TripSummary
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripsScreen(
    trips: List<TripSummary>,
    allTransactions: List<TransactionDetailRow>,
    activeTripTag: String?,
    currency: String,
    onBack: () -> Unit,
    onOpenTrip: (tripName: String, initialCategory: String?, initialTab: Int) -> Unit,
    onSetActiveTrip: (String?) -> Unit,
    onSaveTrip: (TripEntity, previousName: String?, activateTripMode: Boolean) -> Unit,
    onDeleteTrip: (TripEntity) -> Unit,
    onAssignPastPayments: (List<Long>, String) -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val privacyBlur = LocalPrivacyBlur.current
    val expandedTrips = remember { mutableStateMapOf<String, Boolean>() }
    var editingTrip by remember { mutableStateOf<TripEntity?>(null) }
    var showTripEditor by remember { mutableStateOf(false) }
    var bulkTagTargetTrip by remember { mutableStateOf<TripSummary?>(null) }

    if (showTripEditor) {
        TripEditorDialog(
            initial = editingTrip,
            onDismiss = { showTripEditor = false },
            onSave = { entity, prevName, activate ->
                onSaveTrip(entity, prevName, activate)
                showTripEditor = false
            },
            onDelete = { entity ->
                onDeleteTrip(entity)
                showTripEditor = false
            },
        )
    }

    bulkTagTargetTrip?.let { targetTrip ->
        PastPaymentsPickerSheet(
            trip = targetTrip,
            allTransactions = allTransactions,
            currency = currency,
            onDismiss = { bulkTagTargetTrip = null },
            onAssign = { selectedIds ->
                onAssignPastPayments(selectedIds, targetTrip.tripName)
                expandedTrips[targetTrip.tripName] = true
                bulkTagTargetTrip = null
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Trips")
                        Text(
                            text = "Add current or past trips & track category spend",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingTrip = null
                    showTripEditor = true
                },
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Trip")
            }
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Active Trip Mode Banner
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (activeTripTag != null) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        ) {
                            Icon(
                                Icons.Rounded.FlightTakeoff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (activeTripTag != null) "Active: $activeTripTag" else "Trip Mode is Off",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = if (activeTripTag != null) {
                                    "New expenses auto-tag to this trip"
                                } else {
                                    "Tap + to add a live or past trip"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (activeTripTag != null) {
                            OutlinedButton(onClick = { onSetActiveTrip(null) }) {
                                Text("End")
                            }
                        } else {
                            Button(
                                onClick = {
                                    editingTrip = null
                                    showTripEditor = true
                                },
                            ) {
                                Text("New Trip")
                            }
                        }
                    }
                }
            }

            if (trips.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(28.dp),
                        ) {
                            Text(
                                text = "No trips yet.\nTap + to create a trip (live or past) and tag expenses to see where your money went.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(trips, key = { it.tripName }) { trip ->
                    val isExpanded = expandedTrips[trip.tripName] ?: (trip.tripName == activeTripTag)
                    val isActive = trip.tripName.equals(activeTripTag, ignoreCase = true)
                    val fmt = DateTimeFormatter.ofPattern("dd MMM yy")

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenTrip(trip.tripName, null, 0) }
                                    .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                ) {
                                    Icon(
                                        Icons.Rounded.FlightTakeoff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = trip.tripName,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (isActive) {
                                            Spacer(Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                            ) {
                                                Text(
                                                    text = "Active",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                    val dateText = when {
                                        trip.startDate != null && trip.endDate != null ->
                                            "${trip.startDate.format(fmt)} – ${trip.endDate.format(fmt)} • "
                                        trip.startDate != null -> "${trip.startDate.format(fmt)} • "
                                        else -> ""
                                    }
                                    Text(
                                        text = "$dateText${trip.entryCount} ${if (trip.entryCount == 1) "entry" else "entries"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = MoneyFormat.format(trip.totalSpentMinor, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = trackerColors.expense,
                                )
                                IconButton(
                                    onClick = {
                                        editingTrip = trip.tripEntity
                                        showTripEditor = true
                                    },
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "Edit trip",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                )
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Button(
                                            onClick = { bulkTagTargetTrip = trip },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Tag Past Payments", maxLines = 1)
                                        }
                                        if (!isActive) {
                                            OutlinedButton(
                                                onClick = { onSetActiveTrip(trip.tripName) },
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Text("Set Active", maxLines = 1)
                                            }
                                        }
                                    }

                                    if (trip.categories.isNotEmpty()) {
                                        Text(
                                            text = "Where your money went",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )

                                        trip.categories.forEach { cat ->
                                            val c = Color(cat.colorHex)
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { onOpenTrip(trip.tripName, cat.categoryName, 1) }
                                                    .padding(vertical = 3.dp, horizontal = 2.dp),
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    Icon(
                                                        CategoryIconCatalog.iconFor(cat.iconKey),
                                                        contentDescription = null,
                                                        tint = c,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        text = "${cat.categoryName} (${(cat.percentage * 100f).roundToInt()}%)",
                                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    Text(
                                                        text = MoneyFormat.format(cat.amountMinor, currency, masked = privacyBlur),
                                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                        color = trackerColors.expense,
                                                    )
                                                    Icon(
                                                        Icons.Rounded.ChevronRight,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                                LinearProgressIndicator(
                                                    progress = { cat.percentage.coerceIn(0f, 1f) },
                                                    color = c,
                                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(5.dp)
                                                        .clip(RoundedCornerShape(3.dp)),
                                                )
                                            }
                                        }

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                                        trip.transactions.forEach { tx ->
                                            val d = LocalDate.ofEpochDay(tx.dateEpochDay)
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { onEditTransaction(tx) }
                                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = tx.description.ifBlank { tx.categoryName ?: "Expense" },
                                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = "${d.format(DateTimeFormatter.ofPattern("dd MMM yy"))} • ${tx.categoryName ?: ""}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Text(
                                                    text = MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur),
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                    color = trackerColors.expense,
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = "No payments tagged yet. Tap 'Tag Past Payments' above or select '${trip.tripName}' in any expense.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TripEditorDialog(
    initial: TripEntity?,
    onDismiss: () -> Unit,
    onSave: (TripEntity, previousName: String?, activateTripMode: Boolean) -> Unit,
    onDelete: (TripEntity) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var membersText by remember { mutableStateOf(initial?.membersCsv ?: "") }
    var budgetText by remember {
        mutableStateOf(initial?.budgetMinor?.let { MoneyFormat.formatPlainNumber(it) } ?: "")
    }
    var startEpoch by remember { mutableStateOf(initial?.startDateEpochDay) }
    var endEpoch by remember { mutableStateOf(initial?.endDateEpochDay) }
    var activateNow by remember { mutableStateOf(false) }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }
    val fmt = DateTimeFormatter.ofPattern("dd MMM yyyy")

    if (pickingStart || pickingEnd) {
        val initialMillis = (if (pickingStart) startEpoch else endEpoch)
            ?.let { LocalDate.ofEpochDay(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
            ?: System.currentTimeMillis()
        val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = {
                pickingStart = false
                pickingEnd = false
            },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val day = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        if (pickingStart) startEpoch = day else endEpoch = day
                    }
                    pickingStart = false
                    pickingEnd = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pickingStart = false
                    pickingEnd = false
                }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = state)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (initial == null) "Add Trip" else "Edit Trip")
                if (initial != null && initial.id > 0L) {
                    IconButton(onClick = { onDelete(initial) }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete trip",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Trip Name") },
                    placeholder = { Text("e.g., Bangalore 2024, Goa Trip") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = membersText,
                    onValueChange = { membersText = it },
                    label = { Text("Trip Members (comma-separated)") },
                    placeholder = { Text("e.g., Sourav, Rahul, Ananya") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it },
                    label = { Text("Trip Budget (optional)") },
                    placeholder = { Text("e.g., 15000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = { pickingStart = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = startEpoch?.let { LocalDate.ofEpochDay(it).format(fmt) } ?: "Start Date",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(
                        onClick = { pickingEnd = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = endEpoch?.let { LocalDate.ofEpochDay(it).format(fmt) } ?: "End Date",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (initial == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activateNow = !activateNow },
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Activate Trip Mode now",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            )
                            Text(
                                text = "Leave off for past trips",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = activateNow, onCheckedChange = { activateNow = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    val cleanedMembers = membersText.split(",")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinctBy { it.lowercase() }
                        .joinToString(",")
                    val parsedBudget = budgetText.trim().takeIf { it.isNotEmpty() }?.let { raw ->
                        runCatching {
                            BigDecimal(raw).multiply(BigDecimal(100))
                                .setScale(0, RoundingMode.HALF_UP)
                                .longValueExact()
                        }.getOrNull()?.takeIf { it > 0L }
                    }
                    onSave(
                        (initial ?: TripEntity(name = name.trim())).copy(
                            name = name.trim(),
                            startDateEpochDay = startEpoch,
                            endDateEpochDay = endEpoch,
                            membersCsv = cleanedMembers,
                            budgetMinor = parsedBudget,
                        ),
                        initial?.name,
                        activateNow,
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PastPaymentsPickerSheet(
    trip: TripSummary,
    allTransactions: List<TransactionDetailRow>,
    currency: String,
    onDismiss: () -> Unit,
    onAssign: (List<Long>) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val privacyBlur = LocalPrivacyBlur.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var search by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateMapOf<Long, Boolean>() }

    val candidateExpenses = remember(allTransactions, trip, search) {
        val q = search.trim().lowercase()
        val expenses = allTransactions.filter { it.type == TransactionType.EXPENSE }
        val filtered = if (q.isEmpty()) {
            expenses
        } else {
            expenses.filter { tx ->
                tx.description.lowercase().contains(q) ||
                    (tx.categoryName?.lowercase()?.contains(q) == true) ||
                    MoneyFormat.formatPlainNumber(tx.amountMinor).contains(q)
            }
        }
        // If trip has a date range, float transactions within that range to the top!
        val startEpoch = trip.tripEntity.startDateEpochDay
        val endEpoch = trip.tripEntity.endDateEpochDay
        if (startEpoch != null && endEpoch != null && q.isEmpty()) {
            val inRange = filtered.filter { it.dateEpochDay in startEpoch..endEpoch }
            val outRange = filtered.filter { it.dateEpochDay !in startEpoch..endEpoch }
            (inRange + outRange).take(120)
        } else {
            filtered.take(120)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = "Tag Past Payments → ${trip.tripName}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(bottom = 8.dp),
            )
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search note, category, or amount...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
            ) {
                items(candidateExpenses, key = { it.id }) { tx ->
                    val checked = selectedIds[tx.id] == true
                    val d = LocalDate.ofEpochDay(tx.dateEpochDay)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (checked) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedIds[tx.id] = !checked },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { selectedIds[tx.id] = it },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.description.ifBlank { tx.categoryName ?: "Expense" },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val tagNote = if (!tx.tripTag.isNullOrBlank()) " • Trip: ${tx.tripTag}" else ""
                                Text(
                                    text = "${d.format(DateTimeFormatter.ofPattern("dd MMM yy"))} • ${tx.categoryName ?: ""}$tagNote",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            Text(
                                text = MoneyFormat.format(tx.amountMinor, currency, masked = privacyBlur),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = trackerColors.expense,
                            )
                        }
                    }
                }
            }
            val chosen = selectedIds.filterValues { it }.keys.toList()
            Button(
                enabled = chosen.isNotEmpty(),
                onClick = { onAssign(chosen) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .height(50.dp),
            ) {
                Text("Tag ${chosen.size} Selected")
            }
        }
    }
}
