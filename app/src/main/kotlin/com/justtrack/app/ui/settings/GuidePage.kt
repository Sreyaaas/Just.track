package com.justtrack.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Which builds a topic belongs to: both, only with [com.justtrack.app.Experiments] on, or only off. */
private enum class On { BOTH, NEW, OLD, PERSONAL }

/** One idea in a chapter: a short title, what it is, and how to do it. */
private class Topic(val title: String, val what: String, val how: List<String> = emptyList(), val on: On = On.BOTH) {
    val shown: Boolean get() = when (on) {
        On.BOTH -> true
        On.NEW -> com.justtrack.app.Experiments.ON
        On.OLD -> !com.justtrack.app.Experiments.ON
        On.PERSONAL -> com.justtrack.app.Experiments.PERSONAL
    }
}

private class Chapter(val title: String, val blurb: String, val icon: ImageVector, val tint: Long, allTopics: List<Topic>) {
    val topics: List<Topic> = allTopics.filter { it.shown }
}

private val chapters get() = allChapters.filter { it.topics.isNotEmpty() }

internal const val MOVING_CHAPTER = "Moving from another app"

private val allChapters = listOf(
    Chapter(
        "Start here", "The three things worth knowing first", Icons.Rounded.WavingHand, 0xFFFFB74D,
        listOf(
            Topic("Two buttons do most of it", "The red − on Home adds money you spent. The green + adds money that came in. Everything else is extra, there when you want it."),
            Topic("It all stays on your phone", "just.track has no internet permission. Nothing you type leaves your phone unless you send a backup or a trip yourself."),
            Topic("Can't find something?", "Settings has a search box at the top. Type a word like \"budget\" or \"lock\" and it jumps there."),
        ),
    ),
    Chapter(
        "Adding an expense", "Keypad, notes, categories and apps", Icons.Rounded.AddCircle, 0xFFEF5350,
        listOf(
            Topic("Sums on the keypad", "Type 120 + 45 × 2 or 850 ÷ 2. The answer is what gets saved.", listOf("Tap = to see the answer before saving.")),
            Topic("Notes that learn", "Write a note and the category is picked for you, going by what you chose before. Snack words like chips or samosa go to Snacks, if you have that category.", listOf("Tap another category any time to change it.")),
            Topic("Suggestions while you type", "Past notes show under the note field, with how often and how much. Scroll the list to see more.", listOf("Tap one to fill the note and its category.", "Typing something new? Tap the ^ arrow in the note field to hide the list. Tap it again to bring it back.")),
            Topic("Saved items", "Tap the bookmark in the note field to keep a name like \"Veg thali, Anand\". It stays at the top of suggestions."),
            Topic("Which app it went through", "For food, rides, groceries, shopping, travel and tech, app chips appear: Swiggy, Zomato, Uber, Rapido, Amazon, MakeMyTrip and more. The app's logo then shows next to the amount everywhere.", listOf("First say if it was online (Ordered online, Booked on an app, Bought online), then pick the app. Off shows Store, Auto, Bus or Metro.", "Choose which apps show in Settings → Home → Apps on expenses."), On.NEW),
            Topic("Paying with a card", "If you have cards, a small card chip sits above the keypad. Pick a credit card and the expense adds to what you owe on it. Write \"metro\" and your metro card is offered, and its balance goes down.", listOf("Tap the + on the metro chip to top it up.")),
            Topic("Another day or currency", "Tap Today to pick a date. Tap the currency to log something in dollars or euros on its own."),
            Topic("Helpful warnings", "If a note looks like something else, a hint appears: paying a friend back, a refund, or moving your own money. Each has a button that does it the right way, so nothing is counted twice. Close one with × if you don't need it.", on = On.NEW),
        ),
    ),
    Chapter(
        "Money in, transfers, refunds", "Keeping income honest", Icons.Rounded.SwapHoriz, 0xFF66BB6A,
        listOf(
            Topic("Income", "Salary, freelance, gifts: anything that's really new money. Use the green +."),
            Topic("Transfers", "Moving your own money isn't spending or earning: bank to wallet, ATM withdrawal, paying your credit card bill. Choose Transfer at the top of the entry, and pick from and to.", listOf("Write \"ATM\" or \"wallet top up\" on an expense and the app offers to make it a transfer.").filter { com.justtrack.app.Experiments.ON }),
            Topic("Refunds", "A refund lowers what you spent. It isn't income.", listOf("Add it as income with a note like \"Amazon refund\".", "Tap Take it off an expense and pick the purchase.", "The expense gets smaller and the money goes back to the account it came from."), On.NEW),
            Topic("Waiting for a refund", "In Bills → Trials & refunds, note a refund you're expecting. You'll get a nudge if it's late. When it comes, take it off the original expense the same way.", on = On.NEW),
            Topic("Waiting for a refund", "In Bills → Trials & refunds, note a refund you're expecting. You'll get a nudge if it's late. When it comes, tap it to log the money.", on = On.OLD),
            Topic("Undo", "Changed your mind about a refund? Undo it from the ⋮ menu in Bills within a day.", on = On.NEW),
        ),
    ),
    Chapter(
        "Home and the month", "The ring, the lists and your daily pace", Icons.Rounded.DonutLarge, 0xFF42A5F5,
        listOf(
            Topic("The ring", "The month by category. Swipe left or right for other months. Tap the middle to switch between spent and received."),
            Topic("Daily pace", "Set a monthly budget and the bar at the top shows what's left per day.", listOf("Tap the bar for a forecast, category budgets and anything unusual.")),
            Topic("Inside a category", "Tap a category to open it. You see each entry and, when some went through apps, how much went through each one.", on = On.NEW),
            Topic("Inside a category", "Tap a category to open it and see each of its entries, with its trend.", on = On.OLD),
            Topic("Five layouts", "Ring, pie with recent entries, bars, cards or a day-by-day list. Settings → Home."),
        ),
    ),
    Chapter(
        "Spend analysis", "Where the month is going", Icons.Rounded.BarChart, 0xFFAB47BC,
        listOf(
            Topic("Compared with you", "The chart icon on Home compares this month with the same days last month and your three-month average."),
            Topic("What changed", "Categories that went up or down the most. Tap one to see its entries."),
            Topic("Through apps", "How much went through Swiggy, Uber, Amazon and the rest this month.", on = On.NEW),
            Topic("Hours of work", "Add your income and hours in Settings and prices also show as time."),
        ),
    ),
    Chapter(
        "Splitting with friends", "Split, settle, pay back", Icons.Rounded.Group, 0xFF26A69A,
        listOf(
            Topic("Splitting a bill", "On an expense, turn on Split and pick friends. Split equally or set each share. Your spend is only your part once they pay you back."),
            Topic("A friend paid", "Mark who paid. Only your share counts as your spend, and it doesn't touch your accounts. Settle up shows that you owe them."),
            Topic("When they pay you back", "Settle up → their name → Settle. Pick where the money came in: your bank, cash, or that they paid your card. It's added to that account but never counted as income, because your spend already went down.", listOf("The app remembers where each friend usually sends money."), On.NEW),
            Topic("When they pay you back", "Settle up → their name → Settle. It comes off the original expense, so your spend goes down. It isn't counted as income.", on = On.OLD),
            Topic("When you pay them back", "Settle up → their name, or write \"paid Rahul\" on an expense and tap Pay back. Their bill becomes your own expense from that account: your spend stays the same and the debt clears.", on = On.NEW),
            Topic("Part payments and undo", "Settle one item, part of it, or everything. Anything from the last day can be undone from the recent list in Settle up."),
            Topic("Asking for money", "Show a UPI QR code or send a pay link. Your UPI app does the paying."),
            Topic("Every month", "Your half of the Wi-Fi can add itself on the same day each month."),
        ),
    ),
    Chapter(
        "Account history", "Every rupee in and out of one account", Icons.Rounded.AccountBalance, 0xFF00897B,
        listOf(
            Topic("Opening it", "Open the menu. Under your accounts, above Transfer, tap Account history. It opens on the account picked on Home.", listOf("Switch account with the chips along the top.")),
            Topic("Choosing dates", "Pick Today, This week, This month, 3 months, 6 months, 1 year or All time. Pick month and Pick day open a calendar. Custom asks for a start date, then an end date."),
            Topic("The summary card", "For the dates you chose: the balance at the end (or what's outstanding on a credit card), money that came in, what you spent, the net, money moved in and out, and the opening balance."),
            Topic("Moved is not spent", "Paying your credit card bill, ATM withdrawals and bank-to-wallet moves are your own money changing place. They show as Moved, in their own colour, and never count as spend or income anywhere in the app."),
            Topic("Like a bank statement", "Entries are grouped by day with that day's in and out. Each one shows its change and the balance right after it, so you can match it line by line with your bank app."),
            Topic("Finding one entry", "Search notes, amounts or the app used (\"swiggy\", \"450\"). Filter by In, Out or Moved, and by category. Tap any entry to open and edit it."),
        ),
    ),
    Chapter(
        "Trips", "Group spending, start to finish", Icons.Rounded.Flight, 0xFF29B6F6,
        listOf(
            Topic("Starting one", "Menu → Trips → New trip. Give it a name, the dates, and everyone going (just their first names, the way you'd say them).", listOf("While a trip is active, new expenses are tagged to it on their own.", "Tap Trip Tag on any expense to add or move it to a trip.")),
            Topic("You paid", "Add the expense as usual, turn on Split, and tick who it was for. Equal splits it evenly; Custom lets you type each share. Only your share counts as your spend; the rest is what friends owe you."),
            Topic("A friend paid", "Under Paid by, pick the friend. Everyone in the trip, you included, gets ticked so the bill is shared by all. Untick anyone it wasn't for.", listOf("Example: Airbnb ₹9,000 paid by Ryan, split 4 ways. Your share ₹2,250 is your spend. It doesn't touch your bank. Ryan is owed ₹6,750: ₹2,250 from each of the other three.", "If someone is left out, a line under the names says so. Leave them out only if it really wasn't theirs.")),
            Topic("Everyone's position", "The Members tab shows for each person: what they paid, their share, and whether they get money back or owe. It adds up across every bill in the trip."),
            Topic("Settling up", "Settle up shows the fewest payments that square everyone. Pay back or mark someone paid right there; part payments count. Anything from the last day can be undone."),
            Topic("One person carries the cash", "Open the trip and tap Trip cash. Say who carries it and what each person put in. Bills that person pays come off it, so you can see what's left.", listOf("Putting cash in isn't spending. Only your share of each bill is.", "Tap the card to see where it went, and untick a bill that was paid by UPI or card.", "On the last day, tap Hand back. It's filled in with what's left of each person's cash.", "Carrying it yourself? Turn on Multiple accounts and pay from an account called Trip cash, so your own cash stays apart.")),
            Topic("Two phones, four people", "Give each phone its own people, so no bill is logged twice. Friends without the app are looked after by one of you.", listOf("To log for someone else, tap the small people button above + and pick them under Who paid.", "A sync goes one way. Each night, send from one phone, then swap and send from the other.", "The trip total and the cash left should then match on both.")),
            Topic("The full trip guide", "Every step in detail, from setting up to the last day, is inside each trip: ⋮, then How to run a trip's money."),
            Topic("One phone keeps the trip", "The simplest way for a group: one person logs every bill on their phone, with who paid and who it was for. Others get copies from that phone."),
            Topic("Tap to sync", "Both phones open the trip. One taps Send, the other Receive, and you hold the phones together. It uses NFC, or Bluetooth when a phone has no NFC: then both show a code, and the sender taps Send once it matches. The receiver sees what's new, changed or deleted and picks what to take.", listOf("Their copy shows their share of each bill as their spend, and the same balances you see.", "Categories with other names are matched (Stay = Accommodation); new ones are added, so nothing comes in without a category.", "On the first receive, pick which name in the trip is you. Spell names the same on both phones.")),
            Topic("Send as a file", "Tap Send as a file. It goes through WhatsApp, Bluetooth or anything else, and opens straight into their trip."),
            Topic("Friends on iPhone", "They can't install the app, so keep their bills on your phone. Use Share summary to send the group a WhatsApp message with each person's share and who pays whom. When they pay, mark it in Settle up."),
            Topic("Bought for a trip", "Things bought before you go, like trekking shoes, aren't trip spending. On the expense, tap Trip Tag and choose Bought for it. They show in a small Bought for this trip row at the bottom of the trip, outside its total and split."),
            Topic("Adding older expenses", "Tag past finds expenses from the trip dates and adds them in one go."),
            Topic("Saving up", "Set a goal for a trip and see how much to put aside each day."),
        ),
    ),
    Chapter(
        "Cards", "Credit cards, metro cards and coupons", Icons.Rounded.CreditCard, 0xFF7E57C2,
        listOf(
            Topic("Credit cards", "Add a card with its limit, bill day and due day. Pick it on an expense and it adds to what you owe. The card shows what's outstanding, what's due and by when."),
            Topic("Paying the bill", "Pay bill (or a Transfer from your bank to the card) lowers the outstanding right away. It isn't spending: the purchases already were.", listOf("The app asks which bank it came from.")),
            Topic("Friends' shares on a card", "Open a card to see, since you last paid it, every split bill and who has paid back (✓) and who hasn't (⏳), and how much is truly yours.", on = On.NEW),
            Topic("Metro card", "Keep its balance. When you log Bus or Metro under Transport, the metro card is offered as an option; tick it if you used it, and the fare comes off.", listOf("Balance wrong? Type the real one and it's corrected.")),
            Topic("Top up from the QR on the card", "Open the metro card → Add top-up QR, and pick a photo of the QR on its back. From then on, Top up hands that QR to your UPI app: pick it from the gallery if asked, type the amount and pay. Come back, say how much went through, and the balance goes up.", listOf("When the balance runs low you get a nudge with a Top up button.")),
            Topic("Wallets and FASTag", "Keep their balances too. A top-up only moves your money; the rides and tolls are the spending."),
            Topic("Card numbers", "Optional. Locked on your phone and shown only after your fingerprint or screen lock. Never in backups."),
            Topic("Coupons", "Keep the code and last day, and get a reminder before it ends."),
        ),
    ),
    Chapter(
        "Metro", "Maps, trains and fares, with no internet", Icons.Rounded.Train, 0xFF3949AB,
        listOf(
            Topic("Turn it on", "Settings → Features → Metro. The map covers Bengaluru, Mumbai and Delhi, and you don't need a metro card for it."),
            Topic("Find a way", "Tap the station you start from, then the one you're going to. You see the fare, the time, where to change and every stop. Pick when you leave, or when you have to be there."),
            Topic("Next trains", "Worked out from first and last trains and how often they run. They're estimates, not live times, so leave a little room for the last train."),
            Topic("On an expense", "Log a metro ride and From and To appear. Type \"indiranagar to majestic\" in the note and both fill in, with what you usually pay."),
            Topic("On your home screen", "The Next metro widget shows your usual ride and when the next trains are due."),
        ),
    ),
    Chapter(
        "Tickets", "One wallet for journeys, stays and shows", Icons.Rounded.ConfirmationNumber, 0xFF00838F,
        listOf(
            Topic("Turn it on", "Settings → Features → Tickets."),
            Topic("Adding one", "Share a screenshot, PDF or email to just.track and pick Add to tickets. It's read on your phone, and you check it before it's saved."),
            Topic("On the day", "Open the ticket for its code, full screen and bright. A reminder comes before you have to leave."),
            Topic("On your home screen", "The Next ticket widget shows what's coming up. The booking number stays inside the app."),
        ),
    ),
    Chapter(
        "Investments", "SIPs, stocks, IPOs and what they're worth", Icons.Rounded.BarChart, 0xFF43A047,
        listOf(
            Topic("Adding one", "Menu → Investments → Add. Mutual fund, stock, FD, gold or anything else, with what you put in."),
            Topic("SIPs", "Set the amount and day. Each month it's logged from your bank as money moved into the investment, not spent."),
            Topic("IPOs", "Note an application, the money blocked, and whether you got it. Not allotted? The money goes back on its own."),
            Topic("What it's worth", "Update the current value any time. You see the gain or loss on each, and on everything together."),
        ),
    ),
    Chapter(
        "Watchlist", "Films, series, books, games, and subscriptions worth keeping", Icons.Rounded.Favorite, 0xFFE53935,
        listOf(
            Topic("Adding", "Share a link from Netflix, Prime, IMDb or anywhere and pick just.track, or type a title."),
            Topic("Watched, rated, outings", "Tick when done and rate it. Going to a cinema? Record the outing with theatre, seats and who came, and it's logged as an expense."),
            Topic("Is the subscription worth it?", "Each service shows what you watched on it against what it costs you."),
        ),
    ),
    Chapter(
        "Scan a bill and returns", "Less typing, nothing lost", Icons.AutoMirrored.Rounded.ReceiptLong, 0xFF6D4C41,
        listOf(
            Topic("Scan a bill", "On a new expense, tap the camera. Take or pick a photo of a bill; the total, date and shop are read on your phone (nothing is uploaded). Check and save."),
            Topic("Returns", "Sent something back? Mark the purchase as returned. You see what's waiting for a refund, and when it arrives it comes off the original expense."),
        ),
    ),
    Chapter(
        "Lists", "Shopping, chores and trip packing", Icons.Rounded.Group, 0xFF8E24AA,
        listOf(
            Topic("Making a list", "Menu → Lists. Add items, tick them off, pin a list to Home or a widget.", on = On.PERSONAL),
            Topic("Lists for a trip", "Link a list to a trip. Things bought for that trip show under Bought off the list.", on = On.PERSONAL),
            Topic("Reminders", "Give an item a date and get a nudge.", on = On.PERSONAL),
        ),
    ),
    Chapter(
        "Places", "Where you want to go and where you've been", Icons.Rounded.Flight, 0xFF00ACC1,
        listOf(
            Topic("Saving places", "Share a Google Maps or Instagram link and pick just.track, or add one by name.", on = On.PERSONAL),
            Topic("Been there", "Mark a visit, rate it, and link what you spent there.", on = On.PERSONAL),
        ),
    ),
    Chapter(
        "Side income", "Freelance and paid work", Icons.Rounded.SwapHoriz, 0xFF2E7D32,
        listOf(
            Topic("Jobs", "Add a job or client with the agreed amount. Link expenses to it to see what it really made.", on = On.PERSONAL),
            Topic("Who owes you", "Unpaid work shows with how late it is, and you get a nudge.", on = On.PERSONAL),
        ),
    ),
    Chapter(
        "Bills and subscriptions", "Rent, Wi-Fi, streaming, EMIs", Icons.AutoMirrored.Rounded.ReceiptLong, 0xFFFF7043,
        listOf(
            Topic("Adding one", "Name, amount and how often. Logos show for Netflix, Hotstar, YouTube and more.", listOf("Already paid this cycle? Choose Already paid and it's logged, with the next date moved on.")),
            Topic("Paying", "Pay logs the expense, links it to the bill and moves the due date. Paid bills show \"Paid this month\"."),
            Topic("Details", "Tap a bill to see its payments and dates. Edit and delete are in its ⋮ menu."),
            Topic("Deleting", "The app asks whether to delete its past payments too, or keep them as expenses."),
            Topic("Undo", "Paid or skipped by mistake? The ⋮ menu at the top has undo for the last day."),
            Topic("Trials and refunds", "A warning before a free trial charges you, and a nudge when a refund is late."),
        ),
    ),
    Chapter(
        "Wishlist", "Decide later, without the guilt", Icons.Rounded.Favorite, 0xFFEC407A,
        listOf(
            Topic("Adding", "Share a product link from Amazon, Flipkart or any shop and pick just.track. The shop's logo shows as you type its name."),
            Topic("Bought or skipped", "Bought asks whether to add the expense. Skipped adds the price to what you've kept."),
            Topic("Affording it", "Each item says when you could have it by, from what you usually keep in a month."),
        ),
    ),
    Chapter(
        "Saved chats", "AI chats worth going back to", Icons.Rounded.Forum, 0xFF8D6E63,
        listOf(
            Topic("Saving one", "Tap Share in ChatGPT, Claude, Gemini or another AI app and pick just.track. Or paste the link."),
            Topic("Going back", "Tap a chat to open it in its own app, or in your browser."),
            Topic("What's kept", "Only the link and what you write. just.track can't read the chat itself."),
        ),
    ),
    Chapter(
        "Making it yours", "Looks, privacy and what shows", Icons.Rounded.Palette, 0xFF5C6BC0,
        listOf(
            Topic("Looks", "16 themes, light or dark, and how many icons sit around the ring."),
            Topic("Hide and lock", "Hide every amount with one switch, and lock the app with your fingerprint or screen lock."),
            Topic("Only what you use", "Settings → Features has a switch for each part. Turning one off only hides it; nothing is deleted."),
            Topic("Widgets", "Hold your home screen, choose Widgets and look for just.track."),
        ),
    ),
    Chapter(
        MOVING_CHAPTER, "Bring years of data from Money Manager, Monefy or Wallet", Icons.Rounded.Backup, 0xFFF4574A,
        listOf(
            Topic("What comes across", "Every account with its balance, every income, expense and transfer, notes, and all your categories with their names and emoji, including your own. You see a summary before anything is added.", listOf(
                "Money Manager subcategories go under their main category, with the subcategory name at the start of the note",
                "Deleted entries are left out; card instalments come across month by month",
                "Two accounts with the same name stay separate",
            )),
            Topic("From Money Manager (Realbyte)", "Its backup file holds everything, so balances match to the paisa.", listOf(
                "In Money Manager tap More → Backup",
                "Tap Backup/restore on device → Data Backup, then Save. A file named like MM(17-12-26-…).mmbak goes into Downloads",
                "In just.track open Settings → Backup & import → Money Manager",
                "Pick the .mmbak file from Downloads, check the summary, tap Import now",
            )),
            Topic("From Monefy", "Monefy exports a CSV file.", listOf(
                "In Monefy open the menu → Settings → Export to file",
                "Save the CSV to your phone",
                "In just.track open Settings → Backup & import → Monefy and pick the file",
            )),
            Topic("From Wallet Manager", "Wallet Manager exports a CSV file.", listOf(
                "In Wallet Manager open Settings → Export CSV",
                "Save the CSV to your phone",
                "In just.track open Settings → Backup & import → Wallet Manager and pick the file",
            )),
            Topic("Before you import", "Clean restore replaces the entries already in just.track; turn it off to add to them instead. Make a just.track backup first if you have data you care about."),
            Topic("What doesn't come across", "Future repeating entries (add them as bills), budgets, and photos, which aren't inside the other app's file. The summary lists anything left out."),
        ),
    ),
    Chapter(
        "Backups and old data", "Keep a copy somewhere safe", Icons.Rounded.Backup, 0xFF78909C,
        listOf(
            Topic("Weekly backup", "A file in your Downloads folder every week. You can lock it with a password."),
            Topic("Bringing old data", "Coming from Money Manager, Monefy or Wallet Manager? See the chapter Moving from another app."),
            Topic("Taking it with you", "Export everything as JSON or CSV whenever you like."),
            Topic("Something wrong?", "Settings → Help & about → Report a bug. It fills in the details without your amounts, notes or names."),
        ),
    ),
)

/** Settings → Help: a guide to every part of the app, in short chapters. */
@Composable
fun GuidePage(startAt: String? = null, onClose: () -> Unit) {
    var open by remember { mutableStateOf(chapters.indexOfFirst { it.title == startAt }.takeIf { it >= 0 }) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            BackHandler { if (open != null) open = null else onClose() }
            AnimatedContent(
                targetState = open,
                transitionSpec = {
                    val forward = (targetState ?: -1) > (initialState ?: -1)
                    (slideInHorizontally { if (forward) it / 3 else -it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { if (forward) -it / 3 else it / 3 } + fadeOut())
                },
                label = "guide",
            ) { index ->
                if (index == null) Contents(onClose) { open = it } else ChapterView(index, onBack = { open = null }) { open = it }
            }
        }
    }
}

@Composable
private fun Contents(onClose: () -> Unit, onOpen: (Int) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("How to use just.track", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
            }
            Text(
                "${chapters.size} short chapters. Read the first one, then dip into whatever you use.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        itemsIndexed(chapters) { i, chapter ->
            Surface(onClick = { onOpen(i) }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
                    Badge(chapter)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${i + 1}. ${chapter.title}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                        Text(chapter.blurb, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("${chapter.topics.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ChapterView(index: Int, onBack: () -> Unit, onGo: (Int) -> Unit) {
    val chapter = chapters[index]
    val tint = Color(chapter.tint)
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "All chapters") }
            Text("Chapter ${index + 1} of ${chapters.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinearProgressIndicator(
            progress = { (index + 1f) / chapters.size },
            color = tint,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            gapSize = 0.dp,
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(4.dp).clip(RoundedCornerShape(2.dp)),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Badge(chapter, 52)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(chapter.title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                    Text(chapter.blurb, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            chapter.topics.forEach { topic ->
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(topic.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = tint)
                        Text(topic.what, style = MaterialTheme.typography.bodyMedium)
                        topic.how.forEachIndexed { i, step ->
                            Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(top = 2.dp)) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(20.dp).clip(CircleShape).background(tint.copy(alpha = 0.18f))) {
                                    Text(if (topic.how.size > 1) "${i + 1}" else "›", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = tint)
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(step, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            if (index > 0) {
                OutlinedButton(onClick = { onGo(index - 1) }, modifier = Modifier.weight(1f)) { Text("Back", maxLines = 1) }
            }
            if (index < chapters.lastIndex) {
                FilledTonalButton(onClick = { onGo(index + 1) }, modifier = Modifier.weight(1f)) {
                    Text(chapters[index + 1].title, maxLines = 1)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            } else {
                FilledTonalButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Done") }
            }
        }
    }
}

@Composable
private fun Badge(chapter: Chapter, size: Int = 44) {
    val tint = Color(chapter.tint)
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size.dp).clip(CircleShape).background(tint.copy(alpha = 0.18f))) {
        Icon(chapter.icon, contentDescription = null, tint = tint, modifier = Modifier.size((size / 2).dp))
    }
}
