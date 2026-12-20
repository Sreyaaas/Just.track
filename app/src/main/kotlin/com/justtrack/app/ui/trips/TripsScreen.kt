package com.justtrack.app.ui.trips

import android.nfc.NfcAdapter
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.foundation.layout.sizeIn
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
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.FilledTonalButton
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
import com.justtrack.app.domain.TripSummary
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.Instant
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinDayOfWeek
import kotlinx.datetime.toKotlinLocalDate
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
    onImportTripFile: (android.net.Uri) -> Unit = {},
    onReceiveTripJson: (String) -> Boolean = { false },
) {
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(onImportTripFile) }
    val context = LocalContext.current
    val hasNfc = remember(context) { runCatching { NfcAdapter.getDefaultAdapter(context) != null }.getOrDefault(false) }
    var showTapReceiveSheet by remember { mutableStateOf(false) }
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

    if (showTapReceiveSheet) {
        TripTapSyncSheet(
            tripName = null,
            initialSenderName = "",
            onBuildShare = { _, _, _ -> },
            onReceivedJson = onReceiveTripJson,
            onDismiss = { showTapReceiveSheet = false },
        )
    }

    var showTripsMenu by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trips") },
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
                        Text("New trip")
                    }
                    Box {
                        IconButton(onClick = { showTripsMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = showTripsMenu, onDismissRequest = { showTripsMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Open a trip file") },
                                leadingIcon = { Icon(Icons.Rounded.FileOpen, contentDescription = null) },
                                onClick = {
                                    showTripsMenu = false
                                    importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
                                },
                            )
                            if (hasNfc) {
                                DropdownMenuItem(
                                    text = { Text("Receive by tap") },
                                    leadingIcon = { Icon(Icons.Rounded.Contactless, contentDescription = null) },
                                    onClick = {
                                        showTripsMenu = false
                                        showTapReceiveSheet = true
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (activeTripTag != null) {
                ExtendedFloatingActionButton(
                    onClick = { onAddTripExpense(activeTripTag) },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = "Log spend") },
                    text = { Text("Log spend") },
                )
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
            item(key = "hero") {
                if (activeTripTag != null) {
                    ActiveTripHero(
                        tripName = activeTripTag,
                        summary = activeTripSummary,
                        currency = currency,
                        privacyBlur = privacyBlur,
                        onLog = { onAddTripExpense(activeTripTag) },
                        onOpen = { onOpenTrip(activeTripTag, null, 0) },
                        onEnd = { onSetActiveTrip(null) },
                    )
                } else if (trips.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        onClick = {
                            editingTrip = null
                            showTripEditor = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Icon(Icons.Rounded.Luggage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Going somewhere? Start a trip and new expenses get tagged to it.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            if (trips.isNotEmpty()) {
                item(key = "summary") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        @Composable
                        fun tile(value: String, label: String, tint: Color, modifier: Modifier) = Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = tint, maxLines = 1)
                                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                        tile("${trips.size}", if (trips.size == 1) "trip" else "trips", MaterialTheme.colorScheme.onSurface, Modifier.weight(0.7f))
                        tile(MoneyFormat.formatCompact(lifetimeTripSpend, currency, masked = privacyBlur), "your share, all trips", MaterialTheme.colorScheme.onSurface, Modifier.weight(1.2f))
                        if (totalOwedAcrossTrips > 0L) tile(MoneyFormat.formatCompact(totalOwedAcrossTrips, currency, masked = privacyBlur), "to collect", LocalTrackerColors.current.income, Modifier.weight(1f))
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
                                text = "No trips yet",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "Create a trip to group its expenses, see spend per day and split costs with the people you travel with. You can also add a past trip and tag old expenses to it.",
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
                                Text("Create a trip")
                            }
                        }
                    }
                }
            } else {
                val todayDay = LocalDate.now()
                val upcoming = trips.filter { t -> t.startDate?.toJavaLocalDate()?.isAfter(todayDay) == true }
                val rest = trips - upcoming.toSet()
                val groups = buildList {
                    if (upcoming.isNotEmpty()) add("Coming up" to upcoming.sortedBy { it.startDate?.toJavaLocalDate() })
                    rest.groupBy { it.startDate?.toJavaLocalDate()?.year }
                        .toSortedMap(compareByDescending { it ?: Int.MIN_VALUE })
                        .forEach { (year, list) -> add((if (year == null) "Undated" else if (year == todayDay.year) "This year" else "$year") to list) }
                }
                groups.forEach { (heading, list) ->
                item(key = "h-$heading") {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, top = 6.dp)) {
                        Text(heading, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Spacer(Modifier.width(8.dp))
                        Text("${list.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(list, key = { it.tripName }) { trip ->
                    TripCard(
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
}

/** Month over day, like a calendar page, for the trip's start. */
@Composable
private fun TripDateTile(date: LocalDate?, highlighted: Boolean) {
    val container = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
    val content = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(container)
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        if (date == null) {
            Icon(Icons.Rounded.FlightTakeoff, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        } else {
            Text(
                text = date.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault()).uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = content.copy(alpha = 0.8f),
            )
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = content,
            )
        }
    }
}

/** Overlapping initials of the people on the trip. */
@Composable
private fun MemberStack(members: List<String>) {
    if (members.isEmpty()) return
    val shown = members.take(4)
    Row(horizontalArrangement = Arrangement.spacedBy((-8).dp), verticalAlignment = Alignment.CenterVertically) {
        shown.forEach { name ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(Color.hsl((name.trim().lowercase().hashCode().mod(360)).toFloat(), 0.5f, 0.5f)),
            ) {
                Text(
                    text = name.trim().take(1).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
            }
        }
        if (members.size > shown.size) {
            Text(
                text = "  +${members.size - shown.size}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
        }
    }
}

@Composable
private fun TripCard(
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
    val context = LocalContext.current
    val hasNfc = remember(context) { runCatching { NfcAdapter.getDefaultAdapter(context) != null }.getOrDefault(false) }
    var showTapReceiveSheet by remember { mutableStateOf(false) }
    val trackerColors = LocalTrackerColors.current
    val today = remember { LocalDate.now() }
    val fmt = remember { DateTimeFormatter.ofPattern("dd MMM") }
    val tripStart = trip.startDate?.toJavaLocalDate()
    val tripEnd = trip.endDate?.toJavaLocalDate()
    val daySpan = if (tripStart != null && tripEnd != null) {
        (tripEnd.toEpochDay() - tripStart.toEpochDay() + 1L).coerceAtLeast(1L)
    } else null
    val statusLabel: String? = when {
        tripStart != null && tripStart.isAfter(today) -> {
            val days = tripStart.toEpochDay() - today.toEpochDay()
            if (days == 1L) "Tomorrow" else "In $days days"
        }
        tripStart != null && tripEnd != null && !tripEnd.isBefore(today) ->
            "Day ${today.toEpochDay() - tripStart.toEpochDay() + 1} of $daySpan"
        isActive -> "Active"
        else -> null
    }
    val dateLine = buildString {
        when {
            tripStart != null && tripEnd != null -> {
                append("${tripStart.format(fmt)} – ${tripEnd.format(fmt)}")
                if (daySpan != null) append(" · ${daySpan} days")
            }
            tripStart != null -> append("From ${tripStart.format(fmt)}")
            else -> append("${trip.entryCount} ${if (trip.entryCount == 1) "entry" else "entries"}")
        }
    }

    val unsettledOwedToYou = trip.totalOwedToYouMinor
    val unsettledYouOwe = (-trip.group.you.netMinor).coerceAtLeast(0L)
    val hasUnsettled = unsettledOwedToYou > 0L || unsettledYouOwe > 0L

    // A postcard: a cover in the trip's own colours with its name and dates, and the money underneath.
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isActive) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp)) else Modifier)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onOpenOverview),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(112.dp).background(tripCover(trip.tripName))) {
                // A faint compass of rings, so each cover has some texture without a photo.
                androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                    val c = androidx.compose.ui.geometry.Offset(size.width * 0.86f, size.height * 0.1f)
                    for (r in 1..4) drawCircle(Color.White.copy(alpha = 0.10f), radius = r * 34.dp.toPx(), center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                }
                if (statusLabel != null) {
                    Text(
                        statusLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.align(Alignment.TopStart).padding(12.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.28f)).padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Box(Modifier.align(Alignment.TopEnd).padding(12.dp)) { MemberStack(trip.members) }
                Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
                    Text(trip.tripName, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(dateLine, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.88f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Text(
                        text = "Your share",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = MoneyFormat.format(trip.yourNetSpentMinor, currency, masked = privacyBlur),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                }
                val balance = when {
                    unsettledOwedToYou > 0L -> "${MoneyFormat.formatCompact(unsettledOwedToYou, currency, masked = privacyBlur)} to collect" to trackerColors.income
                    unsettledYouOwe > 0L -> "You owe ${MoneyFormat.formatCompact(unsettledYouOwe, currency, masked = privacyBlur)}" to trackerColors.expense
                    trip.members.isNotEmpty() -> "All settled" to MaterialTheme.colorScheme.onSurfaceVariant
                    else -> null
                }
                if (balance != null) {
                    Text(
                        text = balance.first,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = balance.second,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .then(if (hasUnsettled) Modifier.clickable(onClick = onOpenMembers) else Modifier)
                            .padding(4.dp),
                    )
                }
            }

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
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (pct > 100) trackerColors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { ratio },
                        color = if (pct > 100) trackerColors.expense else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                    )
                }
            }

            trip.tripEntity.savingsPlan(today)?.let { plan ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = buildString {
                            append("Saved ${MoneyFormat.formatCompact(plan.savedMinor, currency, masked = privacyBlur)}")
                            append(" of ${MoneyFormat.formatCompact(plan.goalMinor, currency, masked = privacyBlur)}")
                            plan.perDayMinor?.let { append(" · ${MoneyFormat.formatCompact(it, currency, masked = privacyBlur)}/day to go") }
                            if (plan.reached) append(" · goal reached")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (plan.reached) trackerColors.income else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LinearProgressIndicator(
                        progress = { plan.progress },
                        color = trackerColors.income,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                FilledTonalButton(
                    onClick = onLogExpense,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Log expense", maxLines = 1)
                }
                TextButton(
                    onClick = onToggleActive,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(if (isActive) "End trip" else "Activate", maxLines = 1, softWrap = false)
                }
            }
        }
        }
    }
}

/** Two colours from the trip's name: the same trip always gets the same cover. */
internal fun tripCover(name: String): androidx.compose.ui.graphics.Brush {
    val hue = (name.trim().lowercase().hashCode().mod(360)).toFloat()
    return androidx.compose.ui.graphics.Brush.linearGradient(
        listOf(Color.hsl(hue, 0.55f, 0.42f), Color.hsl((hue + 40f) % 360f, 0.6f, 0.30f)),
    )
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
    val context = LocalContext.current
    val hasNfc = remember(context) { runCatching { NfcAdapter.getDefaultAdapter(context) != null }.getOrDefault(false) }
    var showTapReceiveSheet by remember { mutableStateOf(false) }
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
        // With a date range set, transactions inside it are listed first.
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
                            com.justtrack.app.ui.components.ViaBadge(tx.via)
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


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveTripHero(
    tripName: String,
    summary: TripSummary?,
    currency: String,
    privacyBlur: Boolean,
    onLog: () -> Unit,
    onOpen: () -> Unit,
    onEnd: () -> Unit,
) {
    val context = LocalContext.current
    val hasNfc = remember(context) { runCatching { NfcAdapter.getDefaultAdapter(context) != null }.getOrDefault(false) }
    var showTapReceiveSheet by remember { mutableStateOf(false) }
    val trackerColors = LocalTrackerColors.current
    val today = remember { LocalDate.now() }
    val fmt = remember { DateTimeFormatter.ofPattern("d MMM") }
    val onContainer = MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "On a trip",
                        style = MaterialTheme.typography.labelMedium,
                        color = onContainer.copy(alpha = 0.75f),
                    )
                    Text(
                        text = tripName,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = onContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val start = summary?.startDate?.toJavaLocalDate()
                    if (start != null) {
                        val dayNumber = (today.toEpochDay() - start.toEpochDay() + 1L)
                        val end = summary.endDate?.toJavaLocalDate()
                        Text(
                            text = buildString {
                                append(start.format(fmt))
                                if (end != null) append(" – ${end.format(fmt)}")
                                if (dayNumber >= 1L && (end == null || !today.isAfter(end))) append(" · day $dayNumber")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = onContainer.copy(alpha = 0.75f),
                        )
                    }
                }
                if (summary != null && summary.members.isNotEmpty()) {
                    MemberAvatars(names = summary.members)
                }
            }

            if (summary != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column {
                        Text("Your share", style = MaterialTheme.typography.labelSmall, color = onContainer.copy(alpha = 0.75f))
                        Text(
                            text = MoneyFormat.format(summary.yourNetSpentMinor, currency, masked = privacyBlur),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = onContainer,
                        )
                    }
                    if (summary.dailyAverageMinor > 0L) {
                        Column {
                            Text("Per day", style = MaterialTheme.typography.labelSmall, color = onContainer.copy(alpha = 0.75f))
                            Text(
                                text = MoneyFormat.formatCompact(summary.dailyAverageMinor, currency, masked = privacyBlur),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = onContainer,
                            )
                        }
                    }
                    if (summary.totalOwedToYouMinor > 0L) {
                        Column {
                            Text("To collect", style = MaterialTheme.typography.labelSmall, color = onContainer.copy(alpha = 0.75f))
                            Text(
                                text = MoneyFormat.formatCompact(summary.totalOwedToYouMinor, currency, masked = privacyBlur),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = trackerColors.income,
                            )
                        }
                    }
                }
                if (summary.dailySpendBars.size >= 2) {
                    DailySpendSparkBars(
                        bars = summary.dailySpendBars.map { it.second },
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onLog, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Log spend", maxLines = 1)
                }
                OutlinedButton(onClick = onEnd, shape = RoundedCornerShape(12.dp)) {
                    Text("End trip", maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun MemberAvatars(names: List<String>, max: Int = 4) {
    val palette = listOf(
        Color(0xFF5C6BC0), Color(0xFF26A69A), Color(0xFFEF6C00), Color(0xFFAB47BC), Color(0xFF8D6E63), Color(0xFF42A5F5),
    )
    Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
        names.take(max).forEachIndexed { index, name ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(palette[(name.lowercase().hashCode() and 0x7fffffff) % palette.size]),
            ) {
                Text(
                    text = name.trim().take(1).uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
            }
            if (index == max - 1 && names.size > max) return@forEachIndexed
        }
        if (names.size > max) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Text("+${names.size - max}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
internal fun DailySpendSparkBars(
    bars: List<Long>,
    color: Color,
    modifier: Modifier = Modifier,
    highlightIndex: Int? = null,
    onBarClick: ((Int) -> Unit)? = null,
) {
    val max = (bars.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = modifier,
    ) {
        bars.forEachIndexed { index, value ->
            val fraction = (value.toFloat() / max).coerceIn(0.06f, 1f)
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(if (onBarClick != null) Modifier.clickable { onBarClick(index) } else Modifier),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fraction)
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(
                            if (highlightIndex == null || highlightIndex == index) color else color.copy(alpha = 0.35f),
                        ),
                )
            }
        }
    }
}
