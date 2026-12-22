package com.justtrack.app.ui.sideincome

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import com.justtrack.app.domain.JobAi
import com.justtrack.app.domain.about
import com.justtrack.app.domain.with
import com.justtrack.app.ui.places.sendText
import kotlinx.coroutines.delay
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.PaymentStore
import com.justtrack.app.data.local.SideJobEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.SideJob
import com.justtrack.app.domain.SideJobs
import com.justtrack.app.ui.insights.PaymentFlow
import com.justtrack.app.ui.sections.Choices
import com.justtrack.app.ui.sections.DayField
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.EmptyNote
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.GroupTitle
import com.justtrack.app.ui.sections.ItemCard
import com.justtrack.app.ui.sections.OnOff
import com.justtrack.app.ui.sections.SectionPage
import com.justtrack.app.ui.sections.SmallButton
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.parseMinor
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.LocalDate

private enum class Tab(val label: String) { JOBS("Jobs"), CLIENTS("Clients"), YEARS("Years") }

/** What the page can do with a job. Payments and costs are ordinary entries, so they go through the entry sheet. */
class SideIncomeActions(
    val save: (SideJobEntity) -> Unit,
    val delete: (SideJobEntity) -> Unit,
    val logPayment: (SideJob) -> Unit,
    val logCost: (SideJob) -> Unit,
    val openEntry: (TransactionDetailRow) -> Unit,
    val saveAll: (List<SideJobEntity>) -> Unit = {},
    /** Saves without a message: the clock, or that you asked. */
    val note: (SideJobEntity) -> Unit = save,
    /** [delete] only puts a job here. */
    val archived: List<SideJobEntity> = emptyList(),
    val restore: (SideJobEntity) -> Unit = {},
    val deleteForGood: (SideJobEntity) -> Unit = {},
)

private fun prefs(context: Context) = context.getSharedPreferences("side_income", Context.MODE_PRIVATE)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SideIncomeScreen(
    jobs: List<SideJobEntity>,
    transactions: List<TransactionDetailRow>,
    currency: String,
    onBack: () -> Unit,
    actions: SideIncomeActions,
) {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(Tab.JOBS) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var fromChat by rememberSaveable { mutableStateOf(false) }
    var pricing by rememberSaveable { mutableStateOf(false) }
    var settingTax by rememberSaveable { mutableStateOf(false) }
    var taxPercent by remember { mutableIntStateOf(prefs(context).getInt("tax_percent", 0)) }
    var editing by remember { mutableStateOf<SideJobEntity?>(null) }
    var asking by remember { mutableStateOf<SideJob?>(null) }
    val masked = LocalPrivacyBlur.current
    val canAskForPayment = PaymentStore.enabled(context)
    val all = remember(jobs, transactions) { SideJobs.build(jobs, transactions) }
    val inCurrency = all.filter { it.job.currency.equals(currency, ignoreCase = true) }
    val money: (Long, String) -> String = { minor, code -> MoneyFormat.format(minor, code, masked = masked) }
    val clients = all.map { it.job.client.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }
    // Moves the clock on screen while one is running.
    val running = all.any { it.job.about.clockSinceMillis != null }
    val now by produceState(System.currentTimeMillis(), running) {
        while (running) { value = System.currentTimeMillis(); delay(15_000) }
    }
    val hourly = SideJobs.hourlyMinor(inCurrency, now)

    fun clock(job: SideJob) {
        val at = System.currentTimeMillis()
        val facts = job.job.about
        if (facts.clockSinceMillis != null) return actions.note(job.job.with(facts.stopped(at)))
        // One job at a time: starting this one stops the other.
        all.filter { it.job.id != job.job.id && it.job.about.clockSinceMillis != null }.forEach { actions.note(it.job.with(it.job.about.stopped(at))) }
        actions.note(job.job.with(facts.started(at)))
    }
    fun remind(job: SideJob) {
        val facts = job.job.about
        val text = JobAi.nudge(
            job.job.client, job.job.work, MoneyFormat.format(job.leftMinor, job.job.currency), job.daysLate(today()), job.job.dueEpochDay?.let(::dayText),
            PaymentStore.handle(context).takeIf { canAskForPayment },
        )
        sendText(context, text)
        actions.note(job.job.with(facts.copy(askedEpochDay = today(), askedTimes = facts.askedTimes + 1)))
    }

    var showArchive by rememberSaveable { mutableStateOf(false) }
    if (showArchive) com.justtrack.app.ui.sections.ArchiveSheet(
        actions.archived.map { j ->
            com.justtrack.app.ui.sections.Archived(j.id, j.client, j.work, "The job and its hours go. The payments and costs you logged for it stay.", { actions.restore(j) }, { actions.deleteForGood(j) })
        },
    ) { showArchive = false }

    SectionPage("Side income", onBack, "Add job", { adding = true }) {
        item(key = "hero") {
            val year = LocalDate.now().year
            EarnedCard(
                year = year,
                earned = SideJobs.byYear(inCurrency).firstOrNull { it.label == "$year" }?.profitMinor ?: 0L,
                months = SideJobs.byMonth(inCurrency, year),
                money = { money(it, currency) },
            )
        }
        if (all.isNotEmpty()) item(key = "tiles") {
            val open = inCurrency.filter { it.leftMinor > 0L }
            val late = open.filter { it.stage == SideJob.Stage.WAITING && it.isLate(today()) }.sumOf { it.leftMinor }
            val waiting = open.filter { it.stage == SideJob.Stage.WAITING }.sumOf { it.leftMinor }
            val working = open.filter { it.stage == SideJob.Stage.WORKING }.sumOf { it.leftMinor }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(IntrinsicSize.Max)) {
                    Tile(if (late > 0L) "Late" else "Waiting to be paid", money(if (late > 0L) late else waiting, currency), if (late > 0L) "of ${money(waiting, currency)} waiting" else "${money(working, currency)} from work in hand", Modifier.weight(1f), bad = late > 0L)
                    Tile("You make an hour", hourly?.let { money(it, currency) } ?: "Not yet", if (hourly == null) "Start the clock on a job" else "After costs, all timed jobs", Modifier.weight(1f))
                }
            }
        }
        item(key = "quick") { QuickJob(currency, clients, money, onAdd = actions.save) }
        item(key = "ai") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallButton("Add from a client chat") { fromChat = true }
                SmallButton("What should I charge?") { pricing = true }
            }
        }
        if (all.isEmpty()) {
            item {
                EmptyNote(
                    Icons.Rounded.Work, "No jobs yet",
                    "Type one above, like \"Logo for Asha 8000 due Friday\". You'll see what's late, send a reminder in two taps, and find out what an hour of your time really earns.",
                )
                com.justtrack.app.ui.sections.ArchiveLink(actions.archived.size) { showArchive = true }
            }
            return@SectionPage
        }
        item(key = "tabs") { Choices(Tab.entries, tab, { it.label }) { tab = it } }
        when (tab) {
            Tab.JOBS -> {
                fun group(title: String, list: List<SideJob>) {
                    if (list.isEmpty()) return
                    item(key = title) { GroupTitle(title) }
                    items(list, key = { it.job.id }) { job ->
                        JobRow(job, money, now, actions, onClock = { clock(job) }, onRemind = { remind(job) }, onOpen = { openId = job.job.id })
                    }
                }
                val soonest = compareBy<SideJob> { it.job.dueEpochDay ?: Long.MAX_VALUE }
                val waiting = all.filter { it.stage == SideJob.Stage.WAITING }.sortedWith(soonest)
                group("Late, ask today", waiting.filter { it.isLate(today()) })
                group("Working on", all.filter { it.stage == SideJob.Stage.WORKING }.sortedWith(soonest))
                group("Waiting for payment", waiting.filterNot { it.isLate(today()) })
                group("Paid", all.filter { it.stage == SideJob.Stage.PAID }.sortedByDescending { job -> job.payments.maxOfOrNull { it.dateEpochDay } ?: 0L })
            }
            Tab.CLIENTS -> earnedRows(SideJobs.byClient(inCurrency), currency, money) { name ->
                val theirs = inCurrency.filter { it.job.client.trim().equals(name, ignoreCase = true) }
                val days = theirs.mapNotNull { it.daysToPay }
                listOfNotNull(
                    SideJobs.hourlyMinor(theirs, now)?.let { "${money(it, currency)} an hour" },
                    days.takeIf { it.isNotEmpty() }?.let { d -> d.average().toInt().let { if (it <= 1) "pays right away" else "pays in about $it days" } },
                ).joinToString(" · ")
            }
            Tab.YEARS -> {
                item(key = "tax") {
                    val yearPaid = SideJobs.byYear(inCurrency).firstOrNull { it.label == LocalDate.now().year.toString() }?.profitMinor ?: 0L
                    Tile(
                        "Put aside for tax",
                        if (taxPercent == 0) "Not set" else money((yearPaid.coerceAtLeast(0L)) * taxPercent / 100L, currency),
                        if (taxPercent == 0) "Pick a share of what you earn to keep back" else "$taxPercent% of this year. Tap to change",
                        Modifier.fillMaxWidth(),
                    ) { settingTax = true }
                }
                earnedRows(SideJobs.byYear(inCurrency), currency, money) { "" }
            }
        }
        if (actions.archived.isNotEmpty()) item(key = "archive") { com.justtrack.app.ui.sections.ArchiveLink(actions.archived.size) { showArchive = true } }
    }

    val opened = all.firstOrNull { it.job.id == openId }
    val changing = editing
    when {
        changing != null -> JobEditor(
            changing,
            onDismiss = { editing = null },
            onSave = { actions.save(it); editing = null },
            onDelete = { actions.delete(changing); editing = null; openId = null },
        )
        opened != null -> JobSheet(
            opened, money, now, canAskForPayment, actions,
            onDismiss = { openId = null },
            onClock = { clock(opened) },
            onRemind = { remind(opened) },
            onAsk = { openId = null; asking = opened },
            onEdit = { editing = opened.job },
        )
        adding -> JobEditor(
            SideJobEntity(client = "", amountMinor = 0L, currency = currency),
            onDismiss = { adding = false },
            onSave = { actions.save(it); adding = false },
            clients = clients,
        )
        fromChat -> ChatJobsSheet(currency, money, onDismiss = { fromChat = false }, onSave = { actions.saveAll(it); fromChat = false })
        pricing -> PriceSheet(hourly?.let { MoneyFormat.format(it, currency) }, currency, onDismiss = { pricing = false })
        settingTax -> EditorSheet("Put aside for tax", onDismiss = { settingTax = false }) {
            Text("The app only does the sum. What you owe depends on your other income, so check the share with whoever files your taxes.", style = MaterialTheme.typography.bodyMedium)
            Choices(listOf(0, 5, 10, 15, 20, 25, 30), taxPercent, { if (it == 0) "Off" else "$it%" }) {
                taxPercent = it
                prefs(context).edit().putInt("tax_percent", it).apply()
            }
        }
    }
    asking?.let { job ->
        PaymentFlow(
            friend = job.job.client,
            amountMinor = job.leftMinor,
            currency = job.job.currency,
            friendOwesYou = true,
            note = job.job.work.take(50),
            onDone = { asking = null },
            forWork = true,
        )
    }
}

private fun LazyListScope.earnedRows(rows: List<SideJobs.Earned>, currency: String, money: (Long, String) -> String, about: (String) -> String) {
    if (rows.isEmpty()) item { EmptyNote(Icons.Rounded.Work, "Nothing yet", "This fills in once the first payment is logged.") }
    val most = rows.maxOfOrNull { it.profitMinor }?.coerceAtLeast(1L) ?: 1L
    items(rows, key = { it.label }) { row ->
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row {
                    Text(row.label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                    Text(money(row.profitMinor, currency), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                }
                Box(Modifier.fillMaxWidth((row.profitMinor.toFloat() / most).coerceIn(0.02f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(LocalTrackerColors.current.income))
                val line = listOfNotNull(
                    about(row.label).ifBlank { null },
                    if (row.costMinor > 0L) "${money(row.costMinor, currency)} in costs" else null,
                ).joinToString(" · ")
                if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun title(job: SideJobEntity) = job.work.ifBlank { job.client }

private fun clockText(minutes: Long) = if (minutes >= 60L) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"

private fun whoAndWhen(job: SideJob): String {
    val due = job.job.dueEpochDay?.takeIf { job.leftMinor > 0L }?.let {
        val late = job.daysLate(today())
        when { late == 1L -> "1 day late"; late > 1L -> "$late days late"; else -> "due ${dayText(it)}" }
    }
    return listOfNotNull(job.job.client.takeIf { job.job.work.isNotBlank() }, due).joinToString(" · ").replaceFirstChar { it.uppercase() }
}

private fun askedLine(job: SideJob): String? = job.job.about.askedEpochDay?.takeIf { job.leftMinor > 0L }?.let { day ->
    when (val ago = today() - day) { 0L -> "Reminded today"; 1L -> "Reminded yesterday"; else -> "Reminded $ago days ago" }
}

@Composable
private fun JobRow(
    job: SideJob, money: (Long, String) -> String, now: Long, actions: SideIncomeActions, onClock: () -> Unit, onRemind: () -> Unit, onOpen: () -> Unit,
) {
    val code = job.job.currency
    val facts = job.job.about
    val ticking = facts.clockSinceMillis != null
    ItemCard(
        icon = when (job.stage) {
            SideJob.Stage.WORKING -> if (ticking) Icons.Rounded.Timer else Icons.Rounded.Work
            SideJob.Stage.WAITING -> Icons.Rounded.HourglassBottom
            SideJob.Stage.PAID -> Icons.Rounded.CheckCircle
        },
        title = title(job.job),
        subtitle = whoAndWhen(job),
        trailing = money(if (job.stage == SideJob.Stage.PAID) job.profitMinor else job.leftMinor, code),
        urgent = job.stage == SideJob.Stage.WAITING && job.isLate(today()),
        about = listOfNotNull(
            facts.minutesAt(now).takeIf { it > 0L || ticking }?.let { clockText(it) + if (ticking) ", clock running" else "" },
            job.hourlyMinor(now)?.let { "${money(it, code)} an hour" },
            if (job.paidMinor > 0L && job.leftMinor > 0L) "${money(job.paidMinor, code)} already paid" else null,
            askedLine(job),
        ).joinToString(" · "),
        onOpen = onOpen,
        buttons = when (job.stage) {
            SideJob.Stage.WORKING -> ({
                SmallButton(if (ticking) "Stop clock" else "Start clock", onClick = onClock)
                SmallButton("Handed over", filled = false) { actions.save(job.job.with(facts.stopped(System.currentTimeMillis())).copy(doneEpochDay = today())) }
                if (job.leftMinor > 0L || job.job.amountMinor == 0L) SmallButton("Got paid", filled = false) { actions.logPayment(job) }
            })
            SideJob.Stage.WAITING -> ({
                SmallButton("Got paid") { actions.logPayment(job) }
                SmallButton(if (facts.askedTimes > 0) "Remind again" else "Send a reminder", filled = false, onClick = onRemind)
            })
            SideJob.Stage.PAID -> null
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JobSheet(
    job: SideJob,
    money: (Long, String) -> String,
    now: Long,
    canAsk: Boolean,
    actions: SideIncomeActions,
    onDismiss: () -> Unit,
    onClock: () -> Unit,
    onRemind: () -> Unit,
    onAsk: () -> Unit,
    onEdit: () -> Unit,
) {
    val context = LocalContext.current
    val code = job.job.currency
    val facts = job.job.about
    val ticking = facts.clockSinceMillis != null
    var addingTime by remember { mutableStateOf(false) }
    // The entry sheet would open behind this one, so this closes first.
    EditorSheet(title(job.job), onDismiss) {
        val about = listOf(whoAndWhen(job), job.job.notes).filter { it.isNotBlank() }
        if (about.isNotEmpty()) {
            Text(about.joinToString("\n"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Surface(shape = RoundedCornerShape(20.dp), color = if (ticking) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(clockText(facts.minutesAt(now)), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold))
                    Text(job.hourlyMinor(now)?.let { "${money(it, code)} an hour" } ?: "Time on this job", style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { addingTime = true }, contentPadding = PaddingValues(0.dp)) { Text("Set the time") }
                }
                Button(onClick = onClock, shape = RoundedCornerShape(14.dp)) {
                    Icon(if (ticking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = null)
                    Text(if (ticking) "Stop" else "Start")
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Line("Agreed", money(job.job.amountMinor, code))
            Line("Paid so far", money(job.paidMinor, code))
            if (facts.tdsMinor > 0L) Line("Tax held back", money(facts.tdsMinor, code))
            if (job.leftMinor > 0L) Line("Still to come", money(job.leftMinor, code))
            if (job.costMinor > 0L) {
                Line("Costs", money(job.costMinor, code))
                Line("Earned after costs", money(job.profitMinor, code), strong = true)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (job.leftMinor > 0L || job.job.amountMinor == 0L) SmallButton("Got paid") { onDismiss(); actions.logPayment(job) }
            if (job.leftMinor > 0L) SmallButton("Send a reminder", onClick = onRemind)
            SmallButton("Send invoice") { InvoicePdf.send(context, job) }
            if (job.leftMinor > 0L && canAsk) SmallButton("Payment request", filled = false, onClick = onAsk)
            SmallButton("Add a cost", filled = false) { onDismiss(); actions.logCost(job) }
            SmallButton("Edit job", filled = false, onClick = onEdit)
        }
        askedLine(job)?.let { Text(it + if (facts.askedTimes > 1) ", ${facts.askedTimes} times so far" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Column {
            (job.payments + job.costs).sortedByDescending { it.dateEpochDay }.forEach { row ->
                val isIncome = row.type == TransactionType.INCOME
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Open") { onDismiss(); actions.openEntry(row) }.padding(vertical = 10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            row.description.ifBlank { row.categoryName ?: if (isIncome) "Payment" else "Cost" },
                            style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(dayText(row.dateEpochDay), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        (if (isIncome) "+" else "-") + money(row.amountMinor, code),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = if (isIncome) LocalTrackerColors.current.income else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
    if (addingTime) {
        var hours by remember { mutableStateOf("") }
        val value = hours.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..5000.0 }
        AlertDialog(
            onDismissRequest = { addingTime = false },
            title = { Text("Hours on this job") },
            text = { Field(hours, { hours = it }, "Hours in total", number = true, placeholder = "6.5") },
            confirmButton = {
                TextButton(enabled = value != null, onClick = {
                    val at = System.currentTimeMillis()
                    actions.note(job.job.with(facts.copy(workedMinutes = Math.round((value ?: 0.0) * 60), clockSinceMillis = facts.clockSinceMillis?.let { at })))
                    addingTime = false
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { addingTime = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Line(label: String, value: String, strong: Boolean = false) {
    val style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = style, modifier = Modifier.weight(1f))
        Text(value, style = style)
    }
}

@Composable
private fun JobEditor(
    start: SideJobEntity,
    onDismiss: () -> Unit,
    onSave: (SideJobEntity) -> Unit,
    onDelete: (() -> Unit)? = null,
    clients: List<String> = emptyList(),
) {
    var client by remember { mutableStateOf(start.client) }
    var work by remember { mutableStateOf(start.work) }
    var amount by remember { mutableStateOf(if (start.amountMinor == 0L) "" else MoneyFormat.formatPlainNumber(start.amountMinor)) }
    var due by remember { mutableStateOf(start.dueEpochDay) }
    var handedOver by remember { mutableStateOf(start.doneEpochDay != null) }
    var notes by remember { mutableStateOf(start.notes) }
    var tds by remember { mutableStateOf(start.about.tdsMinor.takeIf { it > 0L }?.let { MoneyFormat.formatPlainNumber(it) }.orEmpty()) }
    val amountMinor = parseMinor(amount)?.takeIf { it > 0L }

    EditorSheet(
        title = if (start.id == 0L) "Add a job" else "Edit job",
        onDismiss = onDismiss,
        canSave = client.isNotBlank() && amountMinor != null,
        onSave = {
            onSave(
                start.copy(
                    client = client.trim(), work = work.trim(), amountMinor = amountMinor ?: start.amountMinor, dueEpochDay = due,
                    doneEpochDay = if (handedOver) start.doneEpochDay ?: today() else null, notes = notes.trim(),
                ).with(start.about.copy(tdsMinor = parseMinor(tds) ?: 0L)),
            )
        },
        deleteLabel = "Archive", deleteTitle = "Move to the archive?", deleteIcon = Icons.Rounded.Archive, deleteDestructive = false,
        deleteNote = "It stops counting in what you've earned until you bring it back.",
        onDelete = onDelete,
    ) {
        Field(client, { client = it }, "Who it's for", capitals = KeyboardCapitalization.Words)
        if (clients.isNotEmpty()) Choices(clients, clients.firstOrNull { it.equals(client.trim(), ignoreCase = true) }, { it }) { client = it }
        Field(work, { work = it }, "What you're doing", placeholder = "Logo design")
        Field(amount, { amount = it }, "Agreed amount (${MoneyFormat.symbolFor(start.currency).trim()})", number = true)
        DayField("Payment due", due, quick = listOf("In a week" to 7L, "In 30 days" to 30L)) { due = it }
        Field(tds, { tds = it }, "Tax the client held back (TDS)", number = true, hint = "Comes off what they still owe you")
        Field(notes, { notes = it }, "Note", singleLine = false)
        OnOff("Handed over", handedOver) { handedOver = it }
    }
}
