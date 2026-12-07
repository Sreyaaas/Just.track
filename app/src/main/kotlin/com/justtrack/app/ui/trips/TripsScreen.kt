package com.justtrack.app.ui.trips

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Luggage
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    onAddTripExpense: (String) -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val privacyBlur = LocalPrivacyBlur.current
    var editingTrip by remember { mutableStateOf<TripEntity?>(null) }
    var showTripEditor by remember { mutableStateOf(false) }
    var bulkTagTargetTrip by remember { mutableStateOf<TripSummary?>(null) }

    val activeTripSummary = remember(trips, activeTripTag) {
        activeTripTag?.let { tag -> trips.firstOrNull { it.tripName.equals(tag, ignoreCase = true) } }
    }
    val lifetimeTripSpend = remember(trips) { trips.sumOf { it.yourNetSpentMinor } }
    val totalOwedAcrossTrips = remember(trips) { trips.sumOf { it.totalOwedToYouMinor } }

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
                            text = "Track trips, category spend & split settlements",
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
                actions = {
                    TextButton(
                        onClick = {
                            editingTrip = null
                            showTripEditor = true
                        },
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Trip")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (activeTripTag != null) {
                        onAddTripExpense(activeTripTag)
                    } else {
                        editingTrip = null
                        showTripEditor = true
                    }
                },
            ) {
                Icon(Icons.Rounded.Add, contentDescription = if (activeTripTag != null) "Log Trip Expense" else "Add Trip")
            }
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 92.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Active Trip / Quick Launch Hero
            item {
                if (activeTripTag != null) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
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
                                        text = "LIVE TRIP MODE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = activeTripTag,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (activeTripSummary != null) {
                                    Text(
                                        text = MoneyFormat.formatCompact(activeTripSummary.yourNetSpentMinor, currency, masked = privacyBlur),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Button(
                                    onClick = { onAddTripExpense(activeTripTag) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Log Spend", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onOpenTrip(activeTripTag, null, 0) },
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("Open", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onSetActiveTrip(null) },
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("End", maxLines = 1)
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            ) {
                                Icon(
                                    Icons.Rounded.Luggage,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Ready for a new trip?",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = "Create a trip to auto-tag expenses & split with friends",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    editingTrip = null
                                    showTripEditor = true
                                },
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Create", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Lifetime Summary Strip
            if (trips.isNotEmpty()) {
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Text("Trips", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${trips.size}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.weight(1.4f),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Text("Your Total Share", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = MoneyFormat.formatCompact(lifetimeTripSpend, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = trackerColors.expense,
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (totalOwedAcrossTrips > 0L) trackerColors.incomeContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.weight(1.2f),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Text(
                                    text = "To Collect",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (totalOwedAcrossTrips > 0L) trackerColors.onIncomeContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = MoneyFormat.formatCompact(totalOwedAcrossTrips, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (totalOwedAcrossTrips > 0L) trackerColors.income else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            if (trips.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(28.dp),
                        ) {
                            Icon(
                                Icons.Rounded.FlightTakeoff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = "No trips recorded yet",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "Create a live or past trip to turn every getaway into a clean memory card with category breakdowns and effortless split settlements.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = {
                                    editingTrip = null
                                    showTripEditor = true
                                },
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Your First Trip")
                            }
                        }
                    }
                }
            } else {
                items(trips, key = { it.tripName }) { trip ->
                    MemorableTripCard(
                        trip = trip,
                        isActive = trip.tripName.equals(activeTripTag, ignoreCase = true),
                        currency = currency,
                        privacyBlur = privacyBlur,
                        onOpenOverview = { onOpenTrip(trip.tripName, null, 0) },
                        onOpenMembers = { onOpenTrip(trip.tripName, null, 2) },
                        onLogExpense = { onAddTripExpense(trip.tripName) },
                        onTagPast = { bulkTagTargetTrip = trip },
                        onToggleActive = {
                            onSetActiveTrip(if (trip.tripName.equals(activeTripTag, ignoreCase = true)) null else trip.tripName)
                        },
                        onEdit = {
                            editingTrip = trip.tripEntity
                            showTripEditor = true
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MemorableTripCard(
    trip: TripSummary,
    isActive: Boolean,
    currency: String,
    privacyBlur: Boolean,
    onOpenOverview: () -> Unit,
    onOpenMembers: () -> Unit,
    onLogExpense: () -> Unit,
    onTagPast: () -> Unit,
    onToggleActive: () -> Unit,
    onEdit: () -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val tripAccents = remember {
        listOf(
            Color(0xFF2979FF),
            Color(0xFF00897B),
            Color(0xFFE65100),
            Color(0xFF7B1FA2),
            Color(0xFF2E7D32),
            Color(0xFFC2185B),
        )
    }
    val accent = tripAccents[kotlin.math.abs(trip.tripName.lowercase().hashCode()) % tripAccents.size]
    val today = remember { LocalDate.now() }
    val fmt = remember { DateTimeFormatter.ofPattern("dd MMM yy") }
    val daySpan = if (trip.startDate != null && trip.endDate != null) {
        (trip.endDate.toEpochDay() - trip.startDate.toEpochDay() + 1L).coerceAtLeast(1L)
    } else null
    val statusLabel: String? = when {
        isActive -> "LIVE"
        trip.startDate != null && trip.startDate.isAfter(today) -> "UPCOMING"
        trip.endDate != null && !trip.endDate.isBefore(today) -> "ONGOING"
        else -> null
    }
    val dateLine = buildString {
        when {
            trip.startDate != null && trip.endDate != null -> {
                append("${trip.startDate.format(fmt)} – ${trip.endDate.format(fmt)}")
                if (daySpan != null) append(" • ${daySpan}d")
            }
            trip.startDate != null -> append("From ${trip.startDate.format(fmt)}")
            else -> append("${trip.entryCount} ${if (trip.entryCount == 1) "entry" else "entries"}")
        }
    }

    val unsettledOwedToYou = trip.totalOwedToYouMinor
    val unsettledYouOwe = trip.memberBalances.filter { it.netOwedToYouMinor < 0L }.sumOf { -it.netOwedToYouMinor }
    val hasUnsettled = unsettledOwedToYou > 0L || unsettledYouOwe > 0L

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = if (isActive) 3.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isActive) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                else Modifier,
            )
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onOpenOverview),
    ) {
        Column {
            // Postcard Accent Header Band
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.22f),
                                accent.copy(alpha = 0.08f),
                            ),
                        ),
                    )
                    .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.2f)),
                    ) {
                        Icon(
                            Icons.Rounded.FlightTakeoff,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = trip.tripName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (statusLabel != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isActive) MaterialTheme.colorScheme.primary else accent.copy(alpha = 0.2f),
                                ) {
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.5.sp,
                                        ),
                                        color = if (isActive) MaterialTheme.colorScheme.onPrimary else accent,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = dateLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Edit ${trip.tripName}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Boarding-Pass Dashed Divider
            val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .padding(horizontal = 16.dp),
            ) {
                drawLine(
                    color = dividerColor,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                // 3-Metric Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1.2f)) {
                        Text(
                            text = "Your Share",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = MoneyFormat.format(trip.yourNetSpentMinor, currency, masked = privacyBlur),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = trackerColors.expense,
                            maxLines = 1,
                        )
                        if (trip.totalSettledBackMinor > 0L) {
                            Text(
                                text = "Settled ${MoneyFormat.formatCompact(trip.totalSettledBackMinor, currency, masked = privacyBlur)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = trackerColors.income,
                                maxLines = 1,
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1.1f)) {
                        Text(
                            text = if (unsettledYouOwe > 0L && unsettledOwedToYou == 0L) "You Owe" else "Owed Back",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        when {
                            unsettledOwedToYou > 0L -> {
                                Text(
                                    text = MoneyFormat.formatCompact(unsettledOwedToYou, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = trackerColors.income,
                                    maxLines = 1,
                                )
                            }
                            unsettledYouOwe > 0L -> {
                                Text(
                                    text = MoneyFormat.formatCompact(unsettledYouOwe, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = trackerColors.expense,
                                    maxLines = 1,
                                )
                            }
                            trip.members.isNotEmpty() -> {
                                Text(
                                    text = "Settled",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            else -> {
                                Text(
                                    text = "Solo",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.weight(0.9f),
                    ) {
                        Text(
                            text = "Daily Avg",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${MoneyFormat.formatCompact(trip.dailyAverageMinor, currency, masked = privacyBlur)}/d",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                        )
                    }
                }

                // Category Proportion Bar + Top 3 Pills
                if (trip.categories.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        ) {
                            trip.categories.take(5).forEach { cat ->
                                val w = cat.percentage.coerceAtLeast(0.04f)
                                Box(
                                    modifier = Modifier
                                        .weight(w)
                                        .height(7.dp)
                                        .background(Color(cat.colorHex)),
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            trip.categories.take(3).forEach { cat ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(cat.colorHex).copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = "${cat.categoryName} ${(cat.percentage * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = Color(cat.colorHex),
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Budget Bar (if set)
                val budget = trip.budgetMinor
                if (budget != null && budget > 0L) {
                    val ratio = (trip.yourNetSpentMinor.toFloat() / budget.toFloat()).coerceIn(0f, 1f)
                    val pct = ((trip.yourNetSpentMinor.toFloat() / budget.toFloat()) * 100f).roundToInt()
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Budget ${MoneyFormat.formatCompact(budget, currency, masked = privacyBlur)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (pct > 100) trackerColors.expense else MaterialTheme.colorScheme.primary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { ratio },
                            color = if (pct > 100) trackerColors.expense else accent,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp)),
                        )
                    }
                }

                // Crew Avatars & Top Highlight
                if (trip.members.isNotEmpty() || trip.biggestExpense != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (trip.members.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                trip.members.take(4).forEachIndexed { idx, name ->
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .offset(x = (-6 * idx).dp)
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.22f))
                                            .border(1.5.dp, MaterialTheme.colorScheme.surfaceContainerLow, CircleShape),
                                    ) {
                                        Text(
                                            text = name.firstOrNull()?.uppercase() ?: "?",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = accent,
                                        )
                                    }
                                }
                                Text(
                                    text = "${trip.members.size} ${if (trip.members.size == 1) "friend" else "friends"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 2.dp),
                                )
                            }
                        }
                        trip.biggestExpense?.let { big ->
                            Text(
                                text = "Top: ${big.description.ifBlank { big.categoryName ?: "Spend" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // One-Tap Card CTAs
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = onLogExpense,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Log", maxLines = 1)
                    }

                    if (hasUnsettled) {
                        OutlinedButton(
                            onClick = onOpenMembers,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1.1f),
                        ) {
                            Icon(Icons.Rounded.Handshake, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Settle", maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onTagPast,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1.1f),
                        ) {
                            Icon(Icons.Rounded.LocalOffer, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Tag Past", maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = onToggleActive,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(if (isActive) "End" else "Activate", maxLines = 1, softWrap = false)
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
                    placeholder = { Text("e.g., Rahul, Priya, Ananya") },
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
