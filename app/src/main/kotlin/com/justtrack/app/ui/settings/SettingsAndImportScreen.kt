package com.justtrack.app.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.justtrack.app.data.CsvImportSummary
import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.AppThemeStyle
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.BackdropIntensity
import com.justtrack.app.data.local.HomeBackdropStyle
import com.justtrack.app.data.local.MainLayoutStyle
import com.justtrack.app.ui.components.HomeBackdropPreviewTile
import com.justtrack.app.data.local.ThemeAppearanceMode
import com.justtrack.app.data.local.WidgetDisplayMetric
import com.justtrack.app.data.local.WidgetStyle
import com.justtrack.app.data.transfer.MigrationSource
import com.justtrack.app.data.transfer.MonefyCsvParseResult
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.PeriodFilter
import com.justtrack.app.ui.TrackerUiState
import com.justtrack.app.ui.theme.rememberJustTrackHaptics
import com.justtrack.app.ui.theme.themePreviewSwatches
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndImportScreen(
    uiState: TrackerUiState,
    onBack: () -> Unit,
    onSelectThemeStyle: (AppThemeStyle) -> Unit,
    onSelectAppearanceMode: (ThemeAppearanceMode) -> Unit,
    onToggleAnimations: (Boolean) -> Unit,
    onSelectChartRingSlots: (Int) -> Unit,
    onToggleShowRingPercentages: (Boolean) -> Unit,
    onToggleShowBottomStrip: (Boolean) -> Unit,
    onToggleSmartNote: (Boolean) -> Unit,
    onSelectDefaultPeriod: (PeriodFilter) -> Unit,
    onToggleDefaultLedgerByDay: (Boolean) -> Unit,
    onSelectCurrency: (String) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onSetMonthlyBudgetMinor: (Long) -> Unit,
    onSetMonthlyIncomeMinor: (Long) -> Unit,
    onSetMonthlyWorkHours: (Int) -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onSetReminderTime: (Int, Int) -> Unit,
    onAddReminderTime: (Int, Int) -> Unit = { h, m -> onSetReminderTime(h, m) },
    onRemoveReminderTime: (Int, Int) -> Unit = { _, _ -> },
    onToggleSubscriptionsRecurring: (Boolean) -> Unit = {},
    onToggleSubscriptionAlerts: (Boolean) -> Unit = {},
    onTestReminder: () -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onRunAutoBackupNow: () -> Unit,
    onSelectMainLayoutStyle: (MainLayoutStyle) -> Unit,
    onSelectHomeBackdrop: (HomeBackdropStyle) -> Unit = {},
    onSelectBackdropIntensity: (BackdropIntensity) -> Unit = {},
    onToggleBackdropMotion: (Boolean) -> Unit = {},
    onToggleExcludeOutliersAvg: (Boolean) -> Unit,
    onSelectWidgetPeriod: (PeriodFilter) -> Unit,
    onSelectWidgetStyle: (WidgetStyle) -> Unit,
    onSelectWidgetAccount: (Long?) -> Unit,
    onSelectWidgetMetric: (WidgetDisplayMetric) -> Unit,
    onToggleWidgetHideAmounts: (Boolean) -> Unit,
    onParseMonefyCsv: (String) -> MonefyCsvParseResult,
    onParseImportCsv: (MigrationSource, String) -> MonefyCsvParseResult = { _, raw -> onParseMonefyCsv(raw) },
    onCommitMonefyCsv: (MonefyCsvParseResult, Boolean, Boolean, (CsvImportSummary) -> Unit) -> Unit,
    onBuildJsonBackup: suspend () -> String,
    onBuildCsvExport: suspend () -> String,
    onRestoreJsonBackup: (String, (Result<Int>) -> Unit) -> Unit,
    onSaveCategory: (CategoryEntity) -> Unit,
    onReorderCategories: (List<CategoryEntity>) -> Unit,
    onToggleWidgetPin: (CategoryEntity) -> Unit,
    onToggleCategoryArchive: (CategoryEntity) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onOpenCategoryInsights: (CategoryEntity) -> Unit,
    onSaveAccount: (AccountEntity) -> Unit,
    onSetAccountBalance: (AccountBalanceRow, Long) -> Unit,
    onToggleMultiAccountTransfer: (Boolean) -> Unit = {},
    onDeleteAccount: (AccountBalanceRow) -> Unit = {},
    onOpenTransfer: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Customize", "Categories", "Widget", "Data")

    var selectedMigrationSource by remember { mutableStateOf(MigrationSource.MONEFY) }
    var pendingCsvPreview by remember { mutableStateOf<MonefyCsvParseResult?>(null) }
    var replaceExistingOnImport by remember { mutableStateOf(true) }
    var enableMultiAccountOnImport by remember { mutableStateOf(false) }
    var importSummaryDialog by remember { mutableStateOf<CsvImportSummary?>(null) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var showCategoryEditor by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<AccountBalanceRow?>(null) }
    var showAccountEditor by remember { mutableStateOf(false) }
    var categoryTab by remember { mutableStateOf(CategoryType.EXPENSE) }

    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()
            if (content.isNotBlank()) {
                val parsed = onParseImportCsv(selectedMigrationSource, content)
                enableMultiAccountOnImport = parsed.accountsFound.size > 1 || parsed.transfersCount > 0
                pendingCsvPreview = parsed
            }
        }
    }

    val jsonRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()
            if (content.isNotBlank()) {
                onRestoreJsonBackup(content) {}
            }
        }
    }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val payload = onBuildJsonBackup()
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write(payload)
                }
            }
        }
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val payload = onBuildCsvExport()
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write(payload)
                }
            }
        }
    }

    // CSV Import Preview Dialog
    pendingCsvPreview?.let { preview ->
        val dateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy")
        val hasMultiWallets = preview.accountsFound.size > 1 || preview.transfersCount > 0
        AlertDialog(
            onDismissRequest = { pendingCsvPreview = null },
            title = { Text("${preview.sourceName} CSV Ready") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = buildString {
                            append("${preview.rows.size} entries detected")
                            if (preview.transfersCount > 0) append(" (${preview.transfersCount} transfers)")
                            append(" • ${preview.skippedRows} skipped.")
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    if (preview.earliestDate != null && preview.latestDate != null) {
                        Text(
                            text = "Range: ${preview.earliestDate.format(dateFmt)} → ${preview.latestDate.format(dateFmt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "Wallets/Accounts: ${preview.accountsFound.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    val totalCats = preview.expenseCategoriesFound.size + preview.incomeCategoriesFound.size
                    Text(
                        text = "$totalCats categories matched/auto-created.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { replaceExistingOnImport = !replaceExistingOnImport }
                            .padding(top = 4.dp),
                    ) {
                        Checkbox(
                            checked = replaceExistingOnImport,
                            onCheckedChange = { replaceExistingOnImport = it },
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Replace existing transactions (clean restore)",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (hasMultiWallets) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { enableMultiAccountOnImport = !enableMultiAccountOnImport },
                        ) {
                            Checkbox(
                                checked = enableMultiAccountOnImport,
                                onCheckedChange = { enableMultiAccountOnImport = it },
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Enable Multiple Accounts & Transfers",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = preview.rows.isNotEmpty(),
                    onClick = {
                        val toImport = preview
                        val turnOnMulti = hasMultiWallets && enableMultiAccountOnImport
                        pendingCsvPreview = null
                        onCommitMonefyCsv(toImport, replaceExistingOnImport, turnOnMulti) { summary ->
                            importSummaryDialog = summary
                        }
                    },
                ) { Text("Import Now") }
            },
            dismissButton = {
                TextButton(onClick = { pendingCsvPreview = null }) { Text("Cancel") }
            },
        )
    }

    importSummaryDialog?.let { summary ->
        AlertDialog(
            onDismissRequest = { importSummaryDialog = null },
            title = { Text("Restore Complete") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Imported ${summary.importedCount} transactions cleanly.")
                    if (summary.createdAccounts.isNotEmpty()) {
                        Text(
                            "Created accounts: ${summary.createdAccounts.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (summary.createdCategories.isNotEmpty()) {
                        Text(
                            "Auto-created categories: ${summary.createdCategories.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    importSummaryDialog = null
                    onBack()
                }) { Text("View Dashboard") }
            },
        )
    }

    if (showCategoryEditor) {
        CategoryEditorDialog(
            initial = editingCategory,
            defaultType = categoryTab,
            onDismiss = { showCategoryEditor = false },
            onSave = { cat ->
                onSaveCategory(cat)
                showCategoryEditor = false
            },
            onTogglePin = { cat ->
                onToggleWidgetPin(cat)
                editingCategory = cat.copy(pinnedForWidget = !cat.pinnedForWidget)
            },
            onToggleArchive = { cat ->
                onToggleCategoryArchive(cat)
                showCategoryEditor = false
            },
            onDelete = { cat ->
                onDeleteCategory(cat)
                showCategoryEditor = false
            },
            onOpenInsights = { cat ->
                showCategoryEditor = false
                onOpenCategoryInsights(cat)
            },
        )
    }

    if (showAccountEditor) {
        AccountEditorDialog(
            initial = editingAccount,
            defaultCurrency = uiState.preferences.defaultCurrency,
            canDelete = editingAccount != null && uiState.accounts.size > 1,
            onDismiss = { showAccountEditor = false },
            onSaveNew = { acc ->
                onSaveAccount(acc)
                showAccountEditor = false
            },
            onSetTargetBalance = { row, targetMinor ->
                onSetAccountBalance(row, targetMinor)
                showAccountEditor = false
            },
            onRename = { acc ->
                onSaveAccount(acc)
                showAccountEditor = false
            },
            onDelete = { row ->
                onDeleteAccount(row)
                showAccountEditor = false
            },
        )
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Settings") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                )
                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 12.dp,
                ) {
                    tabs.forEachIndexed { idx, title ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(title, maxLines = 1, softWrap = false) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (selectedTab) {
                0 -> ThemesTabContent(
                    uiState = uiState,
                    onSelectAppearanceMode = onSelectAppearanceMode,
                    onSelectThemeStyle = onSelectThemeStyle,
                    onToggleAnimations = onToggleAnimations,
                    onSelectChartRingSlots = onSelectChartRingSlots,
                    onToggleShowRingPercentages = onToggleShowRingPercentages,
                    onToggleShowBottomStrip = onToggleShowBottomStrip,
                    onToggleSmartNote = onToggleSmartNote,
                    onSelectDefaultPeriod = onSelectDefaultPeriod,
                    onToggleDefaultLedgerByDay = onToggleDefaultLedgerByDay,
                    onSelectCurrency = onSelectCurrency,
                    onToggleHaptics = onToggleHaptics,
                    onToggleBiometricLock = onToggleBiometricLock,
                    onSetMonthlyBudgetMinor = onSetMonthlyBudgetMinor,
                    onSetMonthlyIncomeMinor = onSetMonthlyIncomeMinor,
                    onSetMonthlyWorkHours = onSetMonthlyWorkHours,
                    onToggleReminder = onToggleReminder,
                    onSetReminderTime = onSetReminderTime,
                    onAddReminderTime = onAddReminderTime,
                    onRemoveReminderTime = onRemoveReminderTime,
                    onToggleSubscriptionsRecurring = onToggleSubscriptionsRecurring,
                    onToggleSubscriptionAlerts = onToggleSubscriptionAlerts,
                    onTestReminder = onTestReminder,
                    onSelectMainLayoutStyle = onSelectMainLayoutStyle,
                    onSelectHomeBackdrop = onSelectHomeBackdrop,
                    onSelectBackdropIntensity = onSelectBackdropIntensity,
                    onToggleBackdropMotion = onToggleBackdropMotion,
                    onToggleExcludeOutliersAvg = onToggleExcludeOutliersAvg,
                    onToggleMultiAccountTransfer = onToggleMultiAccountTransfer,
                )
                1 -> CategoriesDragGridTab(
                    allCategories = uiState.allCategories,
                    categoryTab = categoryTab,
                    onChangeType = { categoryTab = it },
                    onReorder = onReorderCategories,
                    onCategoryClick = { cat ->
                        editingCategory = cat
                        showCategoryEditor = true
                    },
                    onAddCategory = {
                        editingCategory = null
                        showCategoryEditor = true
                    },
                )
                2 -> WidgetTabContent(
                    uiState = uiState,
                    onSelectWidgetPeriod = onSelectWidgetPeriod,
                    onSelectWidgetAccount = onSelectWidgetAccount,
                    onSelectWidgetMetric = onSelectWidgetMetric,
                    onToggleWidgetHideAmounts = onToggleWidgetHideAmounts,
                    onSelectWidgetStyle = onSelectWidgetStyle,
                )
                3 -> DataAndAccountsTab(
                    uiState = uiState,
                    onPickMigrationCsv = { source ->
                        selectedMigrationSource = source
                        csvPickerLauncher.launch(arrayOf("text/*", "*/*"))
                    },
                    onExportJson = {
                        val stamp = LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yy"))
                        jsonExportLauncher.launch("JustTrack.Backup.$stamp.json")
                    },
                    onExportCsv = {
                        val stamp = LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yy"))
                        csvExportLauncher.launch("JustTrack.Data.$stamp.csv")
                    },
                    onToggleAutoBackup = onToggleAutoBackup,
                    onRunAutoBackupNow = onRunAutoBackupNow,
                    onRestoreJson = { jsonRestoreLauncher.launch(arrayOf("application/json", "*/*")) },
                    onAddAccount = {
                        editingAccount = null
                        showAccountEditor = true
                    },
                    onEditAccount = { acc ->
                        editingAccount = acc
                        showAccountEditor = true
                    },
                    onResetAccountZero = { acc -> onSetAccountBalance(acc, 0L) },
                    onOpenTransfer = onOpenTransfer,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemesTabContent(
    uiState: TrackerUiState,
    onSelectAppearanceMode: (ThemeAppearanceMode) -> Unit,
    onSelectThemeStyle: (AppThemeStyle) -> Unit,
    onToggleAnimations: (Boolean) -> Unit,
    onSelectChartRingSlots: (Int) -> Unit,
    onToggleShowRingPercentages: (Boolean) -> Unit,
    onToggleShowBottomStrip: (Boolean) -> Unit,
    onToggleSmartNote: (Boolean) -> Unit,
    onSelectDefaultPeriod: (PeriodFilter) -> Unit,
    onToggleDefaultLedgerByDay: (Boolean) -> Unit,
    onSelectCurrency: (String) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onSetMonthlyBudgetMinor: (Long) -> Unit,
    onSetMonthlyIncomeMinor: (Long) -> Unit,
    onSetMonthlyWorkHours: (Int) -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onSetReminderTime: (Int, Int) -> Unit,
    onAddReminderTime: (Int, Int) -> Unit = { h, m -> onSetReminderTime(h, m) },
    onRemoveReminderTime: (Int, Int) -> Unit = { _, _ -> },
    onToggleSubscriptionsRecurring: (Boolean) -> Unit = {},
    onToggleSubscriptionAlerts: (Boolean) -> Unit = {},
    onTestReminder: () -> Unit,
    onSelectMainLayoutStyle: (MainLayoutStyle) -> Unit,
    onSelectHomeBackdrop: (HomeBackdropStyle) -> Unit = {},
    onSelectBackdropIntensity: (BackdropIntensity) -> Unit = {},
    onToggleBackdropMotion: (Boolean) -> Unit = {},
    onToggleExcludeOutliersAvg: (Boolean) -> Unit,
    onToggleMultiAccountTransfer: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val prefs = uiState.preferences
    var showReminderTimePicker by remember { mutableStateOf(false) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) onToggleReminder(true)
    }

    if (showReminderTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = prefs.reminderHour,
            initialMinute = prefs.reminderMinute,
            is24Hour = false,
        )
        AlertDialog(
            onDismissRequest = { showReminderTimePicker = false },
            title = { Text("Add Reminder Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAddReminderTime(timeState.hour, timeState.minute)
                        showReminderTimePicker = false
                    },
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showReminderTimePicker = false }) { Text("Cancel") }
            },
        )
    }
    var budgetDraft by remember(prefs.monthlyBudgetMinor) {
        mutableStateOf(
            if (prefs.monthlyBudgetMinor > 0L) MoneyFormat.formatPlainNumber(prefs.monthlyBudgetMinor) else "",
        )
    }
    var incomeDraft by remember(prefs.monthlyIncomeMinor) {
        mutableStateOf(
            if (prefs.monthlyIncomeMinor > 0L) MoneyFormat.formatPlainNumber(prefs.monthlyIncomeMinor) else "",
        )
    }
    var workHoursDraft by remember(prefs.monthlyWorkHours) {
        mutableStateOf(prefs.monthlyWorkHours.toString())
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // 1. Appearance & Theme Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Text(
                            text = "Appearance & Theme",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemeAppearanceMode.entries.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = prefs.appearanceMode == mode,
                                    onClick = { onSelectAppearanceMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, ThemeAppearanceMode.entries.size),
                                ) {
                                    Text(mode.label, maxLines = 1)
                                }
                            }
                        }
                        Text(
                            text = "Color Palette (${uiState.preferences.themeStyle.displayName})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            AppThemeStyle.entries.forEach { style ->
                                val selected = uiState.preferences.themeStyle == style
                                val swatches = themePreviewSwatches(style)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(
                                            width = if (selected) 1.8.dp else 0.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .clickable { onSelectThemeStyle(style) },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy((-5).dp)) {
                                            swatches.take(3).forEach { c ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(c)
                                                        .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                                                )
                                            }
                                        }
                                        Text(
                                            text = style.displayName,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                        if (selected) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Main Screen & Behavior Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Text(
                            text = "Main Screen & Behavior",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Interface Style",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            MainLayoutStyle.entries.forEach { layout ->
                                FilterChip(
                                    selected = prefs.mainLayoutStyle == layout,
                                    onClick = { onSelectMainLayoutStyle(layout) },
                                    label = { Text(layout.displayName, maxLines = 1) },
                                )
                            }
                        }

                        Text(
                            text = "Home Background",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = prefs.homeBackdropStyle.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            HomeBackdropStyle.entries.forEach { style ->
                                HomeBackdropPreviewTile(
                                    style = style,
                                    intensity = prefs.homeBackdropIntensity.factor,
                                    selected = prefs.homeBackdropStyle == style,
                                    onClick = { onSelectHomeBackdrop(style) },
                                )
                            }
                        }
                        if (prefs.homeBackdropStyle != HomeBackdropStyle.PLAIN) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BackdropIntensity.entries.forEach { level ->
                                    FilterChip(
                                        selected = prefs.homeBackdropIntensity == level,
                                        onClick = { onSelectBackdropIntensity(level) },
                                        label = { Text(level.label) },
                                    )
                                }
                            }
                            SettingSwitchRow(
                                title = "Animate Background",
                                subtitle = if (prefs.animationsEnabled) {
                                    "Slow ambient motion behind the chart"
                                } else {
                                    "Turn on Animations to enable motion"
                                },
                                checked = prefs.homeBackdropMotion,
                                onCheckedChange = onToggleBackdropMotion,
                            )
                        }

                        Text(
                            text = "Chart Ring Icons",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(6, 8, 10, 12).forEach { slots ->
                                FilterChip(
                                    selected = prefs.chartRingSlots == slots,
                                    onClick = { onSelectChartRingSlots(slots) },
                                    label = { Text("$slots") },
                                )
                            }
                        }

                        Text(
                            text = "Startup Period",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            PeriodFilter.entries.forEach { p ->
                                FilterChip(
                                    selected = prefs.defaultPeriod == p.name,
                                    onClick = { onSelectDefaultPeriod(p) },
                                    label = { Text(p.label) },
                                )
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                            modifier = Modifier.padding(vertical = 2.dp),
                        )

                        SettingSwitchRow(
                            title = "Show % on Chart Ring",
                            subtitle = "Display percentage labels under ring icons",
                            checked = prefs.showRingPercentages,
                            onCheckedChange = onToggleShowRingPercentages,
                        )
                        SettingSwitchRow(
                            title = "Bottom Category Strip",
                            subtitle = "Show scrollable category pills below chart",
                            checked = prefs.showBottomCategoryStrip,
                            onCheckedChange = onToggleShowBottomStrip,
                        )
                        SettingSwitchRow(
                            title = "Ledger Default: By Day",
                            subtitle = "Off = grouped by expandable categories",
                            checked = prefs.defaultLedgerByDay,
                            onCheckedChange = onToggleDefaultLedgerByDay,
                        )
                        SettingSwitchRow(
                            title = "Suggest Category From Note",
                            subtitle = "Auto-suggest category as you type a note",
                            checked = prefs.smartNoteAutoCategory,
                            onCheckedChange = onToggleSmartNote,
                        )
                        SettingSwitchRow(
                            title = "Enable Animations",
                            subtitle = "Turn off to skip transition animations",
                            checked = prefs.animationsEnabled,
                            onCheckedChange = onToggleAnimations,
                        )
                        val hapticsPreview = rememberJustTrackHaptics(enabledOverride = true)
                        SettingSwitchRow(
                            title = "UI Haptics",
                            subtitle = "Tactile feedback on keypad, buttons & drags",
                            checked = prefs.hapticsEnabled,
                            onCheckedChange = { enabled ->
                                onToggleHaptics(enabled)
                                if (enabled) hapticsPreview.confirm()
                            },
                        )
                        SettingSwitchRow(
                            title = "Multiple Accounts & Transfers",
                            subtitle = "Separate wallets, an account filter and transfers",
                            checked = prefs.multiAccountAndTransferEnabled,
                            onCheckedChange = onToggleMultiAccountTransfer,
                        )
                        SettingSwitchRow(
                            title = "Subscriptions & Recurring Bills",
                            subtitle = "Show Subscriptions & Bills in the menu",
                            checked = prefs.subscriptionsAndRecurringEnabled,
                            onCheckedChange = onToggleSubscriptionsRecurring,
                        )
                    }
                }

                // 3. Budgets, Currency & Hours of Life Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Text(
                            text = "Budgets, Currency & Life Hours",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Default Currency",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("INR", "USD", "EUR", "GBP").forEach { cur ->
                                FilterChip(
                                    selected = prefs.defaultCurrency.equals(cur, ignoreCase = true),
                                    onClick = { onSelectCurrency(cur) },
                                    label = { Text("$cur ${MoneyFormat.symbolFor(cur)}") },
                                )
                            }
                        }

                        Text(
                            text = "Monthly Pace Target (Safe to Spend Daily)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                value = budgetDraft,
                                onValueChange = { budgetDraft = it },
                                placeholder = { Text("e.g., 8000 (0 = Off)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    val minor = budgetDraft.trim().replace(",", "").toBigDecimalOrNull()
                                        ?.multiply(BigDecimal(100))
                                        ?.setScale(0, RoundingMode.HALF_UP)
                                        ?.toLong()
                                        ?: 0L
                                    onSetMonthlyBudgetMinor(minor)
                                },
                            ) { Text("Set") }
                        }

                        SettingSwitchRow(
                            title = "Exclude Rent / Outliers in Avg",
                            subtitle = "Keeps daily pace & avg realistic when paying rent",
                            checked = prefs.excludeOutliersFromDailyAvg,
                            onCheckedChange = onToggleExcludeOutliersAvg,
                        )

                        Text(
                            text = "Monthly Income (Hours of Life Converter)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                value = incomeDraft,
                                onValueChange = { incomeDraft = it },
                                placeholder = { Text("e.g., 50000 (0 = Off)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    val minor = incomeDraft.trim().replace(",", "").toBigDecimalOrNull()
                                        ?.multiply(BigDecimal(100))
                                        ?.setScale(0, RoundingMode.HALF_UP)
                                        ?.toLong()
                                        ?: 0L
                                    onSetMonthlyIncomeMinor(minor)
                                },
                            ) { Text("Set") }
                        }

                        Text(
                            text = "Monthly Work Hours (${prefs.monthlyWorkHours} hrs/mo)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                value = workHoursDraft,
                                onValueChange = { workHoursDraft = it.filter { ch -> ch.isDigit() } },
                                placeholder = { Text("e.g., 160") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    val hrs = workHoursDraft.toIntOrNull()?.coerceIn(1, 744) ?: 160
                                    onSetMonthlyWorkHours(hrs)
                                },
                            ) { Text("Set") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(120, 160, 180, 200).forEach { preset ->
                                FilterChip(
                                    selected = prefs.monthlyWorkHours == preset,
                                    onClick = {
                                        workHoursDraft = preset.toString()
                                        onSetMonthlyWorkHours(preset)
                                    },
                                    label = { Text("${preset}h") },
                                )
                            }
                        }
                    }
                }

                // 4. Reminders & Security Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Text(
                            text = "Reminders & Security",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        SettingSwitchRow(
                            title = "Fingerprint / Biometric Lock",
                            subtitle = "Require device unlock when opening just.track",
                            checked = prefs.biometricLockEnabled,
                            onCheckedChange = onToggleBiometricLock,
                        )
                        val reminderTimes = prefs.reminderTimes
                        val formatTimeLabel: (Int, Int) -> String = { h, m ->
                            val hour12 = if (h % 12 == 0) 12 else h % 12
                            val amPm = if (h < 12) "AM" else "PM"
                            String.format("%d:%02d %s", hour12, m, amPm)
                        }
                        SettingSwitchRow(
                            title = "Daily Tracking Reminders",
                            subtitle = if (prefs.reminderEnabled) {
                                "Active at ${reminderTimes.joinToString(", ") { (h, m) -> formatTimeLabel(h, m) }}"
                            } else {
                                "Set one or more daily nudges to log your spends"
                            },
                            checked = prefs.reminderEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) {
                                        onToggleReminder(true)
                                    } else {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    onToggleReminder(enabled)
                                }
                            },
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            reminderTimes.forEach { (h, m) ->
                                InputChip(
                                    selected = true,
                                    onClick = {
                                        if (reminderTimes.size > 1) {
                                            onRemoveReminderTime(h, m)
                                        }
                                    },
                                    label = { Text(formatTimeLabel(h, m), maxLines = 1) },
                                    trailingIcon = if (reminderTimes.size > 1) {
                                        { Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp)) }
                                    } else null,
                                )
                            }
                            AssistChip(
                                onClick = { showReminderTimePicker = true },
                                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text("Add Time") },
                            )
                        }
                        if (prefs.subscriptionsAndRecurringEnabled) {
                            SettingSwitchRow(
                                title = "Subscription & Bill Renewal Alerts",
                                subtitle = "Notify when Netflix, Rent, or bills are due soon",
                                checked = prefs.subscriptionRenewalAlertsEnabled,
                                onCheckedChange = onToggleSubscriptionAlerts,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedButton(
                                onClick = { showReminderTimePicker = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Add Reminder Time", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) {
                                            onTestReminder()
                                        } else {
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    } else {
                                        onTestReminder()
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Test", maxLines = 1)
                            }
                        }
                    }
                }

                // 5. App & Updates Card
                val versionLabel = remember(context) {
                    runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "1.0"
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Text(
                            text = "App & Updates",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Installed version: v$versionLabel • works offline, no internet permission",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = {
                                val uri = Uri.parse("https://github.com/Sreyaaas/Just.track/releases/latest")
                                val intent = Intent(Intent.ACTION_VIEW, uri)
                                runCatching {
                                    context.startActivity(intent)
                                }.onFailure {
                                    Toast.makeText(context, "No browser found to open GitHub Releases", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Check for Updates (GitHub Releases)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoriesDragGridTab(
    allCategories: List<CategoryEntity>,
    categoryTab: CategoryType,
    onChangeType: (CategoryType) -> Unit,
    onReorder: (List<CategoryEntity>) -> Unit,
    onCategoryClick: (CategoryEntity) -> Unit,
    onAddCategory: () -> Unit,
) {
    val haptics = rememberJustTrackHaptics()
    val density = LocalDensity.current
    val sourceList = remember(allCategories, categoryTab) {
        allCategories.filter { it.type == categoryTab }
    }
    var localItems by remember(sourceList) { mutableStateOf(sourceList) }
    LaunchedEffect(sourceList) { localItems = sourceList }

    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    val itemBounds = remember { mutableStateMapOf<Long, Rect>() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = categoryTab == CategoryType.EXPENSE,
                    onClick = { onChangeType(CategoryType.EXPENSE) },
                    label = { Text("Expense") },
                )
                FilterChip(
                    selected = categoryTab == CategoryType.INCOME,
                    onClick = { onChangeType(CategoryType.INCOME) },
                    label = { Text("Income") },
                )
            }
            Text(
                text = "Hold & drag to reorder",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            userScrollEnabled = draggingId == null,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(localItems, key = { _, cat -> cat.id }) { _, cat ->
                val isDragging = draggingId == cat.id
                val catColor = Color(cat.colorHex)

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isDragging) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    tonalElevation = if (isDragging) 6.dp else 0.dp,
                    modifier = Modifier
                        .zIndex(if (isDragging) 1f else 0f)
                        .onGloballyPositioned { coords ->
                            itemBounds[cat.id] = coords.boundsInParent()
                        }
                        .graphicsLayer {
                            if (isDragging) {
                                translationX = dragOffset.x
                                translationY = dragOffset.y
                                scaleX = 1.07f
                                scaleY = 1.07f
                            }
                        }
                        .alpha(if (cat.isArchived) 0.45f else 1f)
                        .clip(RoundedCornerShape(18.dp))
                        .pointerInput(cat.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    haptics.heavy()
                                    draggingId = cat.id
                                    dragOffset = Offset.Zero
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffset += dragAmount
                                    val currentRect = itemBounds[cat.id] ?: return@detectDragGesturesAfterLongPress
                                    val draggedCenter = currentRect.center + dragOffset
                                    val targetEntry = itemBounds.entries.firstOrNull { (otherId, rect) ->
                                        otherId != cat.id && rect.contains(draggedCenter)
                                    } ?: return@detectDragGesturesAfterLongPress

                                    val currentIdx = localItems.indexOfFirst { it.id == cat.id }
                                    val targetIdx = localItems.indexOfFirst { it.id == targetEntry.key }
                                    if (currentIdx >= 0 && targetIdx >= 0 && currentIdx != targetIdx) {
                                        val oldCenter = currentRect.center
                                        val newCenter = targetEntry.value.center
                                        val mutable = localItems.toMutableList()
                                        val moved = mutable.removeAt(currentIdx)
                                        mutable.add(targetIdx, moved)
                                        localItems = mutable
                                        dragOffset += (oldCenter - newCenter)
                                        haptics.tick()
                                    }
                                },
                                onDragEnd = {
                                    draggingId = null
                                    dragOffset = Offset.Zero
                                    onReorder(localItems)
                                },
                                onDragCancel = {
                                    draggingId = null
                                    dragOffset = Offset.Zero
                                },
                            )
                        }
                        .clickable {
                            if (draggingId == null) onCategoryClick(cat)
                        },
                ) {
                    Box(modifier = Modifier.padding(10.dp)) {
                        if (cat.pinnedForWidget) {
                            Icon(
                                Icons.Rounded.PushPin,
                                contentDescription = "Pinned to widget",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(14.dp)
                                    .align(Alignment.TopEnd),
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(catColor.copy(alpha = 0.18f)),
                            ) {
                                Icon(
                                    CategoryIconCatalog.iconFor(cat.iconKey),
                                    contentDescription = cat.name,
                                    tint = catColor,
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // '+ Add Category' Grid Tile
            item(key = "add_tile") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onAddCategory),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        ) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = "Add category",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Add New",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetTabContent(
    uiState: TrackerUiState,
    onSelectWidgetPeriod: (PeriodFilter) -> Unit,
    onSelectWidgetAccount: (Long?) -> Unit,
    onSelectWidgetMetric: (WidgetDisplayMetric) -> Unit,
    onToggleWidgetHideAmounts: (Boolean) -> Unit,
    onSelectWidgetStyle: (WidgetStyle) -> Unit,
) {
    val activeWidgetPeriod = PeriodFilter.entries.firstOrNull {
        it.name == uiState.preferences.widgetPeriod
    } ?: PeriodFilter.MONTH

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            SectionCard(
                title = "Home-Screen Widget",
                subtitle = "Customize period, privacy & visual style",
                icon = Icons.Rounded.Widgets,
            ) {
                Text(
                    text = "Period",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    PeriodFilter.entries.forEach { period ->
                        FilterChip(
                            selected = activeWidgetPeriod == period,
                            onClick = { onSelectWidgetPeriod(period) },
                            label = { Text(period.label) },
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Display Value",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    WidgetDisplayMetric.entries.forEach { metric ->
                        FilterChip(
                            selected = uiState.preferences.widgetDisplayMetric == metric,
                            onClick = { onSelectWidgetMetric(metric) },
                            label = { Text(metric.label) },
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleWidgetHideAmounts(!uiState.preferences.widgetHideAmounts) }
                        .padding(vertical = 4.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hide amounts on widget",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        )
                        Text(
                            text = "Mask numbers as •••• on your home screen",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = uiState.preferences.widgetHideAmounts,
                        onCheckedChange = onToggleWidgetHideAmounts,
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Widget Style",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(WidgetStyle.entries) { style ->
                        val selected = uiState.preferences.widgetStyle == style
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .width(142.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable { onSelectWidgetStyle(style) },
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(10.dp),
                            ) {
                                Text(
                                    text = style.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                )
                                Text(
                                    text = style.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DataAndAccountsTab(
    uiState: TrackerUiState,
    onPickMigrationCsv: (MigrationSource) -> Unit,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onRunAutoBackupNow: () -> Unit,
    onRestoreJson: () -> Unit,
    onAddAccount: () -> Unit,
    onEditAccount: (AccountBalanceRow) -> Unit,
    onResetAccountZero: (AccountBalanceRow) -> Unit,
    onOpenTransfer: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (uiState.preferences.multiAccountAndTransferEnabled) {
            item {
                SectionCard(
                    title = "Accounts & Wallets",
                    subtitle = "Manage multiple accounts & transfers",
                    icon = Icons.Rounded.AccountBalanceWallet,
                    trailingAction = {
                        TextButton(onClick = onAddAccount) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.accounts.forEach { acc ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onEditAccount(acc) },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(acc.colorHex).copy(alpha = 0.2f)),
                                    ) {
                                        Icon(
                                            CategoryIconCatalog.iconFor(acc.iconKey),
                                            contentDescription = null,
                                            tint = Color(acc.colorHex),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = acc.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = MoneyFormat.format(
                                                acc.currentBalanceMinor,
                                                acc.currency,
                                                masked = uiState.preferences.privacyBlurEnabled,
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { onEditAccount(acc) }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit ${acc.name}", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        if (uiState.accounts.size >= 2) {
                            OutlinedButton(
                                onClick = onOpenTransfer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Transfer Between Accounts")
                            }
                        }
                    }
                }
            }
        }
        item {
            SectionCard(
                title = "Migrate From Another App",
                subtitle = "Import a CSV export from your previous budget app",
                icon = Icons.Rounded.FileUpload,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MigrationSource.entries.forEach { source ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onPickMigrationCsv(source) },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                ) {
                                    Icon(
                                        imageVector = if (source == MigrationSource.WALLET_MANAGER) {
                                            Icons.Rounded.AccountBalanceWallet
                                        } else {
                                            Icons.Rounded.Restore
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = source.displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = source.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onPickMigrationCsv(source) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text("Import CSV", maxLines = 1)
                                }
                            }
                        }
                    }
                    Text(
                        text = "More budget apps coming soon.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
        item {
            SectionCard(
                title = "Restore & Backups",
                subtitle = "Export or restore JSON and CSV backups",
                icon = Icons.Rounded.Restore,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = onExportJson,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("JSON Backup", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onExportCsv,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export CSV", maxLines = 1)
                    }
                }
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = onRestoreJson,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("Restore from just.track JSON")
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    modifier = Modifier.padding(vertical = 6.dp),
                )
                SettingSwitchRow(
                    title = "Weekly Auto-Backup",
                    subtitle = if (uiState.preferences.lastAutoBackupEpochDay > 0L) {
                        val d = LocalDate.ofEpochDay(uiState.preferences.lastAutoBackupEpochDay)
                            .format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                        "Saves to Downloads/JustTrack • Last: $d"
                    } else {
                        "Silently saves JSON to Downloads/JustTrack every 7 days"
                    },
                    checked = uiState.preferences.autoBackupEnabled,
                    onCheckedChange = onToggleAutoBackup,
                )
                OutlinedButton(
                    onClick = onRunAutoBackupNow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                ) {
                    Text("Run Auto-Backup Now")
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SectionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    trailingAction: @Composable (() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                trailingAction?.invoke()
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryEditorDialog(
    initial: CategoryEntity?,
    defaultType: CategoryType,
    onDismiss: () -> Unit,
    onSave: (CategoryEntity) -> Unit,
    onTogglePin: (CategoryEntity) -> Unit,
    onToggleArchive: (CategoryEntity) -> Unit,
    onDelete: (CategoryEntity) -> Unit,
    onOpenInsights: (CategoryEntity) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: defaultType) }
    var iconKey by remember { mutableStateOf(initial?.iconKey ?: "star") }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: CategoryIconCatalog.presetColors.first()) }
    var iconSearch by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    val filteredIcons = remember(iconSearch) {
        val q = iconSearch.trim().lowercase()
        if (q.isEmpty()) CategoryIconCatalog.options
        else CategoryIconCatalog.options.filter {
            it.label.lowercase().contains(q) || it.key.lowercase().contains(q)
        }
    }

    if (confirmDelete && initial != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${initial.name}?") },
            text = {
                Text("This removes the category from your grid. Your past transactions will stay safe as Uncategorized.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete(initial)
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            // Live Preview + Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(colorHex).copy(alpha = 0.22f))
                        .border(2.dp, Color(colorHex), CircleShape),
                ) {
                    Icon(
                        imageVector = CategoryIconCatalog.iconFor(iconKey),
                        contentDescription = null,
                        tint = Color(colorHex),
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (initial == null) "New Category" else "Edit Category",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = name.trim().ifEmpty { "Tap an icon & color below" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (initial != null) {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete category",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Category Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            if (initial == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == CategoryType.EXPENSE,
                        onClick = { type = CategoryType.EXPENSE },
                        label = { Text("Expense") },
                    )
                    FilterChip(
                        selected = type == CategoryType.INCOME,
                        onClick = { type = CategoryType.INCOME },
                        label = { Text("Income") },
                    )
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    if (initial.type == CategoryType.EXPENSE) {
                        FilterChip(
                            selected = initial.pinnedForWidget,
                            onClick = { onTogglePin(initial) },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(if (initial.pinnedForWidget) "Pinned to Widget" else "Pin to Widget") },
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { onOpenInsights(initial) },
                        leadingIcon = { Icon(Icons.Rounded.BarChart, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("6m Trend") },
                    )
                    FilterChip(
                        selected = initial.isArchived,
                        onClick = { onToggleArchive(initial) },
                        leadingIcon = {
                            Icon(
                                if (initial.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(if (initial.isArchived) "Unarchive" else "Archive") },
                    )
                }
            }

            Text("Color", style = MaterialTheme.typography.labelMedium)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                CategoryIconCatalog.presetColors.forEach { hex ->
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (colorHex == hex) 3.dp else 0.dp,
                                color = MaterialTheme.colorScheme.onSurface,
                                shape = CircleShape,
                            )
                            .clickable { colorHex = hex },
                    )
                }
            }

            OutlinedTextField(
                value = iconSearch,
                onValueChange = { iconSearch = it },
                placeholder = { Text("Search ${CategoryIconCatalog.options.size} icons (e.g. pizza, gym, bike...)") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (iconSearch.isNotEmpty()) {
                        IconButton(onClick = { iconSearch = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
            ) {
                items(filteredIcons, key = { it.key }) { opt ->
                    val selected = opt.key == iconKey
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { iconKey = opt.key }
                            .padding(vertical = 4.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) Color(colorHex).copy(alpha = 0.25f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) Color(colorHex) else Color.Transparent,
                                    shape = CircleShape,
                                ),
                        ) {
                            Icon(
                                opt.icon,
                                contentDescription = opt.label,
                                tint = if (selected) Color(colorHex) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = opt.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (selected) Color(colorHex) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Cancel")
                }
                Button(
                    enabled = name.trim().isNotEmpty(),
                    onClick = {
                        onSave(
                            (initial ?: CategoryEntity(
                                name = name.trim(),
                                type = type,
                                iconKey = iconKey,
                                colorHex = colorHex,
                                isCustom = true,
                            )).copy(
                                name = name.trim(),
                                type = type,
                                iconKey = iconKey,
                                colorHex = colorHex,
                            ),
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.4f),
                ) {
                    Text("Save Category")
                }
            }
        }
    }
}

@Composable
private fun AccountEditorDialog(
    initial: AccountBalanceRow?,
    defaultCurrency: String,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSaveNew: (AccountEntity) -> Unit,
    onSetTargetBalance: (AccountBalanceRow, Long) -> Unit,
    onRename: (AccountEntity) -> Unit,
    onDelete: (AccountBalanceRow) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var targetBalanceText by remember {
        mutableStateOf(
            if (initial != null) MoneyFormat.formatPlainNumber(initial.currentBalanceMinor) else "0",
        )
    }
    var iconKey by remember { mutableStateOf(initial?.iconKey ?: "bank") }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: 0xFF2979FFL) }
    val accountIcons = listOf(
        "bank" to "Bank",
        "wallet" to "Cash",
        "card" to "Card",
        "savings" to "Savings",
        "phone" to "UPI",
    )
    val accountColors = listOf(
        0xFF2979FFL,
        0xFF2E9E5BL,
        0xFFFF9800L,
        0xFF9C27B0L,
        0xFF00BCD4L,
        0xFFE91E63L,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (initial == null) "New Account" else "Edit ${initial.name}")
                if (initial != null && canDelete) {
                    IconButton(onClick = { onDelete(initial) }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete account",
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
                    label = { Text("Account Name") },
                    placeholder = { Text("e.g., HDFC Bank, Cash, UPI Wallet") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetBalanceText,
                    onValueChange = { targetBalanceText = it },
                    label = { Text("Current Balance (${MoneyFormat.symbolFor(initial?.currency ?: defaultCurrency)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    accountIcons.forEach { (key, label) ->
                        FilterChip(
                            selected = iconKey == key,
                            onClick = { iconKey = key },
                            label = { Text(label) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    accountColors.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (colorHex == hex) 2.5.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape,
                                )
                                .clickable { colorHex = hex },
                        )
                    }
                }
                if (initial != null) {
                    OutlinedButton(
                        onClick = { onSetTargetBalance(initial, 0L) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reset Balance to ${MoneyFormat.symbolFor(initial.currency)}0")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    val targetMinor = targetBalanceText.trim().replace(",", "").toBigDecimalOrNull()
                        ?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong()
                        ?: 0L
                    if (initial == null) {
                        onSaveNew(
                            AccountEntity(
                                name = name.trim(),
                                initialBalanceMinor = targetMinor,
                                currency = defaultCurrency,
                                iconKey = iconKey,
                                colorHex = colorHex,
                            ),
                        )
                    } else {
                        if (name.trim() != initial.name || iconKey != initial.iconKey || colorHex != initial.colorHex) {
                            onRename(
                                AccountEntity(
                                    id = initial.accountId,
                                    name = name.trim(),
                                    initialBalanceMinor = targetMinor - initial.netChangeMinor,
                                    currency = initial.currency,
                                    iconKey = iconKey,
                                    colorHex = colorHex,
                                ),
                            )
                        } else {
                            onSetTargetBalance(initial, targetMinor)
                        }
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
