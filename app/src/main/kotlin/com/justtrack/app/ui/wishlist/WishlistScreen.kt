package com.justtrack.app.ui.wishlist

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.data.local.WishlistStatus
import com.justtrack.app.domain.LifeHoursHelper
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.ParsedWishlistShare
import com.justtrack.app.domain.WishlistShareParser
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WishlistScreen(
    items: List<WishlistItemEntity>,
    pendingShared: ParsedWishlistShare?,
    currency: String,
    monthlyIncomeMinor: Long,
    monthlyWorkHours: Int,
    onBack: () -> Unit,
    onClearPendingShared: () -> Unit,
    onSaveItem: (WishlistItemEntity) -> Unit,
    onSkipItem: (WishlistItemEntity) -> Unit,
    onBuyAndLogItem: (WishlistItemEntity) -> Unit,
    onDeleteItem: (Long) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val privacyBlur = LocalPrivacyBlur.current
    val context = LocalContext.current

    var statusFilter by remember { mutableStateOf<WishlistStatus?>(WishlistStatus.WAITING) }
    var editingItem by remember { mutableStateOf<WishlistItemEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var prefillFromShare by remember { mutableStateOf<ParsedWishlistShare?>(null) }

    LaunchedEffect(pendingShared) {
        if (pendingShared != null) {
            editingItem = null
            prefillFromShare = pendingShared
            showEditor = true
            onClearPendingShared()
        }
    }

    val skippedTotal = remember(items) {
        items.filter { it.status == WishlistStatus.SKIPPED }.sumOf { it.priceMinor }
    }
    val waitingTotal = remember(items) {
        items.filter { it.status == WishlistStatus.WAITING }.sumOf { it.priceMinor }
    }
    val filtered = remember(items, statusFilter) {
        val base = if (statusFilter == null) items else items.filter { it.status == statusFilter }
        base.sortedWith(
            compareBy<WishlistItemEntity> {
                when (it.coolDownDays) {
                    1 -> 0
                    3 -> 2
                    else -> 1
                }
            }.thenByDescending { it.createdAtEpochDay }.thenByDescending { it.id },
        )
    }

    if (showEditor) {
        WishlistEditorDialog(
            initial = editingItem,
            sharedPrefill = prefillFromShare,
            currency = currency,
            monthlyIncomeMinor = monthlyIncomeMinor,
            monthlyWorkHours = monthlyWorkHours,
            onDismiss = {
                showEditor = false
                prefillFromShare = null
            },
            onSave = { item ->
                onSaveItem(item)
                showEditor = false
                prefillFromShare = null
            },
            onDelete = { id ->
                onDeleteItem(id)
                showEditor = false
                prefillFromShare = null
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Wishlist")
                        Text(
                            text = "${items.count { it.status == WishlistStatus.WAITING }} saved • ${MoneyFormat.formatCompact(waitingTotal, currency, masked = privacyBlur)} total",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                    editingItem = null
                    prefillFromShare = null
                    showEditor = true
                },
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Wishlist Item")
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
            // Trophy Summary Card
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = trackerColors.incomeContainer,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Saved by Skipping",
                                style = MaterialTheme.typography.labelSmall,
                                color = trackerColors.onIncomeContainer,
                            )
                            Text(
                                text = MoneyFormat.formatCompact(skippedTotal, currency, masked = privacyBlur),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = trackerColors.income,
                            )
                            val savedHours = LifeHoursHelper.formatWorkHours(skippedTotal, monthlyIncomeMinor, monthlyWorkHours)
                            if (savedHours != null) {
                                Text(
                                    text = savedHours,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = trackerColors.onIncomeContainer.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Thinking About",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = MoneyFormat.formatCompact(waitingTotal, currency, masked = privacyBlur),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${items.count { it.status == WishlistStatus.WAITING }} items",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Status Filter Chips
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    WishlistStatus.entries.forEach { st ->
                        val count = items.count { it.status == st }
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = if (statusFilter == st) null else st },
                            label = { Text("${st.label} ($count)") },
                        )
                    }
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("All (${items.size})") },
                    )
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(28.dp),
                        ) {
                            Icon(
                                Icons.Rounded.BookmarkAdded,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(38.dp),
                            )
                            Text(
                                text = "Tap + to add something you want to buy, or share a product link directly to just.track.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val daysWaiting = (LocalDate.now().toEpochDay() - item.createdAtEpochDay).coerceAtLeast(0L)
                    val workHours = LifeHoursHelper.formatWorkHours(item.priceMinor, monthlyIncomeMinor, monthlyWorkHours)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                editingItem = item
                                prefillFromShare = null
                                showEditor = true
                            },
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                ) {
                                    Icon(
                                        Icons.Rounded.ShoppingBag,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val storePart = item.storeName.takeIf { it.isNotBlank() }?.let { "$it • " } ?: ""
                                    val priorityLabel = when (item.coolDownDays) {
                                        1 -> "Must Have"
                                        3 -> "Later"
                                        else -> "Nice to Have"
                                    }
                                    val statusPart = when (item.status) {
                                        WishlistStatus.WAITING -> "$priorityLabel • ${daysWaiting}d ago"
                                        WishlistStatus.BOUGHT -> "Bought"
                                        WishlistStatus.SKIPPED -> "Skipped!"
                                    }
                                    Text(
                                        text = "$storePart$statusPart",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (item.notes.isNotBlank()) {
                                        Text(
                                            text = item.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = MoneyFormat.format(item.priceMinor, item.currency, masked = privacyBlur),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (item.status == WishlistStatus.SKIPPED) trackerColors.income else MaterialTheme.colorScheme.primary,
                                    )
                                    if (workHours != null) {
                                        Text(
                                            text = "≈ $workHours",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            if (item.status == WishlistStatus.WAITING || item.url.isNotBlank()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    if (item.url.isNotBlank()) {
                                        IconButton(
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, item.url.toUri()))
                                                }
                                            },
                                            modifier = Modifier.size(34.dp),
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.OpenInNew,
                                                contentDescription = "Open Link",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    if (item.status == WishlistStatus.WAITING) {
                                        OutlinedButton(
                                            onClick = { onSkipItem(item) },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Skipped!", maxLines = 1)
                                        }
                                        Button(
                                            onClick = { onBuyAndLogItem(item) },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Bought", maxLines = 1)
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
}

@Composable
private fun WishlistEditorDialog(
    initial: WishlistItemEntity?,
    sharedPrefill: ParsedWishlistShare?,
    currency: String,
    monthlyIncomeMinor: Long,
    monthlyWorkHours: Int,
    onDismiss: () -> Unit,
    onSave: (WishlistItemEntity) -> Unit,
    onDelete: (Long) -> Unit,
) {
    var pasteInput by remember { mutableStateOf("") }
    var title by remember { mutableStateOf(initial?.title ?: sharedPrefill?.title ?: "") }
    var storeName by remember { mutableStateOf(initial?.storeName ?: sharedPrefill?.storeName ?: "") }
    var url by remember { mutableStateOf(initial?.url ?: sharedPrefill?.url ?: "") }
    var priorityCode by remember {
        mutableStateOf(
            when (initial?.coolDownDays) {
                1, 2, 3 -> initial.coolDownDays
                else -> 2
            },
        )
    }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var priceText by remember {
        mutableStateOf(
            initial?.let { MoneyFormat.formatPlainNumber(it.priceMinor) }
                ?: sharedPrefill?.priceMinor?.let { MoneyFormat.formatPlainNumber(it) }
                ?: "",
        )
    }

    val parsedPriceMinor = priceText.trim().replace(",", "").toBigDecimalOrNull()
        ?.multiply(BigDecimal(100))
        ?.setScale(0, RoundingMode.HALF_UP)
        ?.toLong()
        ?: 0L
    val hoursPreview = LifeHoursHelper.formatWorkHours(parsedPriceMinor, monthlyIncomeMinor, monthlyWorkHours)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (initial == null) "Add to Wishlist" else "Edit Wishlist Item")
                if (initial != null) {
                    IconButton(onClick = { onDelete(initial.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = Color(0xFFE05252))
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (initial == null && sharedPrefill == null) {
                    OutlinedTextField(
                        value = pasteInput,
                        onValueChange = { raw ->
                            pasteInput = raw
                            val parsed = WishlistShareParser.parse(raw)
                            if (parsed.title.isNotBlank()) title = parsed.title
                            if (parsed.storeName.isNotBlank()) storeName = parsed.storeName
                            if (parsed.url.isNotBlank()) url = parsed.url
                            if (parsed.priceMinor != null) priceText = MoneyFormat.formatPlainNumber(parsed.priceMinor)
                        },
                        label = { Text("Paste Link / Share Text (optional)") },
                        placeholder = { Text("Paste product link or share text...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Product Name") },
                    placeholder = { Text("e.g., Headphones, Backpack") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = storeName,
                    onValueChange = { storeName = it },
                    label = { Text("Store (optional)") },
                    placeholder = { Text("e.g., Store or website") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Price (${MoneyFormat.symbolFor(currency)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    listOf(
                        1 to "Must Have",
                        2 to "Nice to Have",
                        3 to "Later",
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = priorityCode == code,
                            onClick = { priorityCode = code },
                            label = { Text(label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    placeholder = { Text("Why you want this or details") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (hoursPreview != null) {
                    Text(
                        text = "Time cost: ≈ $hoursPreview",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.trim().isNotEmpty() && parsedPriceMinor > 0L,
                onClick = {
                    onSave(
                        (initial ?: WishlistItemEntity(
                            title = title.trim(),
                            priceMinor = parsedPriceMinor,
                            currency = currency,
                            createdAtEpochDay = LocalDate.now().toEpochDay(),
                        )).copy(
                            title = title.trim(),
                            storeName = storeName.trim(),
                            url = url.trim(),
                            priceMinor = parsedPriceMinor,
                            currency = currency,
                            coolDownDays = priorityCode,
                            notes = notes.trim(),
                        ),
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
