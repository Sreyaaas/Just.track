package com.justtrack.app.ui.trips

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** One thing to do: a heading, a line on it, and the steps in order. */
private class How(val title: String, val about: String = "", val steps: List<String> = emptyList())

private class Part(val title: String, val sum: String, val hows: List<How>)

private val parts = listOf(
    Part("The short version", "Four habits that keep it right", listOf(
        How("Every day", steps = listOf(
            "Log each bill when it's paid: who paid, and who it was for.",
            "If one person carries everyone's cash, add it under Trip cash. The card shows what should be left.",
            "Each night, count the cash against the card and sync the phones that have the app.",
            "On the last day, hand back the cash that's left, then settle what remains in Members.",
        )),
    )),
    Part("Before you leave", "Ten minutes, once", listOf(
        How("Set the trip up on one phone", steps = listOf(
            "Add everyone going, with or without the app. Friends on iPhone are added the same way.",
            "Keep names short and spelled one way. \"Ryan\" and \"Ryan D\" count as two people. To join them: Members, ⋮ on the person, Rename.",
            "Tap Activate at the top, so new expenses go to this trip on their own.",
        )),
        How("Get the other Android phone in", steps = listOf(
            "Put the same, latest version of just.track on both phones.",
            "On the phone with the trip: ⋮, then Tap to sync, or Send update to send it as a file.",
            "On the other phone, pick which name in the trip is yours. This matters: it decides which bills are \"you\".",
            "Do this before you leave, so you aren't sorting it out on a bus.",
        )),
    )),
    Part("Four people, two phones", "Who logs what, so nothing is in twice", listOf(
        How("Give each phone its own people", "Say you and Ryan have the app, and Asha and Ravi are on iPhone.", listOf(
            "You log what you pay and what Asha pays. Ryan logs what he pays and what Ravi pays.",
            "Whoever carries the trip cash logs everything paid from it, whoever it was for.",
            "Never log a bill the other phone looks after. Tell each other instead; it arrives when you sync.",
        )),
        How("Or let one phone do all of it", "Simplest when you're always together. One person logs every bill and the other only receives, to have a copy."),
        How("Logging for someone without the app", steps = listOf(
            "Open the trip and tap the small people button above +.",
            "Choose A bill, type the amount and what it was for.",
            "Under Who paid, pick them, and unpick anyone who didn't pay.",
            "Under Who it was for, set 0 parts for anyone who wasn't in it.",
            "Save. It counts for them, and only your own part counts as your spending.",
        )),
        How("Keeping them in the loop", steps = listOf(
            "⋮, then Share summary: a message for the group with everyone's share, who pays whom, and the trip cash.",
            "Only the money? People, then Share on Settle up: just who pays whom, in a simple or a funny message.",
            "Members, ⋮ on a person, then Send them their share: just their part.",
        )),
    )),
    Part("Trip cash", "One person carries it and pays for everyone", listOf(
        How("Put the cash in", steps = listOf(
            "On Overview, tap Trip cash, or Add cash if there's some already.",
            "Pick who carries it.",
            "Pick who put in and type how much each. Turn on Different amounts if it wasn't the same.",
            "Include the person carrying it, for their own part. Otherwise the card shows too little left.",
        )),
        How("Spend it", steps = listOf(
            "Log each bill with the person carrying the cash as the payer. If that's you, use + as usual and split it.",
            "It comes off the cash by itself. Tap the card to see every bill.",
            "Paid by UPI or card instead? Tap the card and untick that bill. It's still split the same.",
        )),
        How("An example", "Four people put in ₹5,000 each, so Ryan carries ₹20,000. He pays ₹8,000 for a stay for everyone.", listOf(
            "The card shows ₹12,000 left.",
            "Each person's share is ₹2,000. That's your spending, not the ₹5,000 you handed over.",
            "If nothing else is owed, Settle up shows Ryan owes each of the others ₹3,000. That's their part of the cash he still has, and it shrinks with each bill.",
        )),
        How("Running low", "Collect more and tap Add cash. It adds to what's there. The same if someone takes out more at an ATM."),
        How("The count is off", steps = listOf(
            "Less cash than the card says: a bill is missing. If nobody remembers it, log one called Small things, paid by the carrier, for everyone.",
            "More cash than the card says: a bill paid by UPI is still ticked, or someone's cash wasn't added.",
        )),
        How("Something for one person only", "Log it with the carrier as the payer, and only that person under Who it was for. It comes off the cash and out of their part."),
    )),
    Part("Keep it apart from your own money", "When trip cash isn't your usual cash", listOf(
        How("If a friend carries it", "Handing over cash isn't spending, so it doesn't change your account balances. To have your balances show it, turn on Multiple accounts in Settings, then:", listOf(
            "Add an account called Trip cash with ₹0.",
            "Make a Transfer from your bank or Cash to it, for what you handed over.",
            "At the end, Transfer what you got back to where it went. Then edit the account and set its balance to ₹0.",
        )),
        How("If you carry it", steps = listOf(
            "Turn on Multiple accounts in Settings.",
            "Add an account called Trip cash. Set its balance to what your friends gave you, without your own part.",
            "Make a Transfer from your bank or Cash to it, for your own part. A transfer isn't spending.",
            "Pay each trip bill from that account. Its balance then matches the cash in your hand, and your own cash stays as it is.",
            "If friends add more later, edit the account and raise its balance by that much.",
            "At the end, Transfer your part back and set the balance to ₹0.",
        )),
    )),
    Part("Logging any kind of bill", "Which button for what", listOf(
        How("You paid", "Tap +, type the amount, turn on the split and pick who it was for."),
        How("Someone else paid", "Tap the small people button, then A bill, and pick them under Who paid."),
        How("Two people paid one bill", "People button, A bill, pick both under Who paid and type what each put in."),
        How("Not everyone was in it", "Set 0 parts for whoever wasn't. A couple paying together takes 2 parts."),
        How("Everyone had different things", "Turn on Type exact amounts and type each person's."),
        How("Someone lent someone money", "People button, then Gave money. It isn't a bill. It only changes who owes whom."),
        How("You forgot a day", "Open the people button, then From the group chat. Paste the chat into an AI app you use and its answer comes back as bills to check."),
    )),
    Part("Syncing the two phones", "Both ways, once a night", listOf(
        How("Send, then swap", "A sync goes one way: the receiver gets the sender's trip. For both phones to match, do it twice.", listOf(
            "Phone A: open the trip, ⋮, Tap to sync, Send. Phone B: the same, but Receive. Hold them back to back.",
            "Phone B sees what's new, changed or deleted. Check it and tap Add.",
            "Now swap: B sends and A receives.",
            "Check that the trip total and the trip cash left are the same on both.",
        )),
        How("It won't tap", steps = listOf(
            "No NFC? Turn on Bluetooth on both phones. Send only if both show the same code.",
            "Still nothing? Use Send as a file and share it any way you like. It opens straight into the trip.",
        )),
        How("What the marks mean", steps = listOf(
            "Maybe already here: the same amount on the same day. Likely one bill logged on both phones. Leave it unticked if so.",
            "Changed: the other phone has a different version. If it's a bill you paid, it's never ticked for you.",
            "Deleted: they removed it. Tick it to remove yours too.",
        )),
        How("Took in the wrong thing?", "⋮, then Undo last sync. It works for a week and leaves what you changed since."),
    )),
    Part("Fixing mistakes", "Nothing is stuck", listOf(
        How("A wrong bill", "Expenses, tap the bill, then Edit. Fix it on the phone that logged it, then sync."),
        How("Cash added wrong", "Tap the Trip cash card, then × next to it, and add it again."),
        How("A payment marked by mistake", "Members, under Settle up, × next to the payment."),
        How("The two phones don't match", steps = listOf(
            "Sync both ways once more, and look at what was left unticked.",
            "Still off? Compare Expenses on both. It's nearly always one bill in twice, or a name spelled two ways.",
        )),
    )),
    Part("The last day", "Hand back, then settle", listOf(
        How("In this order", steps = listOf(
            "Log the last bills and sync both ways.",
            "Trip cash, then Hand back. It's filled in with what's left of each person's cash, the carrier's too.",
            "Members, then Settle up: the few payments still left, if any. Tap Mark paid as each one happens.",
            "Sync once more, and send the summary to the group.",
        )),
        How("If someone leaves early", "Members, then ⋮ on them, then Left early. New bills leave them out. What they shared before stays."),
    )),
)

/** Everything about running a trip's money, step by step. Parts open one at a time, so it's short to look at. */
@Composable
internal fun TripGuide(onClose: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(0) }
    val cs = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(color = cs.background, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Running a trip's money", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                        IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                    }
                }
                items(parts, key = { it.title }) { part ->
                    val i = parts.indexOf(part)
                    val on = open == i
                    Surface(shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClickLabel = if (on) "Close" else "Open") { open = if (on) -1 else i }.padding(16.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(part.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                    Text(part.sum, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                                }
                                Icon(if (on) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, tint = cs.onSurfaceVariant)
                            }
                            AnimatedVisibility(on) {
                                Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 18.dp)) { part.hows.forEach { HowTo(it) } }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HowTo(how: How) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(how.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = cs.primary)
        if (how.about.isNotEmpty()) Text(how.about, style = MaterialTheme.typography.bodyMedium)
        how.steps.forEachIndexed { i, step ->
            Row(verticalAlignment = Alignment.Top) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(22.dp).clip(CircleShape).background(cs.primary.copy(alpha = 0.16f))) {
                    Text("${i + 1}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = cs.primary)
                }
                Text(step, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(start = 10.dp))
            }
        }
    }
}
