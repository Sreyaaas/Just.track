package com.justtrack.app.ui.settings

import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Vibration
import com.justtrack.app.onThisBuild
import com.justtrack.app.ui.icon
import com.justtrack.app.data.local.Feature
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import com.justtrack.app.widget.WidgetCatalog
import com.justtrack.app.domain.BackupCrypto
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.justtrack.app.domain.SettingsSearch
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import com.justtrack.app.diagnostics.ReportBug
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
import androidx.compose.material.icons.rounded.Lightbulb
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
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.justtrack.app.data.local.NudgeStore
import com.justtrack.app.data.local.PaymentStore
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
    onShowFeature: (Feature, Boolean) -> Unit = { _, _ -> },
    kept: Map<Feature, Int> = emptyMap(),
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
    onBuildJsonBackup: suspend (password: String?) -> String,
    autoBackupLocked: Boolean = false,
    onSetAutoBackupPassword: (String?) -> Unit = {},
    onDecryptBackup: (content: String, password: String, (Result<String>) -> Unit) -> Unit = { _, _, _ -> },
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
    onToggleWeekStartsSunday: (Boolean) -> Unit = {},
    onToggleKeypadCalculator: (Boolean) -> Unit = {},
    onToggleShowMonthStrip: (Boolean) -> Unit = {},
    onSetViaShown: (String, Boolean) -> Unit = { _, _ -> },
    onCustomVia: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onToggleShowBudgetRings: (Boolean) -> Unit = {},
    onSetCardShares: (Boolean) -> Unit = {},
    onSetEntryHints: (Boolean) -> Unit = {},
    onResetHints: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var page by rememberSaveable { mutableStateOf<SettingsPage?>(SettingsTarget.take()) }
    BackHandler(enabled = page != null) { page = null }

    val reportBug = { ReportBug.openOnGitHub(context, scope, uiState.preferences) }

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
        if (uri != null && selectedMigrationSource == MigrationSource.MONEY_MANAGER) {
            val parsed = runCatching {
                val tmp = java.io.File(context.cacheDir, "mm_import.sqlite")
                context.contentResolver.openInputStream(uri)!!.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                try { com.justtrack.app.data.transfer.MoneyManagerBackupReader.read(tmp) } finally { tmp.delete() }
            }.getOrNull()
            if (parsed != null) {
                enableMultiAccountOnImport = parsed.accountsFound.size > 1 || parsed.transfersCount > 0
                pendingCsvPreview = parsed
            } else {
                android.widget.Toast.makeText(context, "That isn't a Money Manager backup file", android.widget.Toast.LENGTH_LONG).show()
            }
        } else if (uri != null) {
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

    var showExportDialog by remember { mutableStateOf(false) }
    var exportPassword by remember { mutableStateOf<String?>(null) }
    var showAutoLockDialog by remember { mutableStateOf(false) }
    var lockedRestoreContent by remember { mutableStateOf<String?>(null) }
    var pendingRestoreContent by remember { mutableStateOf<String?>(null) }
    var restoreError by remember { mutableStateOf<String?>(null) }

    val jsonRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()
            if (content.isNotBlank()) {
                if (BackupCrypto.isEncrypted(content)) {
                    restoreError = null
                    lockedRestoreContent = content
                } else {
                    pendingRestoreContent = content
                }
            }
        }
    }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        val password = exportPassword
        exportPassword = null
        if (uri != null) {
            scope.launch {
                val payload = onBuildJsonBackup(password)
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write(payload)
                }
            }
        }
    }

    if (showExportDialog) {
        BackupPasswordDialog(
            title = "Save a backup",
            message = "Add a password to lock the file, so nobody can read it if it ends up in Drive, WhatsApp or email. Leave it empty for an unlocked backup.",
            optional = true,
            confirmLabel = { hasPassword -> if (hasPassword) "Save locked" else "Save without password" },
            onConfirm = { password ->
                showExportDialog = false
                exportPassword = password
                val stamp = LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yy"))
                jsonExportLauncher.launch("JustTrack.Backup.$stamp.json")
            },
            onDismiss = { showExportDialog = false },
        )
    }

    if (showAutoLockDialog) {
        BackupPasswordDialog(
            title = "Lock auto-backups",
            message = "Weekly backups in Downloads/JustTrack will be locked with this password. It's saved securely on this phone so backups keep running on their own.",
            optional = false,
            confirmLabel = { "Lock backups" },
            onConfirm = { password ->
                showAutoLockDialog = false
                onSetAutoBackupPassword(password)
            },
            onDismiss = { showAutoLockDialog = false },
        )
    }

    lockedRestoreContent?.let { content ->
        var password by remember(content) { mutableStateOf("") }
        var busy by remember(content) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!busy) lockedRestoreContent = null },
            title = { Text("This backup is locked") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter the password it was saved with.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            restoreError = null
                        },
                        label = { Text("Password") },
                        singleLine = true,
                        isError = restoreError != null,
                        supportingText = restoreError?.let { msg -> { Text(msg) } },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = password.isNotEmpty() && !busy,
                    onClick = {
                        busy = true
                        onDecryptBackup(content, password) { result ->
                            busy = false
                            result.onSuccess { plain ->
                                lockedRestoreContent = null
                                pendingRestoreContent = plain
                            }.onFailure { err ->
                                restoreError = if (err is BackupCrypto.WrongPasswordException) {
                                    "Wrong password"
                                } else {
                                    err.localizedMessage ?: "Couldn't open this backup"
                                }
                            }
                        }
                    },
                ) { Text(if (busy) "Unlocking…" else "Unlock") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { lockedRestoreContent = null }) { Text("Cancel") }
            },
        )
    }

    pendingRestoreContent?.let { content ->
        val summary = remember(content) {
            runCatching { com.justtrack.app.data.transfer.JsonBackupManager.decodeBackup(content) }.getOrNull()
        }
        AlertDialog(
            onDismissRequest = { pendingRestoreContent = null },
            title = { Text(if (summary != null) "Replace everything with this backup?" else "Can't restore this file") },
            text = {
                if (summary == null || summary.accounts.isEmpty()) {
                    Text("This file isn't a just.track backup, or it's damaged. Nothing was changed.")
                } else {
                    val saved = java.time.Instant.ofEpochMilli(summary.exportedAtMillis)
                        .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                        .format(DateTimeFormatter.ofPattern("d MMM yyyy"))
                    val extras = buildList {
                        summary.recurringBills?.let { add("${it.size} bills") }
                        summary.wishlist?.let { add("${it.size} wishlist items") }
                        summary.savedChats?.let { add("${it.size} saved chats") }
                        add("${summary.trips.size} trips")
                    }.joinToString(", ")
                    Text(
                        "Saved on $saved, with ${summary.transactions.size} records, $extras.\n\n" +
                            "Everything currently on this phone is replaced. This can't be undone, so save a backup of the current data first if you might need it.",
                    )
                }
            },
            confirmButton = {
                if (summary != null && summary.accounts.isNotEmpty()) {
                    Button(onClick = {
                        pendingRestoreContent = null
                        onRestoreJsonBackup(content) {}
                    }) { Text("Replace") }
                } else {
                    TextButton(onClick = { pendingRestoreContent = null }) { Text("OK") }
                }
            },
            dismissButton = if (summary != null && summary.accounts.isNotEmpty()) {
                { TextButton(onClick = { pendingRestoreContent = null }) { Text("Cancel") } }
            } else {
                null
            },
        )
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
            title = { Text("${preview.sourceName}: ready to import") },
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
            canDelete = editingAccount != null && uiState.accounts.count { it.cardId == null } > 1,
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
            TopAppBar(
                title = { Text(page?.title ?: "Settings") },
                navigationIcon = {
                    IconButton(onClick = { if (page != null) page = null else onBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (val current = page) {
                null -> SettingsIndex(
                    uiState = uiState,
                    onOpen = { page = it },
                    onReportBug = reportBug,
                    onToggleHaptics = onToggleHaptics,
                    onToggleLock = onToggleBiometricLock,
                    onToggleBackup = onToggleAutoBackup,
                )
                SettingsPage.CATEGORIES -> CategoriesDragGridTab(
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
                SettingsPage.WIDGET -> WidgetTabContent(
                    uiState = uiState,
                    onSelectWidgetPeriod = onSelectWidgetPeriod,
                    onSelectWidgetAccount = onSelectWidgetAccount,
                    onSelectWidgetMetric = onSelectWidgetMetric,
                    onToggleWidgetHideAmounts = onToggleWidgetHideAmounts,
                    onSelectWidgetStyle = onSelectWidgetStyle,
                )
                SettingsPage.DATA -> DataAndAccountsTab(
                    uiState = uiState,
                    onPickMigrationCsv = { source ->
                        selectedMigrationSource = source
                        csvPickerLauncher.launch(arrayOf("text/*", "*/*"))
                    },
                    onExportJson = { showExportDialog = true },
                    onExportCsv = {
                        val stamp = LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yy"))
                        csvExportLauncher.launch("JustTrack.Data.$stamp.csv")
                    },
                    onToggleAutoBackup = onToggleAutoBackup,
                    onRunAutoBackupNow = onRunAutoBackupNow,
                    autoBackupLocked = autoBackupLocked,
                    onToggleAutoBackupLock = { lock ->
                        if (lock) showAutoLockDialog = true else onSetAutoBackupPassword(null)
                    },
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
                else -> SettingsPageContent(
                    page = current,
                    uiState = uiState,
                    onToggleWeekStartsSunday = onToggleWeekStartsSunday,
                    onToggleKeypadCalculator = onToggleKeypadCalculator,
                    onToggleShowMonthStrip = onToggleShowMonthStrip,
                    onSetViaShown = onSetViaShown,
                    onCustomVia = onCustomVia,
                    onToggleShowBudgetRings = onToggleShowBudgetRings,
                    onSetCardShares = onSetCardShares,
                    onSetEntryHints = onSetEntryHints,
                    onResetHints = onResetHints,
                    onReportBug = reportBug,
                    onSelectAppearanceMode = onSelectAppearanceMode,
                    onSelectThemeStyle = onSelectThemeStyle,
                    onToggleAnimations = onToggleAnimations,
                    onSelectChartRingSlots = onSelectChartRingSlots,
                    onToggleShowRingPercentages = onToggleShowRingPercentages,
                    onToggleShowBottomStrip = onToggleShowBottomStrip,
                    onToggleSmartNote = onToggleSmartNote,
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
                    onShowFeature = onShowFeature,
                    kept = kept,
                    onToggleSubscriptionAlerts = onToggleSubscriptionAlerts,
                    onTestReminder = onTestReminder,
                    onSelectMainLayoutStyle = onSelectMainLayoutStyle,
                    onSelectHomeBackdrop = onSelectHomeBackdrop,
                    onSelectBackdropIntensity = onSelectBackdropIntensity,
                    onToggleBackdropMotion = onToggleBackdropMotion,
                    onToggleExcludeOutliersAvg = onToggleExcludeOutliersAvg,
                    onToggleMultiAccountTransfer = onToggleMultiAccountTransfer,
                )
            }
        }
    }
}

/** A page for Settings to open on, set just before going there. */
object SettingsTarget {
    var features = false
    internal fun take(): SettingsPage? = if (features) { features = false; SettingsPage.FEATURES } else null
}

internal enum class SettingsPage(val title: String, val subtitle: String) {
    APPEARANCE("Appearance", "Colours, light or dark"),
    HOME("Home screen", "What greets you: layout, background, chart"),
    LOGGING("Logging & feel", "Keypad, suggestions, and how snappy it feels"),
    MONEY("Budget & money", "Currency, budget, and what things cost in hours"),
    REMINDERS("Reminders & lock", "Gentle nudges and keeping prying eyes out"),
    FEATURES("Features", "Turn parts of the app on or off. Nothing is deleted"),
    CATEGORIES("Categories", "Order, icons, colours, archive"),
    WIDGET("Widgets", "Style, period and what they show"),
    DATA("Backup & import", "Your data, your copies. Backups, restore, CSV"),
    HELP("Help & about", "How to use the app, report a bug, updates"),
}

@Composable
private fun SettingsIndex(
    uiState: TrackerUiState,
    onOpen: (SettingsPage) -> Unit,
    onReportBug: () -> Unit,
    onToggleHaptics: (Boolean) -> Unit = {},
    onToggleLock: (Boolean) -> Unit = {},
    onToggleBackup: (Boolean) -> Unit = {},
) {
    val prefs = uiState.preferences
    var query by rememberSaveable { mutableStateOf("") }
    val groups = listOf(
        "Look" to listOf(SettingsPage.APPEARANCE, SettingsPage.HOME),
        "Everyday" to listOf(SettingsPage.LOGGING, SettingsPage.MONEY, SettingsPage.REMINDERS, SettingsPage.FEATURES),
        "Organise" to listOf(SettingsPage.CATEGORIES, SettingsPage.WIDGET, SettingsPage.DATA),
        "Support" to listOf(SettingsPage.HELP),
    )
    fun summary(page: SettingsPage): String = when (page) {
        SettingsPage.APPEARANCE -> "${prefs.themeStyle.displayName} · ${prefs.appearanceMode.label}"
        SettingsPage.HOME -> "${prefs.mainLayoutStyle.displayName} · ${prefs.homeBackdropStyle.displayName}"
        SettingsPage.MONEY -> if (prefs.monthlyBudgetMinor > 0L) {
            "Budget ${MoneyFormat.formatCompact(prefs.monthlyBudgetMinor, prefs.defaultCurrency, masked = prefs.privacyBlurEnabled)} · ${prefs.defaultCurrency}"
        } else {
            "No monthly budget · ${prefs.defaultCurrency}"
        }
        SettingsPage.REMINDERS -> listOf(
            if (prefs.reminderEnabled) "Reminder on" else "Reminder off",
            if (prefs.biometricLockEnabled) "Lock on" else "Lock off",
        ).joinToString(" · ")
        SettingsPage.CATEGORIES -> "${uiState.allCategories.count { !it.isArchived }} categories"
        SettingsPage.WIDGET -> prefs.widgetStyle.displayName
        SettingsPage.FEATURES -> {
            val all = Feature.entries.filter { it.onThisBuild }
            "${all.count { prefs.shows(it) }} of ${all.size} on · ${all.filter { prefs.shows(it) }.take(3).joinToString { it.title }}"
        }
        SettingsPage.DATA -> when {
            !prefs.autoBackupEnabled -> "Weekly backup off"
            prefs.lastAutoBackupEpochDay == 0L -> "No backup yet"
            else -> when (val days = java.time.LocalDate.now().toEpochDay() - prefs.lastAutoBackupEpochDay) {
                0L -> "Backed up today"
                1L -> "Backed up yesterday"
                else -> "Backed up $days days ago"
            }
        }
        else -> page.subtitle
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .padding(bottom = 24.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(23.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().height(46.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 4.dp)) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Box(modifier = Modifier.weight(1f).padding(start = 10.dp), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            "Search settings",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    androidx.compose.foundation.text.BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                        // The field covers its own hint, so screen readers would find no name for it.
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search settings" },
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        if (query.isBlank()) {
            // The switches people flip most, without opening a page.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                QuickToggle("Vibration", Icons.Rounded.Vibration, prefs.hapticsEnabled, Modifier.weight(1f)) { onToggleHaptics(!prefs.hapticsEnabled) }
                QuickToggle("App lock", Icons.Rounded.Lock, prefs.biometricLockEnabled, Modifier.weight(1f)) { onToggleLock(!prefs.biometricLockEnabled) }
            }
        }
        if (query.isNotBlank()) {
            val results = remember(query) { SettingsSearch.search(query) }
            if (results.isEmpty()) {
                Text(
                    text = "Nothing matches \"${query.trim()}\". Try another word, like theme, budget or backup.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        results.forEachIndexed { index, result ->
                            val page = runCatching { SettingsPage.valueOf(result.entry.pageKey) }.getOrNull()
                                ?: return@forEachIndexed
                            if (index > 0) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.padding(start = 60.dp),
                                )
                            }
                            val isBugReport = result.entry.title == "Report a bug"
                            SettingsIndexRow(
                                icon = if (isBugReport) Icons.Rounded.BugReport else settingsPageIcon(page),
                                title = result.entry.title,
                                summary = result.entry.section,
                                onClick = { if (isBugReport) onReportBug() else onOpen(page) },
                            )
                        }
                    }
                }
            }
            return@Column
        }
        groups.forEach { (title, pages) ->
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 6.dp),
            )
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    pages.forEachIndexed { index, page ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                modifier = Modifier.padding(start = 60.dp),
                            )
                        }
                        SettingsIndexRow(
                            icon = settingsPageIcon(page),
                            title = page.title,
                            summary = summary(page),
                            onClick = { onOpen(page) },
                            tint = settingsPageTint(page),
                        )
                    }
                    if (title == "Support") {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            modifier = Modifier.padding(start = 60.dp),
                        )
                        SettingsIndexRow(
                            icon = Icons.Rounded.BugReport,
                            title = "Report a bug",
                            summary = "Opens GitHub with the log filled in",
                            onClick = onReportBug,
                        )
                    }
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) {
            val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
            Text(
                "Built by ",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Sreyas",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                ),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { runCatching { uriHandler.openUri("https://sreyassai.site") } }
                    .padding(horizontal = 2.dp, vertical = 4.dp),
            )
            Icon(
                Icons.Rounded.Favorite,
                contentDescription = "with love",
                tint = Color(0xFFE53935),
                modifier = Modifier.padding(start = 6.dp).size(16.dp),
            )
        }
    }
}

@Composable
private fun QuickToggle(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.semantics { contentDescription = "$label ${if (on) "on" else "off"}" },
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Icon(icon, contentDescription = null, tint = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
            Text(if (on) "On" else "Off", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Each page gets its own colour so the list is quick to scan. */
private fun settingsPageTint(page: SettingsPage): Color = when (page) {
    SettingsPage.APPEARANCE -> Color(0xFF8E5BD6)
    SettingsPage.HOME -> Color(0xFF2E7DD7)
    SettingsPage.LOGGING -> Color(0xFF00897B)
    SettingsPage.MONEY -> Color(0xFF2E9E57)
    SettingsPage.REMINDERS -> Color(0xFFE6862A)
    SettingsPage.FEATURES -> Color(0xFFD6457A)
    SettingsPage.CATEGORIES -> Color(0xFFC9A227)
    SettingsPage.WIDGET -> Color(0xFF3F51B5)
    SettingsPage.DATA -> Color(0xFF546E7A)
    SettingsPage.HELP -> Color(0xFF6D7B8A)
}

private fun settingsPageIcon(page: SettingsPage): androidx.compose.ui.graphics.vector.ImageVector = when (page) {
    SettingsPage.APPEARANCE -> Icons.Rounded.Palette
    SettingsPage.HOME -> Icons.Rounded.Home
    SettingsPage.LOGGING -> Icons.Rounded.Keyboard
    SettingsPage.MONEY -> Icons.Rounded.AccountBalanceWallet
    SettingsPage.REMINDERS -> Icons.Rounded.NotificationsActive
    SettingsPage.FEATURES -> Icons.Rounded.Extension
    SettingsPage.CATEGORIES -> Icons.Rounded.Category
    SettingsPage.WIDGET -> Icons.Rounded.Widgets
    SettingsPage.DATA -> Icons.Rounded.Backup
    SettingsPage.HELP -> Icons.AutoMirrored.Rounded.HelpOutline
}

@Composable
private fun SettingsIndexRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
    tint: Color? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(tint ?: MaterialTheme.colorScheme.primaryContainer),
        ) {
            Icon(icon, contentDescription = null, tint = if (tint != null) Color.White else MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(17.dp))
        }
        Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsGroup(title: String?, content: @Composable ColumnScope.() -> Unit) {
    // Same look as the Settings home: a coloured label, then the card under it.
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 6.dp, top = 4.dp),
            )
        }
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                content = content,
            )
        }
    }
}

@Composable
internal fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChoiceChips(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option), maxLines = 1) },
            )
        }
    }
}

@Composable
private fun AmountField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSet: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Button(onClick = onSet) { Text("Set") }
    }
}

/** An amount with its currency sign in front, and a tick to save once it's changed. */
@Composable
private fun MoneyInput(symbol: String, value: String, onValueChange: (String) -> Unit, placeholder: String, changed: Boolean, onSave: () -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onValueChange(v.filter { it.isDigit() || it == '.' || it == ',' }.take(12)) },
        placeholder = { Text(placeholder) },
        prefix = { Text(symbol, style = MaterialTheme.typography.titleLarge) },
        textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        trailingIcon = if (changed) ({ androidx.compose.material3.FilledTonalButton(onClick = onSave, modifier = Modifier.padding(end = 6.dp)) { Text("Save") } }) else null,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** What a setting means in practice, worked out from what's typed. */
@Composable
private fun Preview(text: String) {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(Icons.Rounded.Lightbulb, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp).padding(top = 2.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun parseAmountMinor(text: String): Long =
    text.trim().replace(",", "").toBigDecimalOrNull()
        ?.takeIf { it.signum() >= 0 }
        ?.multiply(BigDecimal(100))
        ?.setScale(0, RoundingMode.HALF_UP)
        ?.toLong()
        ?: 0L

@Composable
private fun ThemeTile(
    style: AppThemeStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val swatches = themePreviewSwatches(style)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = if (selected) 1.8.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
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
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SettingsPageContent(
    page: SettingsPage,
    uiState: TrackerUiState,
    onToggleWeekStartsSunday: (Boolean) -> Unit,
    onToggleKeypadCalculator: (Boolean) -> Unit,
    onToggleShowMonthStrip: (Boolean) -> Unit,
    onSetViaShown: (String, Boolean) -> Unit,
    onCustomVia: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onToggleShowBudgetRings: (Boolean) -> Unit,
    onSetCardShares: (Boolean) -> Unit,
    onSetEntryHints: (Boolean) -> Unit,
    onResetHints: () -> Unit,
    onReportBug: () -> Unit,
    onSelectAppearanceMode: (ThemeAppearanceMode) -> Unit,
    onSelectThemeStyle: (AppThemeStyle) -> Unit,
    onToggleAnimations: (Boolean) -> Unit,
    onSelectChartRingSlots: (Int) -> Unit,
    onToggleShowRingPercentages: (Boolean) -> Unit,
    onToggleShowBottomStrip: (Boolean) -> Unit,
    onToggleSmartNote: (Boolean) -> Unit,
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
    onShowFeature: (Feature, Boolean) -> Unit = { _, _ -> },
    kept: Map<Feature, Int> = emptyMap(),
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
    val reportScope = rememberCoroutineScope()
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
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .padding(bottom = 24.dp),
    ) {
        when (page) {
            SettingsPage.APPEARANCE -> {
                AppearancePage(
                    mode = prefs.appearanceMode,
                    style = prefs.themeStyle,
                    onMode = onSelectAppearanceMode,
                    onStyle = onSelectThemeStyle,
                )
            }

            SettingsPage.HOME -> {
                SettingsGroup("Layout") {
                    Text(
                        text = prefs.mainLayoutStyle.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ChoiceChips(
                        options = MainLayoutStyle.entries,
                        selected = prefs.mainLayoutStyle,
                        label = { it.displayName },
                        onSelect = onSelectMainLayoutStyle,
                    )
                }
                SettingsGroup("Background") {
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
                        FieldLabel("Strength")
                        ChoiceChips(
                            options = BackdropIntensity.entries,
                            selected = prefs.homeBackdropIntensity,
                            label = { it.label },
                            onSelect = onSelectBackdropIntensity,
                        )
                        SettingSwitchRow(
                            title = "Animate background",
                            subtitle = if (prefs.animationsEnabled) {
                                "Slow motion behind the chart"
                            } else {
                                "Needs Animations turned on (Logging & feel)"
                            },
                            checked = prefs.homeBackdropMotion,
                            onCheckedChange = onToggleBackdropMotion,
                        )
                    }
                }
                SettingsGroup("Chart") {
                    FieldLabel("Icons around the chart")
                    ChoiceChips(
                        options = listOf(6, 8, 10, 12),
                        selected = prefs.chartRingSlots,
                        label = { "$it" },
                        onSelect = onSelectChartRingSlots,
                    )
                    SettingSwitchRow(
                        title = "Show percentages",
                        subtitle = "Share of the total under each icon",
                        checked = prefs.showRingPercentages,
                        onCheckedChange = onToggleShowRingPercentages,
                    )
                    SettingSwitchRow(
                        title = "Budget rings",
                        subtitle = "A ring around icons of categories with a monthly budget",
                        checked = prefs.showBudgetRings,
                        onCheckedChange = onToggleShowBudgetRings,
                    )
                    SettingSwitchRow(
                        title = "Category strip",
                        subtitle = "Scrollable category pills below the chart",
                        checked = prefs.showBottomCategoryStrip,
                        onCheckedChange = onToggleShowBottomStrip,
                    )
                    var menuPage by remember { mutableStateOf(false) }
                    SideMenuOrderRow { menuPage = true }
                    if (menuPage) SideMenuOrderPage(shows = { prefs.shows(it) }) { menuPage = false }
                }
                if (com.justtrack.app.Experiments.ON) SettingsGroup("Adding expenses") {
                    var appsPage by remember { mutableStateOf(false) }
                    AppsOnExpensesRow(prefs.hiddenVia) { appsPage = true }
                    if (appsPage) AppsOnExpensesPage(prefs.hiddenVia, onSetViaShown, onCustomVia) { appsPage = false }
                    SettingSwitchRow(
                        title = "Helpful hints",
                        subtitle = "A short tip when an entry looks like a payback, a refund or a transfer",
                        checked = prefs.entryHints,
                        onCheckedChange = onSetEntryHints,
                    )
                    if (prefs.entryHints && prefs.mutedHints.isNotEmpty()) {
                        TextButton(onClick = onResetHints) { Text("Show hints again") }
                    }
                }
                SettingsGroup("Month summary") {
                    SettingSwitchRow(
                        title = "Show month strip",
                        subtitle = "Daily pace, likely month-end spend and anything unusual, under the top bar",
                        checked = prefs.showMonthStrip,
                        onCheckedChange = onToggleShowMonthStrip,
                    )
                }
                SettingsGroup("Periods") {
                    FieldLabel("Weeks start on")
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf(false to "Monday", true to "Sunday").forEachIndexed { idx, (sunday, label) ->
                            SegmentedButton(
                                selected = prefs.weekStartsOnSunday == sunday,
                                onClick = { onToggleWeekStartsSunday(sunday) },
                                shape = SegmentedButtonDefaults.itemShape(idx, 2),
                            ) { Text(label) }
                        }
                    }
                    SettingSwitchRow(
                        title = "List groups by day",
                        subtitle = "Off groups the list by category",
                        checked = prefs.defaultLedgerByDay,
                        onCheckedChange = onToggleDefaultLedgerByDay,
                    )
                }
            }

            SettingsPage.LOGGING -> {
                SettingsGroup("Keypad") {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf(false to "1 2 3 on top", true to "7 8 9 on top").forEachIndexed { idx, (calc, label) ->
                            SegmentedButton(
                                selected = prefs.keypadCalculatorLayout == calc,
                                onClick = { onToggleKeypadCalculator(calc) },
                                shape = SegmentedButtonDefaults.itemShape(idx, 2),
                            ) { Text(label, maxLines = 1) }
                        }
                    }
                    Text(
                        text = if (prefs.keypadCalculatorLayout) "Like a desk calculator" else "Like a phone dialler",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SettingsGroup("While typing") {
                    SettingSwitchRow(
                        title = "Suggest category from note",
                        subtitle = "\"petrol\" picks Petrol, learned from your history",
                        checked = prefs.smartNoteAutoCategory,
                        onCheckedChange = onToggleSmartNote,
                    )
                }
                SettingsGroup("Feel") {
                    SettingSwitchRow(
                        title = "Animations",
                        subtitle = "Turn off for instant screen and period changes",
                        checked = prefs.animationsEnabled,
                        onCheckedChange = onToggleAnimations,
                    )
                    val hapticsPreview = rememberJustTrackHaptics(enabledOverride = true)
                    SettingSwitchRow(
                        title = "Vibration feedback",
                        subtitle = "On the keypad, buttons and swipes",
                        checked = prefs.hapticsEnabled,
                        onCheckedChange = { enabled ->
                            onToggleHaptics(enabled)
                            if (enabled) hapticsPreview.confirm()
                        },
                    )
                }
            }

            SettingsPage.MONEY -> {
                val cur = prefs.defaultCurrency.uppercase()
                val sym = MoneyFormat.symbolFor(cur).trim()
                SettingsGroup("Currency") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("INR" to "Rupee", "USD" to "Dollar", "EUR" to "Euro", "GBP" to "Pound").forEach { (code, name) ->
                            val on = cur == code
                            Surface(
                                onClick = { onSelectCurrency(code) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                border = if (on) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 10.dp)) {
                                    Text(MoneyFormat.symbolFor(code).trim(), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                                    Text(name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    Text("New entries start in this. Each entry keeps its own currency.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                SettingsGroup("Monthly budget") {
                    val saved = prefs.monthlyBudgetMinor
                    val draft = parseAmountMinor(budgetDraft)
                    val daysInMonth = LocalDate.now().lengthOfMonth()
                    MoneyInput(sym, budgetDraft, { budgetDraft = it }, "No budget", changed = draft != saved) { onSetMonthlyBudgetMinor(draft) }
                    ChoiceChips(
                        options = listOf(15_000L, 25_000L, 35_000L, 50_000L),
                        selected = if (saved % 100 == 0L) saved / 100 else -1L,
                        label = { "$sym${MoneyFormat.formatPlainNumber(it * 100).substringBefore('.')}" },
                        onSelect = { v -> budgetDraft = v.toString(); onSetMonthlyBudgetMinor(v * 100) },
                    )
                    Preview(
                        if (draft > 0L) "About ${MoneyFormat.format(draft / daysInMonth, cur)} a day this month. Home shows how you're keeping to it."
                        else "No budget: Home shows what you spend without a daily pace.",
                    )
                    SettingSwitchRow(
                        title = "Leave rent and EMIs out",
                        subtitle = "Keeps the daily pace and averages realistic",
                        checked = prefs.excludeOutliersFromDailyAvg,
                        onCheckedChange = onToggleExcludeOutliersAvg,
                    )
                    Text("Budgets per category are in This month, from the menu or the month strip on Home.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                SettingsGroup("Cost in hours of work") {
                    val income = parseAmountMinor(incomeDraft)
                    FieldLabel("Monthly income")
                    MoneyInput(sym, incomeDraft, { incomeDraft = it }, "Off", changed = income != prefs.monthlyIncomeMinor) { onSetMonthlyIncomeMinor(income) }
                    FieldLabel("Hours you work in a month")
                    ChoiceChips(
                        options = listOf(120, 160, 180, 200),
                        selected = prefs.monthlyWorkHours,
                        label = { "${it} h" },
                        onSelect = { preset ->
                            workHoursDraft = preset.toString()
                            onSetMonthlyWorkHours(preset)
                        },
                    )
                    AmountField(
                        value = workHoursDraft,
                        onValueChange = { workHoursDraft = it.filter { ch -> ch.isDigit() } },
                        placeholder = "Or type them",
                        onSet = { onSetMonthlyWorkHours(workHoursDraft.toIntOrNull()?.coerceIn(1, 744) ?: 160) },
                    )
                    val hours = prefs.monthlyWorkHours.coerceAtLeast(1)
                    Preview(
                        if (income > 0L) {
                            val perHour = income / hours
                            val example = 50_000L // ₹500
                            "You earn about ${MoneyFormat.format(perHour, cur)} an hour, so a ${MoneyFormat.format(example, cur)} spend is ${"%.1f".format(example.toDouble() / perHour)} hours of work."
                        } else "Add your income and each spend shows how many hours of work it cost.",
                    )
                }
            }

            SettingsPage.REMINDERS -> {
                SettingsGroup("App lock") {
                    com.justtrack.app.lock.LockSettings(prefs.biometricLockEnabled, onToggleBiometricLock)
                    // Kept quiet, under the lock: a friend scrolling Settings won't trip over it.
                    if (com.justtrack.app.Experiments.PERSONAL) com.justtrack.app.ui.settings.ShowModeRow()
                }
                val reminderTimes = prefs.reminderTimes
                val formatTimeLabel: (Int, Int) -> String = { h, m ->
                    val hour12 = if (h % 12 == 0) 12 else h % 12
                    val amPm = if (h < 12) "AM" else "PM"
                    String.format(java.util.Locale.US, "%d:%02d %s", hour12, m, amPm)
                }
                fun withNotificationPermission(action: () -> Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        action()
                    }
                }
                SettingsGroup("Daily reminder") {
                    SettingSwitchRow(
                        title = "Remind me to log spends",
                        subtitle = if (prefs.reminderEnabled) {
                            "At ${reminderTimes.joinToString(", ") { (h, m) -> formatTimeLabel(h, m) }}"
                        } else {
                            "Off"
                        },
                        checked = prefs.reminderEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) withNotificationPermission { onToggleReminder(true) } else onToggleReminder(false)
                        },
                    )
                    if (prefs.reminderEnabled) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            reminderTimes.forEach { (h, m) ->
                                InputChip(
                                    selected = true,
                                    onClick = {
                                        if (reminderTimes.size > 1) onRemoveReminderTime(h, m)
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
                                label = { Text("Add time") },
                            )
                        }
                        TextButton(onClick = { withNotificationPermission(onTestReminder) }) {
                            Text("Send a test reminder")
                        }
                    }
                }
                if (prefs.subscriptionsAndRecurringEnabled) {
                    SettingsGroup("Bills") {
                        SettingSwitchRow(
                            title = "Renewal alerts",
                            subtitle = "A notification before a subscription or bill is due",
                            checked = prefs.subscriptionRenewalAlertsEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) withNotificationPermission { onToggleSubscriptionAlerts(true) } else onToggleSubscriptionAlerts(false)
                            },
                        )
                    }
                }
                if (prefs.shows(Feature.TICKETS)) SettingsGroup("Tickets") {
                    com.justtrack.app.notifications.TicketReminderSettings(::withNotificationPermission)
                }
                if (com.justtrack.app.Experiments.METRO_ROUTES && prefs.shows(Feature.CARDS)) SettingsGroup("Metro") {
                    com.justtrack.app.ui.metro.MetroSettings()
                }
                SettingsGroup("In the evening") {
                    var quietOn by remember { mutableStateOf(NudgeStore.enabled(context)) }
                    SettingSwitchRow(
                        title = "Quiet days",
                        subtitle = "After 3 days with nothing logged, with your usual spends to catch up",
                        checked = quietOn,
                        onCheckedChange = { on ->
                            fun set() {
                                NudgeStore.setEnabled(context, on)
                                quietOn = on
                            }
                            if (on) withNotificationPermission { set() } else set()
                        },
                    )
                    // Grouped by what they're about, so ten switches don't read as one long wall.
                    val groups = listOf(
                        "Money" to listOf(
                            Triple(NudgeStore.Extra.BUDGET, "Budget running out", "Once a month, when 80% of it is used"),
                            Triple(NudgeStore.Extra.MONTH, "Last month", "What you spent, on the 1st"),
                            Triple(NudgeStore.Extra.JOB_LATE, "Late payments for side work", "Once, after the day a payment was due"),
                        ),
                        "Trips" to listOf(
                            Triple(NudgeStore.Extra.TRIP_DAY, "On a trip", "What you spent that day, each evening between the trip's dates"),
                            Triple(NudgeStore.Extra.PACKING, "Packing", "The evening before a trip, what's still to pack"),
                            Triple(NudgeStore.Extra.TRIP_OVER, "After a trip", "Who still owes you, the day after it ends"),
                        ),
                        "Cards & subscriptions" to listOf(
                            Triple(NudgeStore.Extra.CARD_LOW, "Cards running low", "Once, when a balance drops below the limit you set"),
                            Triple(NudgeStore.Extra.CARD_DUE, "Credit cards", "Bills, limits and yearly fees. Pick which in Cards & coupons"),
                            Triple(NudgeStore.Extra.COUPON, "Coupons ending", "Three days before, and on the last day"),
                            Triple(NudgeStore.Extra.UNUSED, "Subscriptions you don't use", "When nothing on one was watched in two months, going by your watchlist"),
                        ),
                    )
                    groups.forEach { (heading, items) ->
                    Text(heading, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                    items.forEach { (extra, title, subtitle) ->
                        var on by remember { mutableStateOf(NudgeStore.enabled(context, extra)) }
                        SettingSwitchRow(
                            title = title,
                            subtitle = subtitle,
                            checked = on,
                            onCheckedChange = { wanted ->
                                fun set() {
                                    NudgeStore.setEnabled(context, extra, wanted)
                                    on = wanted
                                }
                                if (wanted) withNotificationPermission { set() } else set()
                            },
                        )
                    }
                    }
                }
            }

            SettingsPage.FEATURES -> {
                var paymentsOn by remember { mutableStateOf(PaymentStore.enabled(context)) }
                SettingsGroup("In the menu") {
                    Text(
                        "Turn off what you don't use. It's only hidden: everything in it is kept and comes back when you turn it on.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Feature.entries.filter { !it.startsOff && !it.beta && it.onThisBuild }.forEach { feature ->
                        FeatureRow(feature, prefs.shows(feature), kept[feature] ?: 0, { onShowFeature(feature, it) })
                    }
                }
                val extra = Feature.entries.filter { it.startsOff && !it.beta && it.onThisBuild }
                if (extra.isNotEmpty()) {
                    SettingsGroup("Beyond money") {
                        extra.forEach { feature ->
                            FeatureRow(feature, prefs.shows(feature), kept[feature] ?: 0, { onShowFeature(feature, it) })
                        }
                    }
                }
                val beta = Feature.entries.filter { it.beta && it.onThisBuild }
                if (beta.isNotEmpty()) {
                    SettingsGroup("Beta") {
                        Text(
                            "Still being worked out, so they may change. Off until you turn them on; anything you put in is kept.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        beta.forEach { feature ->
                            FeatureRow(feature, prefs.shows(feature), kept[feature] ?: 0, { onShowFeature(feature, it) })
                        }
                    }
                }
                SettingsGroup("Extras") {
                    SettingSwitchRow(
                        title = "Multiple accounts",
                        subtitle = "Separate wallets, an account filter and transfers",
                        checked = prefs.multiAccountAndTransferEnabled,
                        onCheckedChange = onToggleMultiAccountTransfer,
                    )
                    SettingSwitchRow(
                        title = "Payment requests",
                        subtitle = "When settling up, ask friends to pay with a QR code or link: UPI, PayPal, Venmo and others",
                        checked = paymentsOn,
                        onCheckedChange = {
                            PaymentStore.setEnabled(context, it)
                            paymentsOn = it
                        },
                    )
                    if (prefs.shows(Feature.CARDS)) com.justtrack.app.ui.cards.NfcSettingRow()
                }
                if (prefs.shows(Feature.CARDS) && com.justtrack.app.Experiments.ON) {
                    SettingsGroup("Cards") {
                        SettingSwitchRow(
                            title = "Show friends' shares on credit cards",
                            subtitle = "On each card, the split bills and who has paid you back",
                            checked = prefs.showCardShares,
                            onCheckedChange = onSetCardShares,
                        )
                    }
                }
                if (paymentsOn) {
                    PaymentMethodGroup(currency = prefs.defaultCurrency)
                }
            }

            SettingsPage.HELP -> {
                val versionLabel = remember(context) {
                    runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "1.0"
                }
                SettingsGroup("Learn the app") {
                    var guideOpen by remember { mutableStateOf(false) }
                    Surface(
                        onClick = { guideOpen = true },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                            Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text("How to use just.track", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("Every feature, in short chapters", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                    if (guideOpen) GuidePage { guideOpen = false }
                }
                SettingsGroup("Something not working?") {
                    Text(
                        text = "Opens GitHub with your phone model, the app's recent log and any crash already filled in. You just press Create. Amounts, notes and names are never included.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = onReportBug, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Report a bug")
                    }
                    TextButton(
                        onClick = { ReportBug.share(context, reportScope, prefs) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("No GitHub account? Send it another way") }
                }
                SettingsGroup("About") {
                    Text(
                        text = "just.track v$versionLabel",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = "Works offline. The app has no internet permission; links open in your browser.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Sreyaaas/Just.track/releases/latest"))
                            runCatching { context.startActivity(intent) }.onFailure {
                                Toast.makeText(context, "No browser found", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Check for updates")
                    }
                }
            }

            else -> Unit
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
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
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
    val context = LocalContext.current
    val canPlace = remember { canPlaceWidgets(context) }

    // Not a lazy list: that would draw each widget again every time it scrolls back into view.
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        SectionCard(
            title = "Look",
            subtitle = "For every just.track widget",
            icon = Icons.Rounded.Widgets,
        ) {
            ChipRow(WidgetStyle.entries, uiState.preferences.widgetStyle, { it.displayName }, onSelectWidgetStyle)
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
                        text = "Hide amounts",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    )
                    Text(
                        text = "Shows •••• on your home screen",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = uiState.preferences.widgetHideAmounts,
                    onCheckedChange = onToggleWidgetHideAmounts,
                )
            }
        }
        WidgetCatalog.entries.filter { it != WidgetCatalog.LISTS || com.justtrack.app.Experiments.PERSONAL }.forEach { entry ->
            WidgetCard(
                entry = entry,
                redrawOn = uiState.preferences,
                options = if (entry != WidgetCatalog.SPENT) null else {
                    {
                        Column {
                            WidgetOptionLabel("Period")
                            ChipRow(PeriodFilter.entries, activeWidgetPeriod, { it.label }, onSelectWidgetPeriod)
                            WidgetOptionLabel("Shows")
                            ChipRow(WidgetDisplayMetric.entries, uiState.preferences.widgetDisplayMetric, { it.label }, onSelectWidgetMetric)
                        }
                    }
                },
            )
        }
        if (!canPlace) {
            Text(
                text = "To add one, press and hold an empty spot on your home screen and choose Widgets.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun WidgetOptionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun <T> ChipRow(choices: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        choices.forEach { choice ->
            FilterChip(selected = choice == selected, onClick = { onSelect(choice) }, label = { Text(label(choice)) })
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
    autoBackupLocked: Boolean,
    onToggleAutoBackupLock: (Boolean) -> Unit,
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
                    title = "Accounts",
                    subtitle = "Balances and transfers",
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
                        uiState.accounts.filter { it.cardId == null }.forEach { acc ->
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
                                            .background(MaterialTheme.colorScheme.secondaryContainer),
                                    ) {
                                        Icon(
                                            CategoryIconCatalog.iconFor(acc.iconKey),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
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
                        if (uiState.accounts.any { it.cardId != null }) {
                            Text(
                                "Credit cards are in Cards & coupons.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (uiState.accounts.size >= 2) {
                            OutlinedButton(
                                onClick = onOpenTransfer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Transfer")
                            }
                        }
                    }
                }
            }
        }
        item {
            SectionCard(
                title = "Migrate From Another App",
                subtitle = "Bring your history from your previous budget app",
                icon = Icons.Rounded.FileUpload,
            ) {
                var movingGuide by remember { mutableStateOf(false) }
                if (movingGuide) GuidePage(startAt = MOVING_CHAPTER) { movingGuide = false }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { movingGuide = true }
                        .padding(vertical = 6.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = "How to move from another app", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("How to export from your old app", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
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
                                        .background(androidx.compose.ui.graphics.Color(source.badgeColor)),
                                ) {
                                    val ctx = LocalContext.current
                                    val appIcon = remember(source) {
                                        source.packages.firstNotNullOfOrNull { pkg ->
                                            runCatching { ctx.packageManager.getApplicationIcon(pkg) }.getOrNull()
                                        }?.let { d ->
                                            val bmp = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
                                            val cv = android.graphics.Canvas(bmp)
                                            d.setBounds(0, 0, 96, 96); d.draw(cv)
                                            bmp.asImageBitmap()
                                        }
                                    }
                                    if (appIcon != null) androidx.compose.foundation.Image(
                                        bitmap = appIcon,
                                        contentDescription = null,
                                        modifier = Modifier.size(38.dp).clip(CircleShape),
                                    ) else Text(
                                        text = source.badge,
                                        color = androidx.compose.ui.graphics.Color.White,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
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
                                    Text("Import", maxLines = 1)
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
                SettingSwitchRow(
                    title = "Lock auto-backups with a password",
                    subtitle = if (autoBackupLocked) {
                        "On. Locked files need the password to restore"
                    } else {
                        "Off. Anyone with the file can read it"
                    },
                    checked = autoBackupLocked,
                    onCheckedChange = onToggleAutoBackupLock,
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
private fun FeatureRow(feature: Feature, shown: Boolean, kept: Int, onChange: (Boolean) -> Unit) {
    val subtitle = when {
        shown || (kept == 0 && feature.startsOff) -> feature.about
        kept > 0 -> "Hidden, $kept kept"
        else -> "Hidden"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .toggleable(value = shown, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 4.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = if (shown) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = if (shown) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        ) {
            Icon(feature.icon, contentDescription = null, modifier = Modifier.padding(9.dp).size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(feature.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = shown, onCheckedChange = null)
    }
}

@Composable
internal fun SettingSwitchRow(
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
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            )
            if (subtitle.isNotBlank()) Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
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

@OptIn(ExperimentalLayoutApi::class)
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (initial == null) "New account" else "Edit ${initial.name}")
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
                    label = { Text("Name") },
                    placeholder = { Text("HDFC, Cash, Paytm") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetBalanceText,
                    onValueChange = { targetBalanceText = it },
                    label = { Text("Balance now (${MoneyFormat.symbolFor(initial?.currency ?: defaultCurrency)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Type", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    accountIcons.forEach { (key, label) ->
                        FilterChip(
                            selected = iconKey == key,
                            onClick = { iconKey = key },
                            leadingIcon = {
                                Icon(CategoryIconCatalog.iconFor(key), contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(label) },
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
                        Text("Set balance to ${MoneyFormat.symbolFor(initial.currency)}0")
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

/** Asks for a new password twice. With [optional], an empty password means "no password". */
@Composable
private fun BackupPasswordDialog(
    title: String,
    message: String,
    optional: Boolean,
    confirmLabel: (hasPassword: Boolean) -> String,
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val tooShort = password.isNotEmpty() && password.length < BackupCrypto.MIN_PASSWORD_LENGTH
    val mismatch = repeat.isNotEmpty() && repeat != password
    val valid = if (password.isEmpty()) optional else !tooShort && repeat == password
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (optional) "Password (optional)" else "Password") },
                    singleLine = true,
                    isError = tooShort,
                    supportingText = if (tooShort) {
                        { Text("At least ${BackupCrypto.MIN_PASSWORD_LENGTH} characters") }
                    } else {
                        null
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (password.isNotEmpty()) {
                    OutlinedTextField(
                        value = repeat,
                        onValueChange = { repeat = it },
                        label = { Text("Type it again") },
                        singleLine = true,
                        isError = mismatch,
                        supportingText = if (mismatch) {
                            { Text("Doesn't match") }
                        } else {
                            null
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "If you forget it, the backup can't be opened. Nobody can recover it.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(enabled = valid, onClick = { onConfirm(password.ifEmpty { null }) }) {
                Text(confirmLabel(password.isNotEmpty()))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PaymentMethodGroup(currency: String) {
    val context = LocalContext.current
    var service by remember { mutableStateOf(PaymentStore.service(context)) }
    var handle by remember { mutableStateOf(PaymentStore.handle(context)) }
    var editing by remember { mutableStateOf(false) }
    SettingsGroup("How friends pay you") {
        val s = service
        val h = handle
        if (!editing && s != null && h != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(s.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text(
                        com.justtrack.app.domain.PayLink.cleanHandle(s, h),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { editing = true }) { Text("Change") }
            }
        } else {
            com.justtrack.app.ui.insights.PayMethodEditor(
                currency = currency,
                initialService = s,
                initialHandle = h.orEmpty(),
                onSave = { newService, newHandle ->
                    PaymentStore.setMethod(context, newService, newHandle)
                    service = newService
                    handle = newHandle
                    editing = false
                },
            )
        }
    }
}


@Composable
private fun AppearancePage(
    mode: ThemeAppearanceMode,
    style: AppThemeStyle,
    onMode: (ThemeAppearanceMode) -> Unit,
    onStyle: (AppThemeStyle) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(22.dp), modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        // Live preview of what Home will look like.
        Surface(shape = MaterialTheme.shapes.extraLarge, color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(92.dp)) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 14.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        drawArc(cs.surfaceVariant, 0f, 360f, false, style = stroke)
                        drawArc(cs.primary, -90f, 150f, false, style = stroke)
                        drawArc(cs.tertiary, 70f, 80f, false, style = stroke)
                        drawArc(cs.error, 160f, 60f, false, style = stroke)
                    }
                    Text("₹4.2k", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    Text("Preview", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Text("Chai & samosa", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    Surface(shape = MaterialTheme.shapes.small, color = cs.primaryContainer) {
                        Text("Spent ₹420 today", style = MaterialTheme.typography.labelMedium, color = cs.onPrimaryContainer, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                    Text("Everything updates as you choose.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }

        LookSection("Mode") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ThemeAppearanceMode.entries.forEach { m ->
                    val icon = when (m.name) { "LIGHT" -> "☀"; "DARK" -> "☾"; else -> "◐" }
                    PickTile(selected = mode == m, onClick = { onMode(m) }, modifier = Modifier.weight(1f)) {
                        Text(icon, fontSize = 22.sp, color = if (mode == m) cs.primary else cs.onSurfaceVariant)
                        Text(m.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }

        LookSection("Colours", style.subtitle) {
            AppThemeStyle.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { t ->
                        val sw = themePreviewSwatches(t)
                        PickTile(selected = style == t, onClick = { onStyle(t) }, modifier = Modifier.weight(1f)) {
                            Box(Modifier.fillMaxWidth().height(46.dp).clip(MaterialTheme.shapes.small).background(sw[2])) {
                                Box(Modifier.padding(8.dp).fillMaxWidth(0.7f).height(8.dp).clip(CircleShape).background(sw[0]))
                                Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).size(14.dp).clip(CircleShape).background(sw[1]))
                            }
                            Text(t.displayName, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        AppIconPickerSection()

    }
}

@Composable
private fun AppIconPickerSection() {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var selected by remember { mutableStateOf(AppIconOption.current(context)) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("App icon", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                ) {
                    Text(
                        "BETA",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                        color = cs.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                "Classic stays the default. Your home screen may take a second to update after switching.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            AppIconOption.entries.forEach { option ->
                PickTile(
                    selected = selected == option,
                    onClick = {
                        if (selected != option) {
                            AppIconOption.apply(context, option)
                            selected = option
                            Toast.makeText(
                                context,
                                "Icon set to ${option.label}. Launcher may take a moment to refresh.",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    AppIconPreview(option)
                    Text(option.label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun AppIconPreview(option: AppIconOption) {
    // Adaptive icons are 108dp with a 66dp visible safe zone, so zoom ~1.5x inside the clipped tile.
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(62.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(option.backgroundRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.48f; scaleY = 1.48f },
        )
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(option.foregroundRes),
            contentDescription = option.label,
            modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.48f; scaleY = 1.48f },
        )
    }
}

@Composable
private fun LookSection(title: String, subtitle: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        content()
    }
}

@Composable
private fun PickTile(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) cs.primaryContainer.copy(alpha = 0.55f) else cs.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, if (selected) cs.primary else cs.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(10.dp), content = content)
    }
}
