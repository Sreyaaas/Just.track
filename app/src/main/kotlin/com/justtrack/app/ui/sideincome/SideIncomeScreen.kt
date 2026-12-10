package com.justtrack.app.ui.sideincome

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
import com.justtrack.app.ui.sections.Headline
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

private enum class Tab(val label: String) { JOBS("Jobs"), CLIENTS("By client"), YEARS("By year") }

/** What the page can do with a job. Payments and costs are ordinary entries, so they go through the entry sheet. */
class SideIncomeActions(
    val save: (SideJobEntity) -> Unit,
    val delete: (SideJobEntity) -> Unit,
    val logPayment: (SideJob) -> Unit,
    val logCost: (SideJob) -> Unit,
    val openEntry: (TransactionDetailRow) -> Unit,
)

@Composable
fun SideIncomeScreen(
    jobs: List<SideJobEntity>,
    transactions: List<TransactionDetailRow>,
    currency: String,
    onBack: () -> Unit,
    actions: SideIncomeActions,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.JOBS) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editing by remember { mutableStateOf<SideJobEntity?>(null) }
    var asking by remember { mutableStateOf<SideJob?>(null) }
    val masked = LocalPrivacyBlur.current
    val canAskForPayment = PaymentStore.enabled(LocalContext.current)
    val all = remember(jobs, transactions) { SideJobs.build(jobs, transactions) }
    val inCurrency = all.filter { it.job.currency.equals(currency, ignoreCase = true) }
    val money: (Long, String) -> String = { minor, code -> MoneyFormat.format(minor, code, masked = masked) }

    SectionPage("Side income", onBack, "Add job", { adding = true }) {
        if (all.isEmpty()) {
            item {
                EmptyNote(
                    Icons.Rounded.Work, "No jobs yet",
                    "Note who it's for, what it is and what you'll be paid. Payments are logged as income, costs come off, and you can ask for the money from here.",
                )
            }
            return@SectionPage
        }
        item {
            val year = LocalDate.now().year.toString()
            val earned = SideJobs.byYear(inCurrency).firstOrNull { it.label == year }
            val waiting = inCurrency.filter { it.stage == SideJob.Stage.WAITING }.sumOf { it.leftMinor }
            val working = inCurrency.filter { it.stage == SideJob.Stage.WORKING }.sumOf { it.leftMinor }
            Headline(
                "Earned in $year", money(earned?.profitMinor ?: 0L, currency),
                listOfNotNull(
                    earned?.takeIf { it.costMinor > 0L }?.let { "${money(it.paidMinor, currency)} paid, ${money(it.costMinor, currency)} in costs" },
                    waiting.takeIf { it > 0L }?.let { "${money(it, currency)} waiting to be paid" },
                    working.takeIf { it > 0L }?.let { "${money(it, currency)} from work in hand" },
                ),
            )
        }
        item { Choices(Tab.entries, tab, { it.label }) { tab = it } }
        when (tab) {
            Tab.JOBS -> {
                fun group(title: String, list: List<SideJob>) {
                    if (list.isEmpty()) return
                    item(key = title) { GroupTitle(title) }
                    items(list, key = { it.job.id }) { job ->
                        JobRow(job, money, canAskForPayment, actions, onAsk = { asking = job }, onOpen = { openId = job.job.id })
                    }
                }
                val soonest = compareBy<SideJob> { it.job.dueEpochDay ?: Long.MAX_VALUE }
                group("Waiting for payment", all.filter { it.stage == SideJob.Stage.WAITING }.sortedWith(soonest))
                group("Working on", all.filter { it.stage == SideJob.Stage.WORKING }.sortedWith(soonest))
                group("Paid", all.filter { it.stage == SideJob.Stage.PAID }.sortedByDescending { job -> job.payments.maxOfOrNull { it.dateEpochDay } ?: 0L })
            }
            Tab.CLIENTS -> earnedRows(SideJobs.byClient(inCurrency), currency, money)
            Tab.YEARS -> earnedRows(SideJobs.byYear(inCurrency), currency, money)
        }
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
            opened, money, canAskForPayment, actions,
            onDismiss = { openId = null },
            onAsk = { openId = null; asking = opened },
            onEdit = { editing = opened.job },
        )
        adding -> JobEditor(
            SideJobEntity(client = "", amountMinor = 0L, currency = currency),
            onDismiss = { adding = false },
            onSave = { actions.save(it); adding = false },
            clients = all.map { it.job.client.trim() }.distinctBy { it.lowercase() },
        )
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

private fun LazyListScope.earnedRows(rows: List<SideJobs.Earned>, currency: String, money: (Long, String) -> String) {
    if (rows.isEmpty()) item { EmptyNote(Icons.Rounded.Work, "Nothing yet", "This fills in once the first payment is logged.") }
    items(rows, key = { it.label }) { row ->
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(row.label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                    if (row.costMinor > 0L) {
                        Text(
                            "${money(row.paidMinor, currency)} paid, ${money(row.costMinor, currency)} in costs",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(money(row.profitMinor, currency), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            }
        }
    }
}

private fun title(job: SideJobEntity) = job.work.ifBlank { job.client }

private fun whoAndWhen(job: SideJob): String {
    val due = job.job.dueEpochDay?.takeIf { job.leftMinor > 0L }?.let { if (job.isLate(today())) "was due ${dayText(it)}" else "due ${dayText(it)}" }
    return listOfNotNull(job.job.client.takeIf { job.job.work.isNotBlank() }, due).joinToString(" · ").replaceFirstChar { it.uppercase() }
}

@Composable
private fun JobRow(job: SideJob, money: (Long, String) -> String, canAsk: Boolean, actions: SideIncomeActions, onAsk: () -> Unit, onOpen: () -> Unit) {
    val code = job.job.currency
    ItemCard(
        icon = when (job.stage) {
            SideJob.Stage.WORKING -> Icons.Rounded.Work
            SideJob.Stage.WAITING -> Icons.Rounded.HourglassBottom
            SideJob.Stage.PAID -> Icons.Rounded.CheckCircle
        },
        title = title(job.job),
        subtitle = whoAndWhen(job),
        trailing = money(job.job.amountMinor, code),
        urgent = job.stage == SideJob.Stage.WAITING && job.isLate(today()),
        about = listOfNotNull(
            if (job.paidMinor > 0L && job.leftMinor > 0L) "${money(job.paidMinor, code)} paid, ${money(job.leftMinor, code)} to go" else null,
            if (job.costMinor > 0L) "${money(job.costMinor, code)} in costs" else null,
        ).joinToString(" · "),
        onOpen = onOpen,
        buttons = when (job.stage) {
            SideJob.Stage.WORKING -> ({
                SmallButton("Handed over") { actions.save(job.job.copy(doneEpochDay = today())) }
                SmallButton("Got paid", filled = false) { actions.logPayment(job) }
            })
            SideJob.Stage.WAITING -> ({
                SmallButton("Got paid") { actions.logPayment(job) }
                if (canAsk) SmallButton("Ask for it", filled = false, onClick = onAsk)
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
    canAsk: Boolean,
    actions: SideIncomeActions,
    onDismiss: () -> Unit,
    onAsk: () -> Unit,
    onEdit: () -> Unit,
) {
    val code = job.job.currency
    // The entry sheet would open behind this one, so this closes first.
    EditorSheet(title(job.job), onDismiss) {
        val about = listOf(whoAndWhen(job), job.job.notes).filter { it.isNotBlank() }
        if (about.isNotEmpty()) {
            Text(about.joinToString("\n"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Line("Agreed", money(job.job.amountMinor, code))
            Line("Paid so far", money(job.paidMinor, code))
            if (job.leftMinor > 0L) Line("Still to come", money(job.leftMinor, code))
            if (job.costMinor > 0L) {
                Line("Costs", money(job.costMinor, code))
                Line("Earned after costs", money(job.profitMinor, code), strong = true)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (job.leftMinor > 0L) SmallButton("Got paid") { onDismiss(); actions.logPayment(job) }
            if (job.leftMinor > 0L && canAsk) SmallButton("Ask for it", onClick = onAsk)
            SmallButton("Add a cost") { onDismiss(); actions.logCost(job) }
            SmallButton("Edit job", filled = false, onClick = onEdit)
        }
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
                ),
            )
        },
        deleteNote = "The payments and costs you logged for it stay in your records.",
        onDelete = onDelete,
    ) {
        Field(client, { client = it }, "Who it's for", capitals = KeyboardCapitalization.Words)
        if (clients.isNotEmpty()) Choices(clients, clients.firstOrNull { it.equals(client.trim(), ignoreCase = true) }, { it }) { client = it }
        Field(work, { work = it }, "What you're doing", placeholder = "Logo design")
        Field(amount, { amount = it }, "Agreed amount (${MoneyFormat.symbolFor(start.currency).trim()})", number = true)
        DayField("Payment due", due, quick = listOf("In a week" to 7L, "In 30 days" to 30L)) { due = it }
        Field(notes, { notes = it }, "Note", singleLine = false)
        OnOff("Handed over", handedOver) { handedOver = it }
    }
}
