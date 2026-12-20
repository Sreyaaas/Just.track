package com.justtrack.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.QuickNote
import com.justtrack.app.ui.theme.JustTrackTheme
import com.justtrack.app.widget.JustTrackWidgetUpdater
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * "Quick note" from the app icon's long-press menu: type "chai 20" or "auto 60, dinner 240" and it's logged,
 * without opening the app. With app lock on it only writes: no accounts, categories or amounts already there are shown.
 */
class QuickNoteActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) = super.attachBaseContext(DemoMode.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = AppPreferences(this).state.value
        setContent {
            JustTrackTheme(themeStyle = prefs.themeStyle, appearanceMode = prefs.appearanceMode) {
                QuickNoteSheet(locked = prefs.biometricLockEnabled, onClose = { finish() })
            }
        }
    }
}

private data class Saved(val ids: List<Long>, val said: String)

private fun lastAccount(context: Context): Long? =
    context.getSharedPreferences("quick_note", Context.MODE_PRIVATE).getLong("account", 0L).takeIf { it != 0L }

private fun rememberAccount(context: Context, id: Long) =
    context.getSharedPreferences("quick_note", Context.MODE_PRIVATE).edit().putLong("account", id).apply()

@Composable
private fun QuickNoteSheet(locked: Boolean, onClose: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var accounts by remember { mutableStateOf<List<AccountEntity>>(emptyList()) }
    var accountId by remember { mutableStateOf<Long?>(null) }
    var saving by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<Saved?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val items = remember(text) { QuickNote.parse(text) }

    LaunchedEffect(Unit) {
        val all = withContext(kotlinx.coroutines.Dispatchers.IO) { JustTrackDatabase.getInstance(context).accountDao().getAll() }
        accounts = all
        accountId = lastAccount(context)?.takeIf { id -> all.any { it.id == id } } ?: all.firstOrNull()?.id
        runCatching { focus.requestFocus() }
    }
    // Once saved, it closes by itself unless Undo is tapped.
    LaunchedEffect(saved) {
        if (saved != null) {
            delay(2600)
            onClose()
        }
    }

    fun save() {
        if (items.isEmpty() || saving) return
        saving = true
        problem = null
        scope.launch {
            val result = runCatching {
                withContext(kotlinx.coroutines.Dispatchers.IO + NonCancellable) {
                    val repository = TrackerRepository(context)
                    val prefs = AppPreferences(context).state.value
                    val account = accounts.firstOrNull { it.id == accountId } ?: accounts.firstOrNull()
                    val currency = account?.currency ?: prefs.defaultCurrency
                    val trip = prefs.currentTrip
                    val ids = items.map { item ->
                        repository.saveTransaction(
                            accountId = account?.id ?: 1L,
                            categoryId = repository.suggestCategoryIdForNote(TransactionType.EXPENSE, item.name),
                            type = TransactionType.EXPENSE,
                            amountMinor = item.amountMinor,
                            currency = currency,
                            dateEpochDay = LocalDate.now().toEpochDay(),
                            description = item.name,
                            tripTag = trip,
                            excludeFromBudget = trip != null,
                        )
                    }
                    account?.id?.let { rememberAccount(context, it) }
                    JustTrackWidgetUpdater.refreshAll(context)
                    val total = MoneyFormat.format(items.sumOf { it.amountMinor }, currency, masked = prefs.privacyBlurEnabled)
                    Saved(ids, if (items.size == 1) "Logged ${items[0].name.ifEmpty { "it" }} · $total" else "Logged ${items.size} spends · $total")
                }
            }
            saving = false
            result.onSuccess { saved = it }.onFailure { problem = "Couldn't save that. Try again" }
        }
    }

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier.fillMaxSize().imePadding(),
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val done = saved
                if (done != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("✓  ${done.said}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            scope.launch {
                                withContext(kotlinx.coroutines.Dispatchers.IO + NonCancellable) {
                                    val repository = TrackerRepository(context)
                                    done.ids.forEach { repository.deleteTransaction(it) }
                                    JustTrackWidgetUpdater.refreshAll(context)
                                }
                                onClose()
                            }
                        }) { Text("Undo") }
                    }
                    return@Column
                }
                Text("Quick note", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(300); problem = null },
                    placeholder = { Text("chai 20, auto 60") },
                    supportingText = {
                        Text(
                            problem ?: when {
                                text.isBlank() -> "What and how much. Separate several with commas."
                                items.isEmpty() -> "Add an amount to each, like \"dinner 240\""
                                else -> items.joinToString(" · ") { "${it.name.ifEmpty { "?" }} ${MoneyFormat.formatPlainNumber(it.amountMinor)}" }
                            },
                            color = if (problem != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                if (!locked && accounts.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        accounts.forEach { acc ->
                            FilterChip(selected = acc.id == accountId, onClick = { accountId = acc.id }, label = { Text(acc.name) })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onClose) { Text("Cancel") }
                    Button(onClick = { save() }, enabled = items.isNotEmpty() && !saving) { Text(if (items.size > 1) "Log ${items.size}" else "Log it") }
                }
            }
        }
    }
}
