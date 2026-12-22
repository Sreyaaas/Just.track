package com.justtrack.app.ui.sideincome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.SideJobEntity
import com.justtrack.app.domain.JobAi
import com.justtrack.app.ui.sections.AskAi
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** What this year brought in, with a bar for each month. */
@Composable
internal fun EarnedCard(year: Int, earned: Long, months: List<Long>, money: (Long) -> String) {
    val most = months.max().coerceAtLeast(1L)
    val now = LocalDate.now().monthValue - 1
    Surface(shape = RoundedCornerShape(28.dp), color = Color(0xFF0B3D2E), contentColor = Color.White, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column {
                Text("Earned on the side in $year", style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = 0.85f))
                Text(money(earned), style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold), maxLines = 1)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth().height(84.dp).clearAndSetSemantics {}) {
                months.forEachIndexed { i, value ->
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                            Box(
                                Modifier.fillMaxWidth().fillMaxHeight((value.toFloat() / most).coerceIn(0.05f, 1f)).clip(RoundedCornerShape(5.dp))
                                    .background(if (value <= 0L) Color.White.copy(alpha = 0.18f) else if (i == now) Color(0xFFFFC928) else Color(0xFF4CD79B)),
                            )
                        }
                        Text("JFMAMJJASOND"[i].toString(), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = if (i == now) 1f else 0.7f), textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
internal fun Tile(label: String, value: String, about: String, modifier: Modifier = Modifier, bad: Boolean = false, onClick: (() -> Unit)? = null) {
    val colors = LocalTrackerColors.current
    Surface(
        onClick = onClick ?: {}, enabled = onClick != null,
        shape = RoundedCornerShape(20.dp), color = if (bad) colors.expenseContainer else MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.fillMaxHeight(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = if (bad) colors.expense else MaterialTheme.colorScheme.onSurface, maxLines = 1)
            Text(about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One line, read as you type. */
@Composable
internal fun QuickJob(currency: String, clients: List<String>, money: (Long, String) -> String, onAdd: (SideJobEntity) -> Unit) {
    var typed by rememberSaveable { mutableStateOf("") }
    val job = remember(typed) { JobAi.quick(typed, today(), currency, clients) }
    fun add() { job?.let { onAdd(it); typed = "" } }
    OutlinedTextField(
        value = typed,
        onValueChange = { typed = it },
        placeholder = { Text("Logo for Asha 8000 due Friday") },
        supportingText = if (typed.isBlank()) null else ({
            Text(
                job?.let { j -> listOfNotNull(j.work.ifBlank { null }, "for ${j.client}", money(j.amountMinor, j.currency), j.dueEpochDay?.let { "due ${dayText(it)}" }).joinToString(" · ") }
                    ?: "Add the amount too",
            )
        }),
        trailingIcon = { IconButton(enabled = job != null, onClick = ::add) { Icon(Icons.Rounded.Add, contentDescription = "Add job") } },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { add() }),
        shape = RoundedCornerShape(20.dp),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** A client's messages in, jobs out. */
@Composable
internal fun ChatJobsSheet(currency: String, money: (Long, String) -> String, onDismiss: () -> Unit, onSave: (List<SideJobEntity>) -> Unit) {
    var chat by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf(emptyList<SideJobEntity>()) }
    var note by remember { mutableStateOf<String?>(null) }
    EditorSheet(if (found.isEmpty()) "Add from a client chat" else "Found ${found.size} ${if (found.size == 1) "job" else "jobs"}", onDismiss) {
        if (found.isEmpty()) {
            Field(chat, { chat = it }, "Paste the messages", singleLine = false)
            Text("The chat goes to the AI you pick, so leave out anything private.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AskAi(
                prompt = { JobAi.chatPrompt(chat, LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)) },
                enabled = chat.isNotBlank(), note = note,
            ) { answer ->
                found = JobAi.read(answer, currency)
                note = if (found.isEmpty()) "No jobs in what you copied. Copy the AI's whole answer and try again" else null
            }
        } else {
            found.forEach { job ->
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(job.work.ifBlank { job.client }, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                        Text(
                            listOfNotNull(job.client, if (job.amountMinor > 0L) money(job.amountMinor, job.currency) else "No amount given", job.dueEpochDay?.let { "due ${dayText(it)}" }).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (job.notes.isNotBlank()) Text(job.notes, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            // A job with no amount would count as paid, so it waits until there is one.
            val ready = found.filter { it.amountMinor > 0L }
            if (ready.size < found.size) Text("Jobs with no amount aren't saved. Add those once you've agreed a price.", style = MaterialTheme.typography.bodySmall)
            Button(enabled = ready.isNotEmpty(), onClick = { onSave(ready) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Text(if (ready.size == 1) "Add this job" else "Add ${ready.size} jobs")
            }
        }
    }
}

@Composable
internal fun PriceSheet(hourly: String?, currency: String, onDismiss: () -> Unit) {
    var work by rememberSaveable { mutableStateOf("") }
    EditorSheet("What should I charge?", onDismiss) {
        Field(work, { work = it }, "The job", singleLine = false, placeholder = "Menu and logo for a café, three options, two weeks")
        FieldLabel(if (hourly != null) "Your real rate of $hourly an hour goes in too" else "Time a job or two and your real hourly rate goes in as well")
        AskAi(prompt = { JobAi.quotePrompt(work, hourly, currency) }, enabled = work.isNotBlank(), toast = "The question's in. Send it to get three prices and a message for the client")
    }
}
