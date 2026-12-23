package com.justtrack.app

import com.justtrack.app.domain.inCurrency
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import com.justtrack.app.data.local.Feature
import com.justtrack.app.ui.components.LocalWindowLayout
import com.justtrack.app.ui.components.ReadableWidthPage
import com.justtrack.app.ui.components.WindowLayout
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.ui.CategoryInsightsData
import com.justtrack.app.ui.TrackerViewModel
import com.justtrack.app.ui.entry.QuickEntrySheet
import com.justtrack.app.ui.home.HomeScreen
import com.justtrack.app.ui.insights.AnalyticsScreen
import com.justtrack.app.ui.insights.CategoryInsightsSheet
import com.justtrack.app.ui.insights.SettleUpScreen
import com.justtrack.app.ui.investments.InvestmentsScreen
import com.justtrack.app.ui.settings.SettingsAndImportScreen
import com.justtrack.app.ui.subscriptions.SubscriptionsScreen
import com.justtrack.app.data.local.UndoKind
import com.justtrack.app.ui.theme.LocalAnimationsEnabled
import com.justtrack.app.ui.trips.TripDetailScreen
import com.justtrack.app.ui.trips.TripsScreen
import com.justtrack.app.ui.chats.SavedChatsScreen
import com.justtrack.app.ui.wishlist.WishlistScreen
import kotlinx.coroutines.launch
import com.justtrack.app.ui.cards.CardsForExpense
import com.justtrack.app.ui.cards.CardsScreen
import com.justtrack.app.ui.places.PlaceActions
import com.justtrack.app.ui.places.PlacesScreen
import com.justtrack.app.ui.sections.SHARE_TO
import com.justtrack.app.ui.sections.SectionsViewModel
import com.justtrack.app.ui.sections.SharedItemSheet
import com.justtrack.app.ui.sideincome.SideIncomeActions
import com.justtrack.app.ui.sideincome.SideIncomeScreen
import com.justtrack.app.ui.watchlist.WatchlistScreen

private fun pageOf(feature: Feature): androidx.navigation3.runtime.NavKey = when (feature) {
    Feature.TRIPS -> Trips
    Feature.SETTLE_UP -> SettleUp
    Feature.BILLS -> Subscriptions
    Feature.CARDS -> CardsAndCoupons
    Feature.WISHLIST -> Wishlist
    Feature.INVESTMENTS -> Investments
    Feature.CHATS -> SavedChats
    Feature.PLACES -> PlacesPage
    Feature.LISTS -> ListsPage
    Feature.SIDE_INCOME -> SideIncome
    Feature.WATCHLIST -> WatchlistPage
    Feature.TICKETS -> TicketsPage
    Feature.ON_ME -> OnMePage
    Feature.METRO -> MetroPage("")
    Feature.TRENDS -> Main
}

@android.annotation.SuppressLint("UnusedMaterial3ScaffoldPaddingParameter") // Each page keeps its own insets.
@Composable
fun MainNavigation(viewModel: TrackerViewModel, sections: SectionsViewModel) {
    val backStack = rememberNavBackStack(Main)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val globalSearchQuery by viewModel.globalSearchQuery.collectAsStateWithLifecycle()
    val autoBackupLocked by viewModel.autoBackupLocked.collectAsStateWithLifecycle()
    val globalSearchResults by viewModel.globalSearchResults.collectAsStateWithLifecycle()
    val allTransactionsForAnalysis by viewModel.allTransactionsForAnalysis.collectAsStateWithLifecycle()
    // A booking mail shared to the app opens the tickets wallet.
    LaunchedEffect(com.justtrack.app.ui.tickets.TicketsTarget.incoming, com.justtrack.app.ui.tickets.TicketsTarget.incomingFile) {
        val waiting = com.justtrack.app.ui.tickets.TicketsTarget.incoming != null || com.justtrack.app.ui.tickets.TicketsTarget.incomingFile != null
        if (waiting && backStack.lastOrNull() != TicketsPage) backStack.add(TicketsPage)
    }
    // A gift card shared to the app opens Cards & coupons pre-filled.
    LaunchedEffect(com.justtrack.app.ui.cards.CardsTarget.incomingText) {
        if (com.justtrack.app.ui.cards.CardsTarget.incomingText != null && backStack.lastOrNull() != CardsAndCoupons) {
            backStack.add(CardsAndCoupons)
        }
    }
    val viaContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        com.justtrack.app.ui.components.SpendVia.loadOrder(viaContext)
        com.justtrack.app.ui.settings.MenuOrder.load(viaContext)
    }
    LaunchedEffect(uiState.preferences.customVia) {
        com.justtrack.app.ui.components.SpendVia.custom = uiState.preferences.customVia
            .mapNotNull { id -> id.split("|", limit = 2).takeIf { it.size == 2 }?.let { (g, n) -> com.justtrack.app.ui.components.ViaGroup.entries.firstOrNull { it.name == g }?.let { it to n } } }
            .groupBy({ it.first }, { it.second })
    }
    val trips by viewModel.trips.collectAsStateWithLifecycle()
    val tripExtras by viewModel.tripExtras.collectAsStateWithLifecycle()
    // Archived trips keep counting in Settle up, but show nowhere else.
    val liveTrips = remember(trips, tripExtras.archived) { trips.filterNot { tripExtras.isArchived(it.tripName) } }
    val monthlyPace by viewModel.monthlyPace.collectAsStateWithLifecycle()
    val monthInsights by viewModel.monthInsights.collectAsStateWithLifecycle()
    val sheetInsights by viewModel.sheetInsights.collectAsStateWithLifecycle()
    val investments by viewModel.investments.collectAsStateWithLifecycle()
    val investmentMoves by viewModel.investmentMoves.collectAsStateWithLifecycle()
    val wishlistItems by viewModel.wishlistItems.collectAsStateWithLifecycle()
    val pendingSharedWishlist by viewModel.pendingSharedWishlist.collectAsStateWithLifecycle()
    val pendingTripImport by viewModel.pendingTripImport.collectAsStateWithLifecycle()
    val lastTripSync by viewModel.lastTripSync.collectAsStateWithLifecycle()
    val catchUp by viewModel.catchUp.collectAsStateWithLifecycle()
    val recurringIous by viewModel.recurringIous.collectAsStateWithLifecycle()
    val giftPools by viewModel.giftPools.collectAsStateWithLifecycle()
    val settleUpPeople by viewModel.settleUpPeople.collectAsStateWithLifecycle()
    val onMeItems by remember { com.justtrack.app.ui.onme.OnMeStore.flow(appContextForOnMe(viewModel)) }.collectAsStateWithLifecycle()
    val archivedFriends by viewModel.archivedFriends.collectAsStateWithLifecycle()
    val savedItemPresets by viewModel.savedItemPresets.collectAsStateWithLifecycle()
    val recurringBills by viewModel.recurringBills.collectAsStateWithLifecycle()
    val billPayments by viewModel.billPayments.collectAsStateWithLifecycle()
    val paybackPrompt by viewModel.paybackPrompt.collectAsStateWithLifecycle()
    val paybackChangeable by viewModel.paybackChangeable.collectAsStateWithLifecycle()
    val refunds by viewModel.refunds.collectAsStateWithLifecycle()
    val cards by sections.cards.collectAsStateWithLifecycle()
    val metroRides by viewModel.metroRides.collectAsStateWithLifecycle()
    // The city a metro ride is in: the metro card's, else the last ride's.
    val metroCity = remember(cards, metroRides) {
        cards.firstNotNullOfOrNull { com.justtrack.app.domain.Metro.cityFor(com.justtrack.app.domain.MetroDesign.of(it.card)) }
            ?: metroRides.firstOrNull()?.let { com.justtrack.app.domain.Metro.splitStop(it.from)?.first }
    }
    val cardMoves by sections.cardMoves.collectAsStateWithLifecycle()
    val coupons by sections.coupons.collectAsStateWithLifecycle()
    val places by sections.places.collectAsStateWithLifecycle()
    val todoLists by sections.todoLists.collectAsStateWithLifecycle()
    val todoItems by sections.todoItems.collectAsStateWithLifecycle()
    val placeVisits by sections.placeVisits.collectAsStateWithLifecycle()
    val watchlist by sections.watchlist.collectAsStateWithLifecycle()
    val watchOutings by sections.outings.collectAsStateWithLifecycle()
    if (Experiments.ON) {
        val billCategories by sections.expenseCategories.collectAsStateWithLifecycle()
        val billAccounts by sections.accounts.collectAsStateWithLifecycle()
        val billDrafts by sections.billDrafts.collectAsStateWithLifecycle()
        val billFriends by sections.friendNames.collectAsStateWithLifecycle()
        val billSplitPaid by sections.billSplitPaid.collectAsStateWithLifecycle()
        com.justtrack.app.ui.bills.BillScanPage(
            drafts = billDrafts, accounts = billAccounts, categories = billCategories, friends = billFriends,
            currentTrip = uiState.preferences.currentTrip,
            splitPaid = billSplitPaid,
            actions = remember(sections) {
                com.justtrack.app.ui.bills.BillScanActions(
                    add = sections::addBillDraft, update = sections::updateBillDraft,
                    delete = sections::deleteBillDraft, approve = sections::approveBillDraft, undo = sections::unlogBillDraft, approveSplit = sections::approveBillSplit, setPaid = sections::setBillSplitPaid,
                    returnItem = { name, shop, amount, cur, day, acc -> sections.startReturn(name, shop, amount, cur, day, null, acc) },
                    logged = sections::everythingLogged, file = sections::fileSnap,
                )
            },
        )
    }
    val returnItems by sections.returns.collectAsStateWithLifecycle()
    val orderTagMap = remember(returnItems) { com.justtrack.app.ui.returns.orderTags(returnItems, java.time.LocalDate.now().toEpochDay()) }
    if (Experiments.ON) {
        val returnBuys by sections.recentBuys.collectAsStateWithLifecycle()
        val returnAccounts by sections.accounts.collectAsStateWithLifecycle()
        com.justtrack.app.ui.returns.ReturnsHost(
            returnItems, returnAccounts, returnBuys,
            remember(sections) {
                com.justtrack.app.ui.returns.ReturnsActions(
                    start = sections::startReturn, update = sections::updateReturn, move = sections::moveReturn,
                    delete = sections::deleteReturn, refundCame = sections::refundCame, undoRefund = sections::undoRefundCame,
                    replaced = sections::replacementCame,
                )
            },
        )
    }
    // Every top-up, from any screen, asks which bank paid for it.
    var topUpAsk by remember { mutableStateOf<Pair<com.justtrack.app.data.local.CardEntity, Long>?>(null) }
    topUpAsk?.let { (card, amount) ->
        com.justtrack.app.ui.cards.TopUpFromDialog(
            card = card, amountMinor = amount, accounts = uiState.accounts,
            onDismiss = { topUpAsk = null },
            onDone = { minor, from -> sections.topUp(card, minor, from); topUpAsk = null },
        )
    }
    val watchFriends by sections.friendNames.collectAsStateWithLifecycle()
    val sectionAccounts by sections.accounts.collectAsStateWithLifecycle()
    val sideJobs by sections.sideJobs.collectAsStateWithLifecycle()
    val archivedJobs by sections.archivedJobs.collectAsStateWithLifecycle()
    val archivedPlaces by sections.archivedPlaces.collectAsStateWithLifecycle()
    val pendingShare by viewModel.pendingShare.collectAsStateWithLifecycle()
    val sectionMessage by sections.message.collectAsStateWithLifecycle()
    val entryRequest by viewModel.entryRequest.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val canUndoLastSettlement by viewModel.canUndoLastSettlement.collectAsStateWithLifecycle()
    val recentUndoables by viewModel.recentUndoables.collectAsStateWithLifecycle()
    var showCard by remember { mutableStateOf<Long?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var activeCategoryInsights by remember { mutableStateOf<CategoryInsightsData?>(null) }

    val topKey = backStack.lastOrNull()
    LaunchedEffect(topKey) {
        topKey?.let { com.justtrack.app.diagnostics.AppLog.i("Nav", "Open ${it::class.simpleName}") }
    }

    // After a crash, offer once to report it.
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    var showCrashFollowUp by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        showCrashFollowUp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.justtrack.app.diagnostics.CrashLog.hasUnseenCrash(appContext)
        }
    }
    if (showCrashFollowUp) {
        com.justtrack.app.diagnostics.CrashFollowUpDialog(
            onReport = {
                showCrashFollowUp = false
                com.justtrack.app.diagnostics.CrashLog.markSeen(appContext)
                com.justtrack.app.diagnostics.ReportBug.openOnGitHub(appContext, scope, uiState.preferences, aboutCrash = true)
            },
            onDismiss = {
                showCrashFollowUp = false
                com.justtrack.app.diagnostics.CrashLog.markSeen(appContext)
            },
        )
    }
    val openCategoryInsights: (CategoryEntity) -> Unit = { cat ->
        scope.launch {
            activeCategoryInsights = viewModel.loadCategoryInsights(cat)
        }
    }

    catchUp?.let { state ->
        com.justtrack.app.ui.home.CatchUpSheet(
            state = state,
            onAdd = viewModel::addCatchUpEntry,
            onUndoLast = viewModel::undoLastCatchUpEntry,
            onSomethingElse = {
                viewModel.dismissCatchUp()
                viewModel.openQuickEntry()
            },
            onDismiss = viewModel::dismissCatchUp,
        )
    }

    pendingTripImport?.let { importState ->
        com.justtrack.app.ui.trips.TripImportSheet(
            state = importState,
            onChooseMe = viewModel::chooseTripImportSelf,
            onImport = viewModel::confirmTripImport,
            onDismiss = viewModel::dismissTripImport,
        )
    }

    val savedChats by viewModel.savedChats.collectAsStateWithLifecycle()
    val pendingSharedChat by viewModel.pendingSharedChat.collectAsStateWithLifecycle()
    val openChatsRequest by viewModel.openChatsRequest.collectAsStateWithLifecycle()
    LaunchedEffect(pendingSharedChat, openChatsRequest) {
        if ((pendingSharedChat != null || openChatsRequest) && backStack.lastOrNull() != SavedChats) {
            backStack.add(SavedChats)
        }
        if (openChatsRequest) viewModel.clearOpenChatsRequest()
    }

    val openListRequest by viewModel.openListRequest.collectAsStateWithLifecycle()
    val openTripRequest by viewModel.openTripRequest.collectAsStateWithLifecycle()
    LaunchedEffect(openTripRequest) {
        val name = openTripRequest ?: return@LaunchedEffect
        val page = if (name.isEmpty()) Trips else TripDetail(tripName = name)
        if (backStack.lastOrNull() != page) backStack.add(page)
        viewModel.clearOpenTripRequest()
    }

    val openPageRequest by viewModel.openPageRequest.collectAsStateWithLifecycle()
    LaunchedEffect(openPageRequest) {
        val wanted = openPageRequest ?: return@LaunchedEffect
        // A link from outside can name a section this build doesn't have.
        if (!wanted.onThisBuild) return@LaunchedEffect viewModel.clearOpenPageRequest()
        val page = pageOf(wanted)
        if (backStack.lastOrNull() != page) backStack.add(page)
        viewModel.clearOpenPageRequest()
    }
    LaunchedEffect(sectionMessage) {
        val said = sectionMessage ?: return@LaunchedEffect
        sections.message.value = null
        // Not from this effect, which ends as soon as the message is cleared.
        scope.launch { snackbarHostState.showSnackbar(said) }
    }
    UndoSnackbar(viewModel.undo, snackbarHostState, viewModel::runUndo)
    UndoSnackbar(sections.undo, snackbarHostState, sections::runUndo)

    val openSettleRequest by viewModel.openSettleRequest.collectAsStateWithLifecycle()
    val openBillsRequest by viewModel.openBillsRequest.collectAsStateWithLifecycle()
    val openAnalysisRequest by viewModel.openAnalysisRequest.collectAsStateWithLifecycle()
    LaunchedEffect(openAnalysisRequest) {
        if (!openAnalysisRequest) return@LaunchedEffect
        if (backStack.lastOrNull() != Analytics) backStack.add(Analytics)
        viewModel.clearOpenAnalysisRequest()
    }
    LaunchedEffect(openSettleRequest, openBillsRequest) {
        // The page itself clears a request about one friend, once their balance has loaded.
        if (openSettleRequest != null && backStack.lastOrNull() != SettleUp) backStack.add(SettleUp)
        if (openSettleRequest?.name == null) viewModel.clearOpenSettleRequest()
        if (openBillsRequest) {
            if (backStack.lastOrNull() != Subscriptions) backStack.add(Subscriptions)
            viewModel.clearOpenBillsRequest()
        }
    }

    LaunchedEffect(pendingSharedWishlist) {
        if (pendingSharedWishlist != null && backStack.lastOrNull() != Wishlist) {
            backStack.add(Wishlist)
        }
    }

    LaunchedEffect(statusMessage, canUndoLastSettlement) {
        statusMessage?.let { msg ->
            val change = paybackChangeable
            val lowCard = viewModel.lowCardId
            if (lowCard != null && msg.contains(" is running low: ")) {
                viewModel.forgetLowCard()
                val res = snackbarHostState.showSnackbar(message = msg, actionLabel = "Top up", withDismissAction = true)
                if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                    showCard = lowCard
                    if (backStack.lastOrNull() != CardsAndCoupons) backStack.add(CardsAndCoupons)
                }
            } else if (change != null && msg.contains(" from ${change.person} → ")) {
                val res = snackbarHostState.showSnackbar(message = msg, actionLabel = "Change", withDismissAction = true)
                if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) viewModel.changeLastPayback() else viewModel.forgetPaybackChange()
            } else if (canUndoLastSettlement && msg.startsWith("Settled ")) {
                val res = snackbarHostState.showSnackbar(
                    message = msg,
                    actionLabel = "Undo",
                    withDismissAction = true,
                )
                if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                    viewModel.undoLastTripSettlement()
                } else {
                    viewModel.clearSettlementUndo()
                }
            } else {
                snackbarHostState.showSnackbar(msg)
            }
            viewModel.clearStatusMessage()
        }
    }

    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val windowLayout = remember(configuration.screenWidthDp, configuration.screenHeightDp) {
        WindowLayout(widthDp = configuration.screenWidthDp, heightDp = configuration.screenHeightDp)
    }
    // Credit cards can't be paid into by friends.
    val bankNames = remember(uiState.accounts) { uiState.accounts.filter { it.cardId == null }.map { it.name } }
    CompositionLocalProvider(com.justtrack.app.ui.insights.LocalBankNames provides bankNames, LocalWindowLayout provides windowLayout, com.justtrack.app.ui.returns.LocalOrderTags provides orderTagMap, com.justtrack.app.ui.trips.LocalTripCovers provides tripExtras.covers) {
    Scaffold(
        // Above the add buttons, so the next spend can be added right away.
        snackbarHost = { SnackbarHost(hostState = snackbarHostState, modifier = Modifier.padding(bottom = 88.dp)) },
    ) { outerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                // Keep content clear of a camera cutout or side navigation bar in landscape.
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                // The closed sidebar sits just off the left edge; don't let it show in the cutout gap.
                .clipToBounds(),
        ) {
            val animationsEnabled = LocalAnimationsEnabled.current
            val hostActivity = androidx.activity.compose.LocalActivity.current
            NavDisplay(
                backStack = backStack,
                // On the first screen Back leaves the app; emptying the stack would crash it.
                onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) else hostActivity?.finish() },
                transitionSpec = {
                    if (animationsEnabled) {
                        (slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 4 } +
                            fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -it / 6 } +
                                fadeOut(tween(150)))
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                popTransitionSpec = {
                    if (animationsEnabled) {
                        (slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { -it / 6 } +
                            fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 4 } +
                                fadeOut(tween(160)))
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                entryProvider = entryProvider {
                    entry<Main> {
                        HomeScreen(
                            uiState = uiState,
                            monthlyPace = monthlyPace,
                            monthInsights = monthInsights,
                            sheetInsights = sheetInsights,
                            onShowInsightsMonth = viewModel::showInsightsMonth,
                            onSetCategoryBudget = viewModel::setCategoryBudget,
                            globalSearchQuery = globalSearchQuery,
                            globalSearchResults = globalSearchResults,
                            onGlobalSearchQueryChange = viewModel::setGlobalSearchQuery,
                            onSelectAccount = viewModel::setSelectedAccount,
                            onSelectPeriodFilter = viewModel::setPeriodFilter,
                            onSelectCustomPeriod = viewModel::setCustomPeriod,
                            onShiftPeriod = viewModel::shiftPeriod,
                            onResetPeriodToday = viewModel::resetPeriodToToday,
                            onToggleBreakdownMode = viewModel::toggleBreakdownMode,
                            onTogglePrivacyBlur = viewModel::setPrivacyBlurEnabled,
                            onCategoryTap = { category ->
                                val txType = if (category.type == CategoryType.INCOME) {
                                    TransactionType.INCOME
                                } else {
                                    TransactionType.EXPENSE
                                }
                                viewModel.openQuickEntry(type = txType, categoryId = category.id, onShownDay = true)
                            },
                            onCategoryFilterToggle = viewModel::setCategoryFilter,
                            onClearCategoryFilter = viewModel::clearCategoryFilter,
                            onOpenCategoryInsights = openCategoryInsights,
                            onOpenQuickEntry = { type, catId ->
                                viewModel.openQuickEntry(type = type, categoryId = catId, onShownDay = true)
                            },
                            onEditTransaction = { tx ->
                                viewModel.openQuickEntry(editing = tx)
                            },
                            onOpenAnalytics = {
                                if (backStack.lastOrNull() != Analytics) {
                                    backStack.add(Analytics)
                                }
                            },
                            onOpenTrips = {
                                if (backStack.lastOrNull() != Trips) {
                                    backStack.add(Trips)
                                }
                            },
                            onOpenInvestments = {
                                if (backStack.lastOrNull() != Investments) {
                                    backStack.add(Investments)
                                }
                            },
                            onOpenSavedChats = {
                                if (backStack.lastOrNull() != SavedChats) {
                                    backStack.add(SavedChats)
                                }
                            },
                            onOpenSection = { feature ->
                                val page = pageOf(feature)
                                if (backStack.lastOrNull() != page) backStack.add(page)
                            },
                            onOpenHistory = { id -> backStack.add(AccountHistory(id)) },
                            onOpenFeatures = { com.justtrack.app.ui.settings.SettingsTarget.features = true; backStack.add(Settings) },
                            onOpenCard = { cardId ->
                                showCard = cardId
                                if (backStack.lastOrNull() != CardsAndCoupons) backStack.add(CardsAndCoupons)
                            },
                            onOpenWishlist = {
                                if (backStack.lastOrNull() != Wishlist) {
                                    backStack.add(Wishlist)
                                }
                            },
                            onOpenSettleUp = {
                                if (backStack.lastOrNull() != SettleUp) {
                                    backStack.add(SettleUp)
                                }
                            },
                            onOpenSubscriptions = {
                                if (backStack.lastOrNull() != Subscriptions) {
                                    backStack.add(Subscriptions)
                                }
                            },
                            dueSubscriptionsCount = remember(recurringBills, refunds) {
                                val todayEpoch = java.time.LocalDate.now().toEpochDay()
                                recurringBills.count { it.isActive && it.nextDueEpochDay <= todayEpoch + 7L } +
                                    refunds.count { it.receivedEpochDay == null && it.expectedEpochDay <= todayEpoch }
                            },
                            dueIpos = remember(investments) {
                                val today = java.time.LocalDate.now().toEpochDay()
                                investments.filter { it.ipoStatus == com.justtrack.app.data.local.IpoStatus.APPLIED && (it.ipoListingEpochDay ?: Long.MAX_VALUE) <= today }
                            },
                            onIpoNotAllotted = { viewModel.settleIpo(it, 0L, null) },
                            onOpenSettings = {
                                if (backStack.lastOrNull() != Settings) {
                                    backStack.add(Settings)
                                }
                            },
                            recapRows = allTransactionsForAnalysis,
                            backupUnlocked = uiState.preferences.autoBackupEnabled && uiState.preferences.lastAutoBackupEpochDay > 0L && !autoBackupLocked && !com.justtrack.app.DemoMode.isOn(androidx.compose.ui.platform.LocalContext.current),
                            onLockBackup = { com.justtrack.app.ui.settings.SettingsTarget.data = true; backStack.add(Settings) },
                            ordersStrip = if (Experiments.ON) ({ com.justtrack.app.ui.returns.HomeOrdersStrip(returnItems) }) else null,
                            onMeDue = if (!uiState.preferences.shows(Feature.ON_ME)) 0 else com.justtrack.app.ui.onme.onMeDueCount(onMeItems),
                            pinnedLists = if (!uiState.preferences.shows(Feature.LISTS)) emptyList() else remember(todoLists, todoItems) { com.justtrack.app.ui.todo.PinnedList.of(todoLists, todoItems) },
                        )
                    }
                    entry<Settings> {
                        ReadableWidthPage {
                        SettingsAndImportScreen(
                            uiState = uiState,
                            onBack = { backStack.goBack() },
                            onSelectThemeStyle = viewModel::setThemeStyle,
                            onSelectAppearanceMode = viewModel::setAppearanceMode,
                            onToggleAnimations = viewModel::setAnimationsEnabled,
                            onSelectChartRingSlots = viewModel::setChartRingSlots,
                            onToggleShowRingPercentages = viewModel::setShowRingPercentages,
                            onToggleShowBottomStrip = viewModel::setShowBottomCategoryStrip,
                            onToggleSmartNote = viewModel::setSmartNoteAutoCategory,
                            onToggleDefaultLedgerByDay = viewModel::setDefaultLedgerByDay,
                            onSelectCurrency = viewModel::setDefaultCurrency,
                            onToggleHaptics = viewModel::setHapticsEnabled,
                            onToggleBiometricLock = viewModel::setBiometricLockEnabled,
                            onSetMonthlyBudgetMinor = viewModel::setMonthlyBudgetMinor,
                            onSetMonthlyIncomeMinor = viewModel::setMonthlyIncomeMinor,
                            onSetMonthlyWorkHours = viewModel::setMonthlyWorkHours,
                            onToggleReminder = viewModel::setReminderEnabled,
                            onSetReminderTime = viewModel::setReminderTime,
                            onAddReminderTime = viewModel::addReminderTime,
                            onRemoveReminderTime = viewModel::removeReminderTime,
                            onShowFeature = viewModel::setFeatureShown,
                            kept = mapOf(
                                Feature.TRIPS to liveTrips.size,
                                Feature.SETTLE_UP to settleUpPeople.size,
                                Feature.BILLS to recurringBills.size + refunds.size,
                                Feature.CARDS to cards.count { !it.card.isArchived } + coupons.count { !it.isArchived },
                                Feature.PLACES to places.size,
                                Feature.LISTS to todoItems.count { !it.isDone },
                                Feature.SIDE_INCOME to sideJobs.size,
                                Feature.WATCHLIST to watchlist.size,
                                Feature.WISHLIST to wishlistItems.size,
                                Feature.INVESTMENTS to investments.size,
                                Feature.CHATS to savedChats.orEmpty().size,
                            ),
                            onToggleSubscriptionAlerts = viewModel::setSubscriptionRenewalAlertsEnabled,
                            onTestReminder = viewModel::sendTestReminderNotification,
                            onToggleAutoBackup = viewModel::setAutoBackupEnabled,
                            onRunAutoBackupNow = viewModel::runAutoBackupNow,
                            onSelectMainLayoutStyle = viewModel::setMainLayoutStyle,
                            onSelectHomeBackdrop = viewModel::setHomeBackdropStyle,
                            onSelectBackdropIntensity = viewModel::setHomeBackdropIntensity,
                            onToggleBackdropMotion = viewModel::setHomeBackdropMotion,
                            onToggleExcludeOutliersAvg = viewModel::setExcludeOutliersFromDailyAvg,
                            onSelectWidgetPeriod = viewModel::setWidgetPeriod,
                            onSelectWidgetStyle = viewModel::setWidgetStyle,
                            onSelectWidgetAccount = viewModel::setWidgetAccountId,
                            onSelectWidgetMetric = viewModel::setWidgetDisplayMetric,
                            onToggleWidgetHideAmounts = viewModel::setWidgetHideAmounts,
                            onParseMonefyCsv = viewModel::parseMonefyCsv,
                            onParseImportCsv = viewModel::parseImportCsv,
                            onCommitMonefyCsv = viewModel::importMonefyCsv,
                            onBuildJsonBackup = viewModel::buildJsonBackup,
                            autoBackupLocked = autoBackupLocked,
                            onSetAutoBackupPassword = viewModel::setAutoBackupPassword,
                            onDecryptBackup = viewModel::decryptBackup,
                            onBuildCsvExport = viewModel::buildMonefyCsvExport,
                            onRestoreJsonBackup = viewModel::restoreJsonBackup,
                            onSaveCategory = viewModel::saveCategory,
                            onReorderCategories = viewModel::reorderCategories,
                            onToggleWidgetPin = viewModel::toggleCategoryWidgetPin,
                            onToggleCategoryArchive = viewModel::toggleCategoryArchive,
                            onDeleteCategory = viewModel::deleteCategory,
                            onOpenCategoryInsights = openCategoryInsights,
                            onSaveAccount = viewModel::saveAccount,
                            onSetAccountBalance = viewModel::setAccountBalance,
                            onToggleMultiAccountTransfer = viewModel::setMultiAccountAndTransferEnabled,
                            onDeleteAccount = viewModel::deleteAccount,
                            onOpenTransfer = {
                                viewModel.openQuickEntry(type = TransactionType.TRANSFER, onShownDay = true)
                            },
                            onToggleWeekStartsSunday = viewModel::setWeekStartsOnSunday,
                            onToggleKeypadCalculator = viewModel::setKeypadCalculatorLayout,
                            onToggleShowMonthStrip = viewModel::setShowMonthStrip,
                            onSetViaShown = viewModel::setViaShown,
                            onCustomVia = viewModel::setCustomVia,
                            onSetCardShares = viewModel::setShowCardShares,
                            onSetEntryHints = viewModel::setEntryHints,
                            onResetHints = viewModel::resetHints,
                            onToggleShowBudgetRings = viewModel::setShowBudgetRings,
                        )
                        }
                    }
                    entry<Investments> {
                        ReadableWidthPage {
                        InvestmentsScreen(
                            investments = investments,
                            moves = investmentMoves,
                            accounts = uiState.accounts,
                            currency = uiState.preferences.defaultCurrency,
                            onBack = { backStack.goBack() },
                            onSave = viewModel::saveInvestment,
                            onMove = viewModel::moveInvestmentMoney,
                            onUndoMove = viewModel::undoInvestmentMove,
                            onDelete = viewModel::deleteInvestment,
                            onSettleIpo = viewModel::settleIpo,
                            onReopenIpo = viewModel::reopenIpo,
                            onHoldings = viewModel::saveHoldings,
                            onWithdraw = { platform, amount, account -> viewModel.withdrawFromPlatform(platform, amount, account, uiState.preferences.defaultCurrency) },
                        )
                        }
                    }
                    entry<SavedChats> {
                        ReadableWidthPage {
                        SavedChatsScreen(
                            chats = savedChats,
                            pendingShared = pendingSharedChat,
                            onClearPendingShared = viewModel::clearPendingSharedChat,
                            onBack = { backStack.goBack() },
                            onSave = viewModel::saveChat,
                            onOpened = viewModel::openedChat,
                            onDelete = viewModel::deleteChat,
                            onTodos = { title, todos -> sections.newList(title, todos) },
                            promptIdeas = remember(allTransactionsForAnalysis, liveTrips, wishlistItems, recurringBills, savedChats, uiState.preferences) {
                                { mine ->
                                    val prefs = uiState.preferences
                                    com.justtrack.app.domain.Prompts.ideas(
                                        today = java.time.LocalDate.now().toEpochDay(), currency = prefs.defaultCurrency, rows = allTransactionsForAnalysis,
                                        trips = if (prefs.shows(Feature.TRIPS)) liveTrips.map { it.tripEntity } else emptyList(),
                                        wishes = if (prefs.shows(Feature.WISHLIST)) wishlistItems else emptyList(),
                                        bills = if (prefs.shows(Feature.BILLS)) recurringBills else emptyList(),
                                        chats = savedChats.orEmpty().map { com.justtrack.app.domain.ChatPrompts.Kept(it.title, it.notes, it.url, "") }, mine = mine,
                                    )
                                }
                            },
                        )
                        }
                    }
                    entry<Wishlist> {
                        ReadableWidthPage {
                        WishlistScreen(
                            items = wishlistItems,
                            pendingShared = pendingSharedWishlist,
                            currency = uiState.preferences.defaultCurrency,
                            monthlyIncomeMinor = uiState.preferences.monthlyIncomeMinor,
                            monthlyWorkHours = uiState.preferences.monthlyWorkHours,
                            onBack = { backStack.goBack() },
                            onClearPendingShared = viewModel::clearPendingSharedWishlist,
                            shareTo = SHARE_TO.filter { uiState.preferences.shows(it) },
                            onMoveShared = { feature ->
                                viewModel.saveSharedTo(feature)
                                backStack.remove(Wishlist)
                            },
                            onSaveItem = viewModel::saveWishlistItem,
                            onMoveItem = viewModel::moveWishlistItem,
                            onLogItem = viewModel::logWishlistItem,
                            onDeleteItem = viewModel::deleteWishlistItem,
                            onOpenPayment = { tx -> viewModel.openQuickEntry(editing = tx) },
                            transactions = allTransactionsForAnalysis,
                        )
                        }
                    }
                    entry<Subscriptions> {
                        ReadableWidthPage {
                        androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.pruneUndoJournal() }
                        SubscriptionsScreen(
                            bills = recurringBills,
                            categories = uiState.activeCategories,
                            currency = uiState.preferences.defaultCurrency,
                            defaultAccountId = uiState.selectedAccountId ?: uiState.accounts.firstOrNull()?.accountId ?: 1L,
                            onBack = { backStack.goBack() },
                            onSaveBill = viewModel::saveRecurringBill,
                            onDeleteBill = viewModel::deleteRecurringBill,
                            onMarkPaid = viewModel::startBillPayment,
                            onSkipCycle = viewModel::skipBillCycle,
                            onSetActive = viewModel::setRecurringBillActive,
                            onCancelTrial = viewModel::cancelTrial,
                            onKeepTrial = viewModel::keepTrial,
                            refunds = refunds,
                            onSaveRefund = viewModel::saveRefund,
                            onDeleteRefund = viewModel::deleteRefund,
                            onRefundCame = viewModel::startRefundIncome,
                            onRefundCameDontLog = viewModel::refundCameWithoutLogging,
                            returnsSection = if (Experiments.ON) ({ com.justtrack.app.ui.returns.ReturnsSection(returnItems, onAdd = { com.justtrack.app.ui.returns.ReturnsTarget.adding = true }) }) else null,
                            onAddReturn = if (Experiments.ON) ({ com.justtrack.app.ui.returns.ReturnsTarget.adding = true }) else null,
                            recentActions = recentUndoables.filter { it.kind == UndoKind.BILL_PAYMENT || it.kind == UndoKind.BILL_SKIP || it.kind == UndoKind.REFUND },
                            onUndo = viewModel::undoAction,
                            payments = billPayments,
                        )
                        }
                    }
                    entry<CardsAndCoupons> {
                        ReadableWidthPage {
                            CardsScreen(
                                cards = cards,
                                moves = cardMoves,
                                coupons = coupons,
                                transactions = allTransactionsForAnalysis,
                                categories = uiState.activeCategories,
                                currency = uiState.preferences.defaultCurrency,
                                onBack = { backStack.goBack() },
                                onAddCard = sections::addCard,
                                onUpdateCard = sections::updateCard,
                                onDeleteCard = sections::deleteCard,
                                onTopUp = { card, amount -> topUpAsk = card to amount },
                                onCorrect = sections::correctBalance,
                                onRemoveMove = sections::removeMove,
                                onSaveCoupon = sections::saveCoupon,
                                onUseCoupon = sections::useCoupon,
                                onDeleteCoupon = sections::deleteCoupon,
                                credit = com.justtrack.app.ui.cards.CreditActions(
                                    accounts = uiState.accounts,
                                    onSave = sections::saveCredit,
                                    onSetOwed = sections::setCreditOwed,
                                    onPay = sections::payCredit,
                                    onDelete = { card ->
                                        if (uiState.selectedAccountId == card.accountId) viewModel.setSelectedAccount(null)
                                        sections.deleteCredit(card)
                                    },
                                    onAddExpense = { card -> viewModel.openQuickEntry(type = TransactionType.EXPENSE, accountId = card.accountId) },
                                    onOpenEntry = { viewModel.openQuickEntry(editing = it) },
                                    showShares = uiState.preferences.showCardShares,
                                    onChangePayback = viewModel::changePaybackFor,
                                ),
                                showCard = showCard,
                                onShownCard = { showCard = null },
                                onMetroMap = if (uiState.preferences.shows(Feature.METRO)) ({ city -> backStack.add(MetroPage(city ?: "")) }) else null,
                                metroRides = metroRides,
                                onLogRide = viewModel::logMetroRide,
                                onMetroRide = { f, t -> backStack.add(MetroPage(com.justtrack.app.domain.Metro.splitStop(f)?.first ?: "", f, t)) },
                            )
                        }
                    }
                    entry<AccountHistory> { key ->
                        com.justtrack.app.ui.history.AccountHistoryScreen(
                            accounts = uiState.accounts,
                            transactions = allTransactionsForAnalysis,
                            moves = investmentMoves,
                            investmentNames = investments.associate { it.id to it.name },
                            startAccountId = key.accountId ?: uiState.selectedAccountId,
                            onBack = { backStack.goBack() },
                            onOpen = { tx -> viewModel.openQuickEntry(editing = tx) },
                        )
                    }
                    entry<MetroPage> { key ->
                        ReadableWidthPage {
                            com.justtrack.app.ui.metro.MetroScreen(
                                startCity = key.city.ifEmpty { metroCity ?: com.justtrack.app.domain.Metro.CITIES.first() },
                                startFrom = key.from,
                                startTo = key.to,
                                startLine = key.line,
                                onOpen = { c, line, f, t ->
                                    backStack.add(MetroPage(c, f?.let { com.justtrack.app.domain.Metro.stopKey(c, it) }, t?.let { com.justtrack.app.domain.Metro.stopKey(c, it) }, line))
                                },
                                rides = metroRides,
                                currency = uiState.preferences.defaultCurrency,
                                onBack = { backStack.goBack() },
                                cardFor = { c ->
                                    // The city's own card, else one that works in every city (Bharat Yatra).
                                    val metroCards = cards.filter { it.card.kind == com.justtrack.app.data.local.CardKind.METRO && !it.card.isArchived }
                                    fun cityOf(held: com.justtrack.app.domain.Cards.WithBalance) = com.justtrack.app.domain.Metro.cityFor(com.justtrack.app.domain.MetroDesign.of(held.card))
                                    (metroCards.firstOrNull { cityOf(it) == c } ?: metroCards.firstOrNull { com.justtrack.app.domain.MetroDesign.of(it.card) == com.justtrack.app.domain.MetroDesign.BHARAT_YATRA })?.let { held ->
                                        com.justtrack.app.ui.metro.MetroCardInfo(held.card.name, held.balanceMinor, held.isLow) { topUpAsk = held.card to 0L }
                                    }
                                },
                            )
                        }
                    }
                    entry<TicketsPage> {
                        ReadableWidthPage {
                            com.justtrack.app.ui.tickets.TicketsScreen(
                                trips = remember(liveTrips) { liveTrips.map { com.justtrack.app.ui.tickets.TicketTrip(it.tripEntity.id, it.tripName, it.tripEntity.startDateEpochDay, it.tripEntity.endDateEpochDay) } },
                                onOpenTrip = { name -> backStack.add(TripDetail(tripName = name)) },
                                onBack = { backStack.goBack() },
                            )
                        }
                    }
                    entry<OnMePage> {
                        ReadableWidthPage {
                            com.justtrack.app.ui.onme.OnMeScreen(
                                people = remember(watchFriends, settleUpPeople) { (settleUpPeople.map { it.personName } + watchFriends).distinct() },
                                onBack = { backStack.goBack() },
                            )
                        }
                    }
                    entry<WatchlistPage> {
                        ReadableWidthPage {
                            WatchlistScreen(
                                items = watchlist,
                                bills = if (uiState.preferences.shows(Feature.BILLS)) recurringBills else emptyList(),
                                onBack = { backStack.goBack() },
                                onSave = sections::saveTitle,
                                onDelete = sections::deleteTitle,
                                onOpenBills = { backStack.add(Subscriptions) },
                                outings = watchOutings,
                                friendNames = watchFriends,
                                accounts = sectionAccounts,
                                onRecordOuting = { title, d -> sections.recordOuting(title, d.plan, d.platform, d.theatre, d.seats, d.dayEpoch, d.accountId, d.markWatched, d.rating) },
                            )
                        }
                    }
                    entry<SideIncome> {
                        ReadableWidthPage {
                            SideIncomeScreen(
                                jobs = sideJobs,
                                transactions = allTransactionsForAnalysis,
                                currency = uiState.preferences.defaultCurrency,
                                onBack = { backStack.goBack() },
                                actions = SideIncomeActions(
                                    save = sections::saveJob,
                                    saveAll = sections::saveJobs,
                                    note = sections::noteJob,
                                    delete = { sections.archiveJob(it, true) },
                                    archived = archivedJobs,
                                    restore = { sections.archiveJob(it, false) },
                                    deleteForGood = sections::deleteJob,
                                    logPayment = { job ->
                                        viewModel.openQuickEntry(
                                            type = TransactionType.INCOME,
                                            initialAmountMinor = job.leftMinor.takeIf { it > 0L },
                                            initialDescription = listOf(job.job.work, job.job.client).filter { it.isNotBlank() }.joinToString(", "),
                                            jobId = job.job.id,
                                        )
                                    },
                                    logCost = { job -> viewModel.openQuickEntry(jobId = job.job.id) },
                                    openEntry = { viewModel.openQuickEntry(editing = it) },
                                ),
                            )
                        }
                    }
                    entry<ListsPage> {
                        ReadableWidthPage {
                            com.justtrack.app.ui.todo.ListsScreen(
                                lists = todoLists,
                                items = todoItems,
                                onBack = { backStack.goBack() },
                                actions = com.justtrack.app.ui.todo.ListActions(
                                    saveList = sections::saveList,
                                    deleteList = sections::deleteList,
                                    addItems = sections::addItems,
                                    saveItem = sections::saveItem,
                                    setDone = sections::setDone,
                                    deleteItem = sections::deleteItem,
                                    restoreItem = sections::restoreItem,
                                    clearDone = sections::clearDone,
                                    duplicateList = sections::duplicateList,
                                    restoreList = sections::restoreList,
                                    addThings = sections::addThings,
                                    logExpense = { item, trip -> viewModel.openQuickEntry(initialDescription = item.text, initialAmountMinor = item.priceMinor, tripTag = trip) },
                                ),
                                trips = remember(liveTrips) { liveTrips.map { com.justtrack.app.ui.todo.TripChoice(it.tripName, it.tripEntity.startDateEpochDay, it.tripEntity.endDateEpochDay) } },
                                openListId = openListRequest,
                                onOpenedList = viewModel::consumeOpenListRequest,
                                onOpenTrip = { name -> backStack.add(TripDetail(tripName = name)) },
                                boughtForTrips = remember(allTransactionsForAnalysis) { allTransactionsForAnalysis.filter { it.boughtForTrip != null } },
                                onOpenExpense = { tx -> viewModel.openQuickEntry(editing = tx) },
                            )
                        }
                    }
                    entry<PlacesPage> {
                        ReadableWidthPage {
                            PlacesScreen(
                                places = places,
                                visits = placeVisits,
                                transactions = allTransactionsForAnalysis,
                                currency = uiState.preferences.defaultCurrency,
                                onBack = { backStack.goBack() },
                                actions = PlaceActions(
                                    save = sections::savePlace,
                                    delete = { sections.archivePlace(it, true) },
                                    archived = archivedPlaces,
                                    restore = { sections.archivePlace(it, false) },
                                    deleteForGood = sections::deletePlace,
                                    visit = sections::visitPlace,
                                    removeVisit = sections::removeVisit,
                                    logSpend = { viewModel.openQuickEntry(initialDescription = it.name) },
                                    saveAll = sections::savePlaces,
                                ),
                            )
                        }
                    }
                    entry<SettleUp> {
                        ReadableWidthPage {
                        androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.pruneUndoJournal() }
                        SettleUpScreen(
                            people = settleUpPeople,
                            currency = uiState.preferences.defaultCurrency,
                            onBack = { backStack.goBack() },
                            onRecordFriendEntry = { p, a, c, paid, owe, n, day, via -> viewModel.recordFriendEntry(p, a, c, iPaidForThem = paid, iOweThem = owe, note = n, day = day, via = via) },
                            accounts = uiState.accounts,
                            defaultAccountId = uiState.selectedAccountId,
                            archived = archivedFriends,
                            onArchive = viewModel::archiveFriends,
                            onUnarchive = viewModel::unarchiveFriend,
                            onPaidForFriend = { p, a, c, n, acc, day, via -> viewModel.recordFriendEntry(p, a, c, iPaidForThem = true, note = n, accountId = acc, day = day, via = via) },
                            onTripPayment = viewModel::recordTripPayment,
                            onPayFriendBack = { p, a, c, n -> viewModel.payFriendBack(p, a, c, note = n) },
                            onSettlePersonExpense = viewModel::settleFriendMember,
                            onUndoPersonExpenseSettlement = viewModel::undoFriendExpenseSettlement,
                            onEditTransaction = { tx -> viewModel.openQuickEntry(editing = tx) },
                            recentSettlements = recentUndoables.filter { it.kind == UndoKind.FRIEND_SETTLEMENT || it.kind == UndoKind.TRIP_SETTLEMENT },
                            onUndoRecent = viewModel::undoAction,
                            recurringIous = recurringIous,
                            onAddRecurringIou = viewModel::addRecurringIou,
                            onStopRecurringIou = viewModel::stopRecurringIou,
                            giftPools = giftPools,
                            onCreateGiftPool = viewModel::createGiftPool,
                            openFor = openSettleRequest?.name,
                            askNow = openSettleRequest?.askNow == true,
                            onOpened = viewModel::clearOpenSettleRequest,
                            trips = trips,
                            onOpenTrip = { backStack.add(TripDetail(tripName = it)) },
                        )
                        }
                    }
                    entry<Analytics> {
                        ReadableWidthPage {
                        AnalyticsScreen(
                            // Added up in one currency; tapping one opens the entry as it was logged.
                            allTransactions = remember(allTransactionsForAnalysis, uiState.preferences.defaultCurrency) {
                                allTransactionsForAnalysis.map { it.inCurrency(uiState.preferences.defaultCurrency) }
                            },
                            allCategories = uiState.allCategories,
                            currency = uiState.preferences.defaultCurrency,
                            monthlyIncomeMinor = uiState.preferences.monthlyIncomeMinor,
                            bills = recurringBills,
                            weekStart = uiState.preferences.weekStart,
                            onBack = { backStack.goBack() },
                            onOpenCategoryInsights = openCategoryInsights,
                            onEditTransaction = { tx -> allTransactionsForAnalysis.firstOrNull { it.id == tx.id }?.let { viewModel.openQuickEntry(editing = it) } },
                        )
                        }
                    }
                    entry<Trips> {
                        ReadableWidthPage {
                        TripsScreen(
                            trips = liveTrips,
                            read = viewModel.tripsRead.collectAsStateWithLifecycle().value,
                            archived = remember(trips, tripExtras.archived) { trips.filter { tripExtras.isArchived(it.tripName) } },
                            onRestoreTrip = viewModel::restoreTrip,
                            onDeleteForGood = viewModel::deleteTrip,
                            allTransactions = allTransactionsForAnalysis,
                            activeTripTag = uiState.preferences.activeTripTag,
                            currency = uiState.preferences.defaultCurrency,
                            onBack = { backStack.goBack() },
                            onOpenTrip = { tripName, initialCategory, initialTab ->
                                backStack.add(
                                    TripDetail(
                                        tripName = tripName,
                                        initialCategory = initialCategory,
                                        initialTab = initialTab,
                                    ),
                                )
                            },
                            onSetActiveTrip = viewModel::setActiveTripTag,
                            onSaveTrip = viewModel::saveTrip,
                            onArchiveTrip = viewModel::archiveTrip,
                            onAssignPastPayments = viewModel::assignTransactionsToTrip,
                            onAddTripExpense = { tripName ->
                                viewModel.setActiveTripTag(tripName)
                                viewModel.openQuickEntry(type = TransactionType.EXPENSE)
                            },
                            onEditTransaction = { tx -> viewModel.openQuickEntry(editing = tx) },
                            onImportTripFile = viewModel::openTripFile,
                            onReceiveTripJson = viewModel::openTripJson,
                        )
                        }
                    }
                    entry<TripDetail> { key ->
                        ReadableWidthPage {
                        val matchedTrip = trips.firstOrNull {
                            it.tripName.equals(key.tripName, ignoreCase = true)
                        }
                        TripDetailScreen(
                            trip = matchedTrip,
                            allTransactions = allTransactionsForAnalysis,
                            activeTripTag = uiState.preferences.activeTripTag,
                            currency = uiState.preferences.defaultCurrency,
                            initialCategory = key.initialCategory,
                            initialTab = key.initialTab,
                            onBack = { backStack.goBack() },
                            onSetActiveTrip = viewModel::setActiveTripTag,
                            onSaveTrip = viewModel::saveTrip,
                            onArchiveTrip = viewModel::archiveTrip,
                            onUpdateMembers = viewModel::updateTripMembers,
                            onSettleMember = viewModel::settleTripMember,
                            onUndoMemberExpense = viewModel::undoTripExpenseSettlement,
                            onAssignPastPayments = viewModel::assignTransactionsToTrip,
                            onAddTripExpense = { tripName ->
                                viewModel.setActiveTripTag(tripName)
                                viewModel.openQuickEntry(type = TransactionType.EXPENSE)
                            },
                            onEditTransaction = { tx -> viewModel.openQuickEntry(editing = tx) },
                            recentSettlements = recentUndoables.filter { it.kind == UndoKind.TRIP_SETTLEMENT },
                            onUndoRecent = viewModel::undoAction,
                            onAddSavings = viewModel::addTripSavings,
                            onSetSavingsGoal = viewModel::setTripSavingsGoal,
                            onSendTrip = viewModel::buildTripShare,
                            onReceiveTripJson = viewModel::openTripJson,
                            syncedFrom = lastTripSync?.takeIf { it.tripName.equals(matchedTrip?.tripName, ignoreCase = true) }?.senderName,
                            onUndoSync = viewModel::undoLastTripSync,
                            extras = tripExtras,
                            savedPlaces = if (matchedTrip == null || !uiState.preferences.shows(Feature.PLACES)) emptyList() else remember(places, matchedTrip.tripEntity) {
                                com.justtrack.app.domain.Places.forTrip(places, matchedTrip.tripName, matchedTrip.tripEntity.notes)
                            },
                            onOpenPlaces = { backStack.add(PlacesPage) },
                            tripLists = if (matchedTrip == null || !uiState.preferences.shows(Feature.LISTS)) emptyList() else remember(todoLists, todoItems, matchedTrip.tripName) {
                                com.justtrack.app.ui.todo.PinnedList.of(todoLists.filter { it.tripName.equals(matchedTrip.tripName, ignoreCase = true) && !it.isArchived }.map { it.copy(isPinned = true) }, todoItems)
                            },
                            onOpenList = { id -> viewModel.requestOpenList(id) },
                            onMakePacking = if (matchedTrip == null || !uiState.preferences.shows(Feature.LISTS)) null else ({
                                val trip = matchedTrip.tripEntity
                                val mine = com.justtrack.app.ui.tickets.TicketStore.flow(appContext).value.orEmpty().filter { it.tripId == trip.id }
                                val nights = trip.startDateEpochDay?.let { s -> trip.endDateEpochDay?.let { (it - s).toInt() } }
                                val items = com.justtrack.app.domain.Packing.starter(mine.map { it.kind }.toSet(), nights)
                                sections.saveList(com.justtrack.app.data.local.TodoListEntity(name = "Packing", emoji = "🎒", tripName = matchedTrip.tripName)) { id ->
                                    sections.addItems(id, items.joinToString("\n"))
                                    viewModel.requestOpenList(id)
                                }
                            }),
                            ticketsCard = if (matchedTrip == null || !uiState.preferences.shows(Feature.TICKETS)) null else ({
                                com.justtrack.app.ui.tickets.TripTicketsCard(matchedTrip.tripEntity.id, matchedTrip.tripName, matchedTrip.tripEntity.notes) { id ->
                                    com.justtrack.app.ui.tickets.TicketsTarget.fromTrip = id != null
                                    com.justtrack.app.ui.tickets.TicketsTarget.openId = id
                                    backStack.add(TicketsPage)
                                }
                            }),
                            settleActions = com.justtrack.app.ui.trips.TripSettleActions(
                                onPaid = { from, to, minor ->
                                    viewModel.recordTripPayment(key.tripName, from, to, minor, uiState.preferences.defaultCurrency)
                                },
                                onRemovePayment = viewModel::removeTripPayment,
                                onRemoveSettled = { viewModel.removeTripMemberSettlements(key.tripName, it) },
                                onThroughYou = { viewModel.setTripThroughYou(key.tripName, it) },
                                onLeftEarly = { member, gone -> viewModel.setTripMemberLeft(key.tripName, member, gone) },
                                onRename = { from, to -> matchedTrip?.let { viewModel.renameTripMember(it.tripEntity, from, to) } },
                                onBetween = { bills, gave, people, account -> viewModel.saveTripBills(key.tripName, bills, gave, people, account) },
                                onCashBill = { bill, on -> viewModel.setTripBillCash(key.tripName, bill, on) },
                                accounts = uiState.accounts.filter { it.cardId == null }.map { com.justtrack.app.ui.trips.PayFrom(it.accountId, it.name) },
                            ),
                        )
                        }
                    }
                },
            )
        }
    }

    activeCategoryInsights?.let { insights ->
        CategoryInsightsSheet(
            insights = insights,
            currency = uiState.preferences.defaultCurrency,
            onDismiss = { activeCategoryInsights = null },
        )
    }

    paybackPrompt?.let { prompt ->
        com.justtrack.app.ui.components.PaybackDialog(
            prompt = prompt,
            accounts = uiState.accounts,
            onPick = viewModel::setPaybackAccount,
            onDismiss = viewModel::dismissPaybackPrompt,
        )
    }

    entryRequest?.let { req ->
        val itemSuggestions = remember(savedItemPresets, allTransactionsForAnalysis, uiState.allCategories, req.type) {
            com.justtrack.app.domain.ItemPresetMatcher.buildCandidates(
                savedPresets = savedItemPresets,
                transactions = allTransactionsForAnalysis,
                categories = uiState.allCategories,
                txType = req.type,
            )
        }
        val recentExpenses = remember(allTransactionsForAnalysis) {
            allTransactionsForAnalysis.filter { it.type == com.justtrack.app.data.local.TransactionType.EXPENSE && it.amountMinor > 0L }
                .sortedByDescending { it.dateEpochDay }.take(200)
        }
        QuickEntrySheet(
            orderTag = req.editingTransaction?.let { orderTagMap[it.id] },
            onOrderIssue = if (Experiments.ON) ({ kind, back -> req.editingTransaction?.let { sections.orderIssue(it, kind, back) } }) else null,
            recentExpenses = recentExpenses,
            onRefund = { id, amt -> viewModel.refundExpense(id, amt, req.sourceRefund) },
            friendsYouOwe = settleUpPeople.filter { it.netOwedToYouMinor < 0L }.associate { it.personName to -it.netOwedToYouMinor },
            onPayFriendBack = { person, amt, acc, note -> viewModel.payFriendBack(person, amt, uiState.preferences.defaultCurrency, acc, note) },
            onSettleWith = viewModel::openSettleFor,
            hintsEnabled = uiState.preferences.entryHints,
            mutedHints = uiState.preferences.mutedHints,
            onCloseHint = viewModel::closeHint,
            request = req,
            accounts = uiState.accounts,
            categories = uiState.activeCategories,
            defaultCurrency = uiState.preferences.defaultCurrency,
            defaultAccountId = uiState.selectedAccountId,
            smartNoteEnabled = uiState.preferences.smartNoteAutoCategory,
            keypadCalculatorLayout = uiState.preferences.keypadCalculatorLayout,
            multiAccountEnabled = uiState.preferences.multiAccountAndTransferEnabled || uiState.accounts.any { it.cardId != null },
            activeTripTag = uiState.preferences.currentTrip,
            tripsShown = uiState.preferences.shows(Feature.TRIPS),
            settleUpShown = uiState.preferences.shows(Feature.SETTLE_UP),
            existingTripNames = liveTrips.map { it.tripName },
            tripMembersByTrip = trips.associate { it.tripName.trim().lowercase() to it.members },
            tripMembersLeft = tripExtras.left,
            monthlyIncomeMinor = uiState.preferences.monthlyIncomeMinor,
            monthlyWorkHours = uiState.preferences.monthlyWorkHours,
            itemSuggestions = itemSuggestions,
            onPinItemPreset = viewModel::pinItemPreset,
            onUnpinItemPreset = viewModel::unpinItemPreset,
            onSuggestCategoryForNote = viewModel::suggestCategoryForNote,
            onDismiss = viewModel::dismissQuickEntry,
            onSave = { existingId, accountId, categoryId, type, transferAccountId, amountMinor, currency, dateEpochDay, description, tripTag, excludeFromBudget, tripSplitWith, tripOwedMinor, tripSplitShares, tripPaidBy, cardId, via, boughtForTrip, fromStop, toStop ->
                viewModel.saveTransaction(
                    existingId = existingId,
                    accountId = accountId,
                    categoryId = categoryId,
                    type = type,
                    transferAccountId = transferAccountId,
                    amountMinor = amountMinor,
                    currency = currency,
                    dateEpochDay = dateEpochDay,
                    description = description,
                    tripTag = tripTag,
                    excludeFromBudget = excludeFromBudget,
                    tripSplitWith = tripSplitWith,
                    tripOwedMinor = tripOwedMinor,
                    tripSplitShares = tripSplitShares,
                    tripPaidBy = tripPaidBy,
                    cardId = cardId,
                    via = via,
                    boughtForTrip = boughtForTrip,
                    fromStop = fromStop,
                    toStop = toStop,
                )
            },
            onLastViaFor = { categoryId -> viewModel.lastViaFor(categoryId) },
            hiddenVia = uiState.preferences.hiddenVia,
            onAddShop = { group, name -> viewModel.setCustomVia(group.name, com.justtrack.app.ui.components.SpendVia.SHOP_MARK + name, true) },
            onDelete = viewModel::deleteTransaction,
            // Most-split-with first: each time someone is on a split counts, recent ones count more.
            friendSuggestions = remember(settleUpPeople, allTransactionsForAnalysis) {
                val now = java.time.LocalDate.now().toEpochDay()
                val score = HashMap<String, Double>()
                val spelling = HashMap<String, String>()
                allTransactionsForAnalysis.forEach { tx ->
                    val names = tx.tripSplitWith.orEmpty().split(",") + listOfNotNull(tx.tripPaidBy)
                    val weight = 1.0 / (1 + (now - tx.dateEpochDay).coerceAtLeast(0) / 30.0)
                    names.map { it.trim() }.filter { it.isNotEmpty() }.forEach { n ->
                        val k = n.lowercase(); spelling.putIfAbsent(k, n); score[k] = (score[k] ?: 0.0) + weight
                    }
                }
                settleUpPeople.forEach { spelling.putIfAbsent(it.personName.lowercase(), it.personName) }
                spelling.keys.sortedByDescending { score[it] ?: 0.0 }.map { spelling.getValue(it) }
            },
            cards = if (!uiState.preferences.shows(Feature.CARDS)) CardsForExpense() else CardsForExpense(
                cards = cards.filter { !it.card.isArchived },
                coupons = coupons.filter { !it.isArchived },
                usedLastTime = { card -> com.justtrack.app.domain.Cards.usedLastTime(card, allTransactionsForAnalysis) },
                onTopUp = { card, amount -> topUpAsk = card to amount },
            ),
            metro = com.justtrack.app.ui.metro.MetroForEntry(
                enabled = uiState.preferences.shows(com.justtrack.app.data.local.Feature.METRO),
                city = metroCity,
                rides = metroRides,
                onOpenRoute = { f, t ->
                    com.justtrack.app.domain.Metro.splitStop(f)?.first?.let { city ->
                        viewModel.dismissQuickEntry()
                        backStack.add(MetroPage(city, f, t))
                    }
                },
            ),
        )
    }
    pendingShare?.let { item ->
        SharedItemSheet(
            item = item,
            options = SHARE_TO.filter { uiState.preferences.shows(it) },
            places = places,
            watchlist = watchlist,
            subscriptions = recurringBills.filter { it.isActive }.map { it.name },
            onMove = viewModel::saveSharedTo,
            onDismiss = viewModel::clearPendingShare,
            onSavePlace = {
                sections.savePlace(it)
                viewModel.clearPendingShare()
            },
            onSavePlaces = {
                sections.savePlaces(it)
                viewModel.clearPendingShare()
            },
            onSaveTitle = {
                sections.saveTitle(it)
                viewModel.clearPendingShare()
            },
            lists = todoLists.filter { !it.isArchived },
            onAddToList = { listId, newName, things ->
                sections.addToListOrNew(listId, newName, things)
                viewModel.clearPendingShare()
            },
        )
    }
    }
}

/** One screen back, never past the first: NavDisplay can't show an empty stack. */
private fun <T> MutableList<T>.goBack() {
    if (size > 1) removeAt(lastIndex)
}

private fun appContextForOnMe(viewModel: TrackerViewModel): android.content.Context = viewModel.getApplication<android.app.Application>()

/** Undo for what was just deleted. A new delete while it shows brings up both together, instead of losing the first. */
@Composable
private fun UndoSnackbar(queue: com.justtrack.app.ui.UndoQueue, host: androidx.compose.material3.SnackbarHostState, onUndo: (com.justtrack.app.ui.UndoQueue.Offer) -> Unit) {
    val offer by queue.offer.collectAsStateWithLifecycle()
    LaunchedEffect(offer) {
        val now = offer ?: return@LaunchedEffect
        val res = host.showSnackbar(message = now.message, actionLabel = "Undo", withDismissAction = true, duration = androidx.compose.material3.SnackbarDuration.Long)
        if (queue.take(now) && res == androidx.compose.material3.SnackbarResult.ActionPerformed) onUndo(now)
    }
}
