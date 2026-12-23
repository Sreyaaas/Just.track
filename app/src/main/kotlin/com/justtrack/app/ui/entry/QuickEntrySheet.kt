package com.justtrack.app.ui.entry

import com.justtrack.app.ui.components.ModalBottomSheet
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import com.justtrack.app.ui.components.LocalWindowLayout

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.offset
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Add
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.material3.InputChip
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.window.DialogProperties
import java.math.BigDecimal
import java.math.RoundingMode
import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.BillingCycleHelper
import com.justtrack.app.domain.CalculatorEngine
import com.justtrack.app.domain.CurrencyConverter
import com.justtrack.app.domain.FriendPaidSplit
import com.justtrack.app.domain.ItemPresetMatcher
import com.justtrack.app.domain.ItemSuggestion
import com.justtrack.app.domain.LifeHoursHelper
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.TripSplitCodec
import com.justtrack.app.domain.TripSplitMode
import com.justtrack.app.domain.needsSharers
import com.justtrack.app.ui.EntrySheetRequest
import com.justtrack.app.ui.theme.LocalHapticsEnabled
import com.justtrack.app.ui.theme.LocalTrackerColors
import com.justtrack.app.ui.theme.rememberJustTrackHaptics
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import com.justtrack.app.domain.Cards
import com.justtrack.app.ui.cards.CardsForExpense
import com.justtrack.app.ui.cards.DeductFromCard
import com.justtrack.app.ui.components.SpendVia
import com.justtrack.app.ui.components.ViaChip
import com.justtrack.app.ui.components.ViaToggle
import com.justtrack.app.ui.components.ViaGroup
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.ui.cards.WorthUsing

private const val SPLIT_ME = "\u0000me"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun QuickEntrySheet(
    request: EntrySheetRequest,
    accounts: List<AccountBalanceRow>,
    categories: List<CategoryEntity>,
    defaultCurrency: String,
    defaultAccountId: Long?,
    smartNoteEnabled: Boolean = true,
    keypadCalculatorLayout: Boolean = false,
    multiAccountEnabled: Boolean = false,
    activeTripTag: String? = null,
    tripsShown: Boolean = true,
    settleUpShown: Boolean = true,
    existingTripNames: List<String> = emptyList(),
    tripMembersByTrip: Map<String, List<String>> = emptyMap(),
    monthlyIncomeMinor: Long = 0L,
    monthlyWorkHours: Int = 160,
    itemSuggestions: List<ItemSuggestion> = emptyList(),
    onPinItemPreset: (title: String, categoryId: Long?, txType: TransactionType, amountMinor: Long, currency: String) -> Unit = { _, _, _, _, _ -> },
    onUnpinItemPreset: (title: String) -> Unit = {},
    onSuggestCategoryForNote: suspend (TransactionType, String) -> Long?,
    /** The app last picked for a category, to offer it again. */
    onLastViaFor: suspend (Long) -> String? = { null },
    /** Apps turned off in Settings, as "GROUP:key". */
    hiddenVia: Set<String> = emptySet(),
    /** Saves a shop typed in from the entry sheet, so it's offered next time. */
    onAddShop: ((ViaGroup, String) -> Unit)? = null,
    /** Recent expenses, newest first, to take a refund off. */
    recentExpenses: List<com.justtrack.app.data.local.TransactionDetailRow> = emptyList(),
    /** A refund: [amountMinor] comes off expense [expenseId] instead of counting as income. */
    onRefund: (expenseId: Long, amountMinor: Long) -> Unit = { _, _ -> },
    /** Friends you owe, and how much. */
    friendsYouOwe: Map<String, Long> = emptyMap(),
    /** Paying a friend back from [accountId]: clears what you owe, not spend. */
    onPayFriendBack: (person: String, amountMinor: Long, accountId: Long, note: String) -> Unit = { _, _, _, _ -> },
    /** Open Settle up for a friend. */
    onSettleWith: (person: String) -> Unit = {},
    hintsEnabled: Boolean = true,
    /** Hint kinds closed often enough to stop showing. */
    mutedHints: Set<String> = emptySet(),
    onCloseHint: (kind: String) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        accountId: Long,
        categoryId: Long?,
        type: TransactionType,
        transferAccountId: Long?,
        amountMinor: Long,
        currency: String,
        dateEpochDay: Long,
        description: String,
        tripTag: String?,
        excludeFromBudget: Boolean,
        tripSplitWith: String?,
        tripOwedMinor: Long,
        tripSplitShares: String?,
        tripPaidBy: String?,
        cardId: Long?,
        via: String?,
        boughtForTrip: String?,
        fromStop: String?,
        toStop: String?,
    ) -> Unit,
    onDelete: (Long) -> Unit,
    /** Names already in Friend Settle-Up, offered as one-tap chips when splitting. */
    friendSuggestions: List<String> = emptyList(),
    cards: CardsForExpense = CardsForExpense(),
    /** A metro ride's stations; off on builds without it. */
    metro: com.justtrack.app.ui.metro.MetroForEntry = com.justtrack.app.ui.metro.MetroForEntry(),
    /** Left the trip early, so not ticked on a new expense. Keyed by lowercase trip name. */
    tripMembersLeft: Map<String, List<String>> = emptyMap(),
    /** The order's tag when it was cancelled, sent back or swapped. */
    orderTag: String? = null,
    /** The order went wrong: cancelled (with the refund if it's already back), return or replacement. */
    onOrderIssue: ((com.justtrack.app.domain.ReturnKind, Long?) -> Unit)? = null,
) {
    val trackerColors = LocalTrackerColors.current
    val haptics = rememberJustTrackHaptics()
    val focusManager = LocalFocusManager.current
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val editing = request.editingTransaction
    var txType by remember(request.requestNonce) {
        mutableStateOf(
            when (request.type) {
                TransactionType.INCOME -> TransactionType.INCOME
                TransactionType.TRANSFER -> if (multiAccountEnabled) TransactionType.TRANSFER else TransactionType.EXPENSE
                TransactionType.EXPENSE -> TransactionType.EXPENSE
            },
        )
    }

    var expression by remember(request.requestNonce) {
        mutableStateOf(
            when {
                editing != null -> MoneyFormat.formatPlainNumber(editing.amountMinor)
                request.initialAmountMinor != null && request.initialAmountMinor > 0L ->
                    MoneyFormat.formatPlainNumber(request.initialAmountMinor)
                else -> ""
            },
        )
    }
    var description by remember(request.requestNonce) {
        mutableStateOf(editing?.description ?: request.initialDescription.orEmpty())
    }
    var dateEpochDay by remember(request.requestNonce) {
        mutableLongStateOf(editing?.dateEpochDay ?: request.initialEpochDay ?: LocalDate.now().toEpochDay())
    }
    var selectedAccountId by remember(request.requestNonce) {
        mutableLongStateOf(
            editing?.accountId
                ?: request.preselectedAccountId?.takeIf { id -> accounts.any { it.accountId == id } }
                ?: defaultAccountId
                ?: accounts.firstOrNull()?.accountId
                ?: 1L,
        )
    }
    var transferToAccountId by remember(request.requestNonce) {
        mutableLongStateOf(
            editing?.transferAccountId
                ?: accounts.firstOrNull { it.accountId != selectedAccountId }?.accountId
                ?: accounts.firstOrNull()?.accountId
                ?: 1L,
        )
    }
    var showToAccountMenu by remember { mutableStateOf(false) }
    var selectedCategoryId by remember(request.requestNonce) {
        mutableStateOf(request.preselectedCategoryId)
    }
    var suggestedCategoryId by remember(request.requestNonce) { mutableStateOf<Long?>(null) }
    var userManuallyPickedCategory by remember(request.requestNonce) {
        mutableStateOf(request.preselectedCategoryId != null)
    }
    var showCategoryPopup by remember(request.requestNonce) { mutableStateOf(false) }
    var showTripDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showAccountMenu by remember { mutableStateOf(false) }
    var tripTag by remember(request.requestNonce) {
        mutableStateOf(
            editing?.tripTag ?: if (editing == null && txType == TransactionType.EXPENSE) request.tripTag ?: activeTripTag else null,
        )
    }
    // Bought for a trip (trekking shoes for Himachal): your own spending, only tagged to the trip.
    var boughtFor by remember(request.requestNonce) { mutableStateOf(editing?.boughtForTrip) }
    var excludeFromBudget by remember(request.requestNonce) {
        mutableStateOf(
            editing?.excludeFromBudget ?: (tripTag != null),
        )
    }
    var tripSplitEnabled by remember(request.requestNonce) {
        mutableStateOf(editing?.tripSplitWith?.isNotBlank() == true || editing?.tripPaidBy?.isNotBlank() == true)
    }
    var tripPaidBy by remember(request.requestNonce) {
        mutableStateOf(editing?.tripPaidBy?.takeIf { it.isNotBlank() })
    }
    var selectedTripMembers by remember(request.requestNonce) {
        mutableStateOf(
            editing?.tripSplitWith
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty(),
        )
    }
    val initialExplicitShares = remember(request.requestNonce) {
        TripSplitCodec.decodeShares(editing?.tripSplitShares)
    }
    /** Whether you shared a bill a friend paid. */
    var tripMeIn by remember(request.requestNonce) {
        mutableStateOf(editing?.tripPaidBy.isNullOrBlank() || (editing?.tripOwedMinor ?: 0L) > 0L)
    }
    var tripSplitMode by remember(request.requestNonce) {
        mutableStateOf(
            when {
                editing != null && !editing.tripPaidBy.isNullOrBlank() ->
                    FriendPaidSplit.modeOf(editing.amountMinor, editing.tripOwedMinor, initialExplicitShares, editing.tripPaidBy.orEmpty())
                initialExplicitShares.isNotEmpty() -> TripSplitMode.CUSTOM
                editing != null && editing.tripOwedMinor > 0L && editing.tripOwedMinor >= editing.amountMinor -> TripSplitMode.FULL_FOR_THEM
                else -> TripSplitMode.EQUAL
            },
        )
    }
    val splitTouched = remember(request.requestNonce) { androidx.compose.runtime.mutableStateListOf<String>() }
    val customShareInputs = remember(request.requestNonce) {
        mutableStateMapOf<String, String>().apply {
            initialExplicitShares.forEach { (k, v) ->
                put(k, MoneyFormat.formatPlainNumber(v))
            }
            if (editing != null && !editing.tripPaidBy.isNullOrBlank() && editing.tripOwedMinor > 0L) {
                put(SPLIT_ME, MoneyFormat.formatPlainNumber(editing.tripOwedMinor))
            }
        }
    }
    var inlineExtraMembers by remember(request.requestNonce) { mutableStateOf<List<String>>(emptyList()) }
    var showAddTripMemberDialog by remember { mutableStateOf(false) }

    val availableTripMembers = remember(tripTag, tripMembersByTrip, inlineExtraMembers, selectedTripMembers, tripPaidBy) {
        val base = tripTag?.let { tripMembersByTrip[it.trim().lowercase()] }.orEmpty()
        (base + inlineExtraMembers + selectedTripMembers + listOfNotNull(tripPaidBy)).distinctBy { it.lowercase() }
    }

    // Split with friends (outside trips): saved on the expense itself, so Friend Settle-Up picks it up
    // and adds to whatever that person already owes.
    val editingFriendSplit = editing != null && editing.tripTag.isNullOrBlank() &&
        (!editing.tripSplitWith.isNullOrBlank() || !editing.tripPaidBy.isNullOrBlank())
    var friendSplitOn by remember(request.requestNonce) { mutableStateOf(editingFriendSplit) }
    var splitFriends by remember(request.requestNonce) {
        mutableStateOf(
            if (!editingFriendSplit) {
                emptyList()
            } else {
                (editing?.tripSplitWith?.split(",").orEmpty() + listOfNotNull(editing?.tripPaidBy))
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
            },
        )
    }
    var splitPaidBy by remember(request.requestNonce) {
        mutableStateOf(if (editingFriendSplit) editing?.tripPaidBy?.trim()?.takeIf { it.isNotEmpty() } else null)
    }
    val splitCustomInputs = remember(request.requestNonce) {
        mutableStateMapOf<String, String>().apply {
            if (editingFriendSplit && editing != null) {
                if (!editing.tripPaidBy.isNullOrBlank()) {
                    put(SPLIT_ME, MoneyFormat.formatPlainNumber(editing.tripOwedMinor.coerceAtMost(editing.amountMinor)))
                } else {
                    val shares = TripSplitCodec.decodeShares(editing.tripSplitShares)
                    shares.forEach { (k, v) -> put(k, MoneyFormat.formatPlainNumber(v)) }
                    val mine = editing.amountMinor + editing.tripSettledMinor - shares.values.sum()
                    // Your part even when it's nothing (you paid it all for them), so the boxes open as saved.
                    put(SPLIT_ME, MoneyFormat.formatPlainNumber(mine.coerceAtLeast(0L)))
                }
            }
        }
    }
    var splitCustom by remember(request.requestNonce) {
        mutableStateOf(
            editingFriendSplit && editing != null && editing.tripPaidBy.isNullOrBlank() && run {
                val shares = TripSplitCodec.decodeShares(editing.tripSplitShares)
                val gross = editing.amountMinor + editing.tripSettledMinor
                val (_, equal) = TripSplitCodec.computeEqualShares(gross, shares.keys.toList(), includeSelf = true)
                shares.isNotEmpty() && shares != equal
            } || (editingFriendSplit && editing?.tripPaidBy?.isNotBlank() == true),
        )
    }
    var splitNameDraft by remember(request.requestNonce) { mutableStateOf("") }

    fun parseMinor(raw: String?): Long =
        raw?.trim()?.replace(",", "")?.toBigDecimalOrNull()
            ?.multiply(BigDecimal(100))
            ?.setScale(0, RoundingMode.HALF_UP)
            ?.toLong()
            ?.coerceAtLeast(0L)
            ?: 0L

    fun splitChoices(): List<Any?> = listOf(
        txType, tripTag, tripSplitEnabled, tripPaidBy, tripMeIn, selectedTripMembers, tripSplitMode, customShareInputs.toMap(),
        friendSplitOn, splitFriends, splitPaidBy, splitCustom, splitCustomInputs.toMap(),
    )
    val splitChoicesAtStart = remember(request.requestNonce) { splitChoices() }

    data class TripSplitPayload(
        val splitWith: String?,
        val owedMinor: Long,
        val splitShares: String?,
        val paidBy: String?,
        val isValid: Boolean = true,
        /** When set, the expense is saved with this amount instead of the typed total. */
        val amountOverride: Long? = null,
        /** Not yet given to anyone, when a friend paid. */
        val leftMinor: Long = 0L,
    )

    fun computeFriendSplitPayload(totalMinor: Long): TripSplitPayload {
        val friends = splitFriends
        val payer = splitPaidBy?.takeIf { p -> friends.any { it.equals(p, ignoreCase = true) } }
        if (payer != null) {
            // A friend paid: you owe them your share, and only your share is your expense.
            val myShare = if (splitCustom) {
                parseMinor(splitCustomInputs[SPLIT_ME])
            } else {
                totalMinor / (friends.size + 1)
            }
            return TripSplitPayload(
                splitWith = payer,
                owedMinor = myShare,
                splitShares = null,
                paidBy = payer,
                isValid = myShare in 1L..totalMinor,
                amountOverride = myShare,
            )
        }
        if (!splitCustom) {
            val (owed, shares) = TripSplitCodec.computeEqualShares(totalMinor, friends, includeSelf = true)
            return TripSplitPayload(friends.joinToString(","), owed, TripSplitCodec.encodeShares(shares), null, owed > 0L)
        }
        val parsed = linkedMapOf<String, Long>()
        friends.forEach { f -> parseMinor(splitCustomInputs[f]).takeIf { it > 0L }?.let { parsed[f] = it } }
        val owed = parsed.values.sum()
        val mine = parseMinor(splitCustomInputs[SPLIT_ME])
        return TripSplitPayload(
            splitWith = parsed.keys.joinToString(",").takeIf { it.isNotEmpty() },
            owedMinor = owed,
            splitShares = TripSplitCodec.encodeShares(parsed),
            paidBy = null,
            isValid = owed > 0L && owed + mine == totalMinor,
        )
    }

    fun computeTripSplitPayload(totalMinor: Long): TripSplitPayload {
        if (editing != null && totalMinor == editing.amountMinor && splitChoices() == splitChoicesAtStart &&
            (tripSplitEnabled || friendSplitOn) && !(editing.needsSharers && tripSplitMode == TripSplitMode.EQUAL)
        ) {
            // Nothing about the split changed, so it is saved exactly as it was.
            return TripSplitPayload(editing.tripSplitWith, editing.tripOwedMinor, editing.tripSplitShares, editing.tripPaidBy)
        }
        if (txType == TransactionType.EXPENSE && tripTag == null && friendSplitOn && splitFriends.isNotEmpty()) {
            return computeFriendSplitPayload(totalMinor)
        }
        if (txType != TransactionType.EXPENSE || tripTag == null || !tripSplitEnabled) {
            return TripSplitPayload(null, 0L, null, null, true)
        }
        val payer = tripPaidBy?.trim()?.takeIf { it.isNotEmpty() }
        if (payer != null) {
            val split = FriendPaidSplit.plan(
                totalMinor = totalMinor,
                people = selectedTripMembers,
                meIn = tripMeIn,
                mode = tripSplitMode,
                custom = selectedTripMembers.associateWith { parseMinor(customShareInputs[it]) },
                customMineMinor = parseMinor(customShareInputs[SPLIT_ME]),
            )
            return TripSplitPayload(
                splitWith = split.others.keys.joinToString(",").ifEmpty { payer },
                owedMinor = split.mineMinor,
                splitShares = TripSplitCodec.encodeShares(split.others),
                paidBy = payer,
                isValid = split.valid,
                leftMinor = split.leftMinor,
            )
        }

        if (selectedTripMembers.isEmpty()) {
            return TripSplitPayload(null, 0L, null, null, true)
        }
        return when (tripSplitMode) {
            TripSplitMode.EQUAL -> {
                val (owed, shares) = TripSplitCodec.computeEqualShares(totalMinor, selectedTripMembers, includeSelf = true)
                TripSplitPayload(selectedTripMembers.joinToString(","), owed, TripSplitCodec.encodeShares(shares), null, true)
            }
            TripSplitMode.FULL_FOR_THEM -> {
                val (owed, shares) = TripSplitCodec.computeEqualShares(totalMinor, selectedTripMembers, includeSelf = false)
                TripSplitPayload(selectedTripMembers.joinToString(","), owed, TripSplitCodec.encodeShares(shares), null, true)
            }
            TripSplitMode.CUSTOM -> {
                val parsed = linkedMapOf<String, Long>()
                selectedTripMembers.forEach { member ->
                    val raw = customShareInputs[member]?.trim()?.replace(",", "").orEmpty()
                    val minor = raw.toBigDecimalOrNull()
                        ?.multiply(BigDecimal(100))
                        ?.setScale(0, RoundingMode.HALF_UP)
                        ?.toLong()
                        ?.coerceAtLeast(0L)
                        ?: 0L
                    if (minor > 0L) parsed[member] = minor
                }
                val owed = parsed.values.sum()
                val valid = owed in 1L..totalMinor
                val activeMembers = parsed.keys.toList()
                TripSplitPayload(
                    splitWith = activeMembers.joinToString(",").takeIf { it.isNotEmpty() },
                    owedMinor = owed.coerceAtMost(totalMinor),
                    splitShares = TripSplitCodec.encodeShares(parsed),
                    paidBy = null,
                    isValid = valid,
                )
            }
        }
    }

    val filteredCategories = remember(categories, txType) {
        val targetType = if (txType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        categories.filter { it.type == targetType }
    }

    // Suggest a category from the note text.
    LaunchedEffect(description, txType, smartNoteEnabled) {
        if (!smartNoteEnabled || description.trim().length < 2) {
            suggestedCategoryId = null
            return@LaunchedEffect
        }
        delay(180)
        val match = onSuggestCategoryForNote(txType, description)
        suggestedCategoryId = match
        if (match != null && !userManuallyPickedCategory) {
            selectedCategoryId = match
        }
    }

    val activeCategory = filteredCategories.firstOrNull { it.id == selectedCategoryId }
    val suggestedCategory = filteredCategories.firstOrNull { it.id == suggestedCategoryId }
    val selectedAccount = accounts.firstOrNull { it.accountId == selectedAccountId } ?: accounts.firstOrNull()
    val transferToAccount = accounts.firstOrNull { it.accountId == transferToAccountId }
        ?: accounts.firstOrNull { it.accountId != selectedAccount?.accountId }
        ?: selectedAccount
    val activeCurrency = selectedAccount?.currency ?: defaultCurrency
    var entryCurrency by remember(request.requestNonce, activeCurrency) { mutableStateOf(activeCurrency) }
    var showCurrencyMenu by remember { mutableStateOf(false) }
    var showRateDialog by remember { mutableStateOf(false) }
    var customRate by remember(request.requestNonce, entryCurrency, activeCurrency) {
        mutableStateOf(CurrencyConverter.defaultRate(entryCurrency, activeCurrency))
    }

    fun computeEffectiveMinor(rawMinor: Long): Long {
        if (entryCurrency.equals(activeCurrency, ignoreCase = true)) return rawMinor
        return CurrencyConverter.convertMinor(rawMinor, customRate)
    }

    fun computeEffectiveDescription(rawDesc: String, rawForeignMinor: Long): String {
        val trimmed = rawDesc.trim()
        if (entryCurrency.equals(activeCurrency, ignoreCase = true)) return trimmed
        val foreignTag = MoneyFormat.format(rawForeignMinor, entryCurrency)
        return if (trimmed.contains(foreignTag)) trimmed
        else if (trimmed.isEmpty()) foreignTag
        else "$trimmed ($foreignTag)"
    }

    val evaluatedMinor = CalculatorEngine.evaluateMinor(expression)
    val hasExprOperator = CalculatorEngine.hasPendingOperator(expression)
    val accentColor = when (txType) {
        TransactionType.INCOME -> trackerColors.income
        TransactionType.TRANSFER -> trackerColors.transfer
        TransactionType.EXPENSE -> trackerColors.expense
    }

    if (showDatePicker) {
        val initialMillis = LocalDate.ofEpochDay(dateEpochDay)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        dateEpochDay = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                            .toEpochDay()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }


    if (showTripDialog) {
        var tripDraft by remember { mutableStateOf(tripTag ?: boughtFor ?: "") }
        var excludeDraft by remember { mutableStateOf(if (tripTag != null) excludeFromBudget else true) }
        var forDraft by remember { mutableStateOf(tripTag == null && boughtFor != null) }
        AlertDialog(
            onDismissRequest = { showTripDialog = false },
            title = { Text("Trip") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = tripDraft,
                        onValueChange = { tripDraft = it },
                        label = { Text("Trip name") },
                        placeholder = { Text("e.g. Himachal, Goa") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (existingTripNames.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            existingTripNames.forEach { existing ->
                                FilterChip(
                                    selected = tripDraft.equals(existing, ignoreCase = true),
                                    onClick = { tripDraft = existing },
                                    label = { Text(existing) },
                                )
                            }
                        }
                    }
                    // Spent on the trip, or bought for it (trekking shoes): one row, one line saying what it means.
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf("On the trip", "Bought for it").forEachIndexed { i, label ->
                            SegmentedButton(
                                selected = forDraft == (i == 1),
                                onClick = { forDraft = i == 1 },
                                shape = SegmentedButtonDefaults.itemShape(i, 2),
                                icon = {},
                                label = { Text(label, maxLines = 1) },
                            )
                        }
                    }
                    Text(
                        if (forDraft) "Your own spending, kept out of the trip's total and split" else "Counts in the trip's total and split",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!forDraft) Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { excludeDraft = !excludeDraft },
                    ) {
                        Checkbox(
                            checked = excludeDraft,
                            onCheckedChange = { excludeDraft = it },
                        )
                        Text(
                            text = "Leave out of the monthly budget",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = tripDraft.trim().takeIf { it.isNotEmpty() }
                        tripTag = cleaned?.takeIf { !forDraft }
                        boughtFor = cleaned?.takeIf { forDraft }
                        excludeFromBudget = if (tripTag != null) excludeDraft else false
                        showTripDialog = false
                    },
                ) { Text("Apply") }
            },
            dismissButton = {
                Row {
                    if (tripTag != null || boughtFor != null) {
                        TextButton(onClick = {
                            tripTag = null
                            boughtFor = null
                            excludeFromBudget = false
                            showTripDialog = false
                        }) { Text("Clear") }
                    }
                    TextButton(onClick = { showTripDialog = false }) { Text("Cancel") }
                }
            },
        )
    }

    // Taller Category Picker Popup
    /** When cards are hidden, the card already on an entry is left as it is. */
    // Which app it went through (Swiggy, Rapido...), offered for food, groceries, rides and shopping.
    val viaGroup = if (txType != TransactionType.EXPENSE) null else
        SpendVia.groupFor(categories.firstOrNull { it.id == selectedCategoryId }?.name)
    var via by remember(request.requestNonce) { mutableStateOf(editing?.via) }
    var viaPicked by remember(request.requestNonce) { mutableStateOf(editing != null) }
    LaunchedEffect(viaGroup, selectedCategoryId, description) {
        if (viaGroup == null || viaPicked) return@LaunchedEffect
        // Only the note picks one: online or not is asked each time, never taken from last time.
        via = SpendVia.guess(viaGroup, description)?.key
    }
    var onlineTapped by remember(request.requestNonce) { mutableStateOf<Boolean?>(null) }
    val online = onlineTapped ?: (via != null && SpendVia.of(via)?.let { !SpendVia.isOffline(it) } ?: (via !in SpendVia.OFFLINE))
    // A category with no apps of its own (Friends) keeps what the entry was saved with.
    fun viaToSave(): String? = if (viaGroup == null) editing?.via?.takeIf { txType == TransactionType.EXPENSE } else via?.takeIf { key -> viaGroup != null && SpendVia.options(viaGroup).any { it.key == key } }

    // The card it was paid with stays on offer while editing, even if the note no longer matches.
    val cardOnOffer = if (txType != TransactionType.EXPENSE) null else {
        cards.cards.firstOrNull { it.card.id == editing?.cardId }
            ?: Cards.toPayWith(cards.cards, description, selectedCategoryId, defaultCurrency)
            // A bus or metro ride may go on the metro card: offer it, not ticked.
            ?: cards.cards.firstOrNull { it.card.kind == CardKind.METRO }?.takeIf { viaGroup == ViaGroup.TRANSPORT && via in RIDES_ON_CARD }
    }
    val offeredByRide = cardOnOffer != null && editing?.cardId != cardOnOffer.card.id &&
        Cards.toPayWith(cards.cards, description, selectedCategoryId, defaultCurrency) == null
    var cardTicked by remember(request.requestNonce) { mutableStateOf<Boolean?>(null) }
    val paysWithCard = cardOnOffer != null &&
        (cardTicked ?: if (editing != null) editing.cardId == cardOnOffer.card.id else (!offeredByRide && remember(cardOnOffer.card.id) { cards.usedLastTime(cardOnOffer.card) }))

    // A metro ride's stations: the note fills them in until one is picked by hand.
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    var fromStop by remember(request.requestNonce) { mutableStateOf(editing?.fromStop) }
    var toStop by remember(request.requestNonce) { mutableStateOf(editing?.toStop) }
    var stopsByHand by remember(request.requestNonce) { mutableStateOf(editing?.fromStop != null || editing?.toStop != null) }
    // A metro ride: Via says so, the metro card paid, or the note says "metro" (older rides had no Via).
    val isMetroRide = metro.enabled && txType == TransactionType.EXPENSE && (
        via == "metro" ||
            (via == null && paysWithCard && cardOnOffer?.card?.kind == CardKind.METRO) ||
            (via == null && METRO_WORD.containsMatchIn(description))
        )

    fun payWithCardId(): Long? = if (cardOnOffer != null) cardOnOffer.card.id.takeIf { paysWithCard } else editing?.cardId

    if (showCategoryPopup) {
        val popupSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCategoryPopup = false },
            sheetState = popupSheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(
                    text = if (txType == TransactionType.INCOME) "Choose Income Category" else "Choose Expense Category",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(bottom = 12.dp, start = 4.dp),
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 440.dp, max = 570.dp),
                ) {
                    items(filteredCategories, key = { it.id }) { category ->
                        val isSelected = category.id == selectedCategoryId
                        val catColor = Color(category.colorHex)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isSelected) catColor.copy(alpha = 0.18f)
                                    else MaterialTheme.colorScheme.surfaceContainerLow,
                                )
                                .border(
                                    width = if (isSelected) 2.dp else 0.dp,
                                    color = if (isSelected) catColor else Color.Transparent,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable {
                                    // Only picks it: the entry waits for Save, so the account, ordered-online
                                    // app, split and the rest can still be set after changing the category.
                                    haptics.tick()
                                    selectedCategoryId = category.id
                                    userManuallyPickedCategory = true
                                    showCategoryPopup = false
                                }
                                .padding(vertical = 14.dp, horizontal = 6.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(catColor.copy(alpha = 0.2f)),
                            ) {
                                Icon(
                                    imageVector = CategoryIconCatalog.iconFor(category.iconKey),
                                    contentDescription = category.name,
                                    tint = catColor,
                                    modifier = Modifier.size(27.dp),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = category.name,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.5.sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    var noteFieldFocused by remember { mutableStateOf(false) }
    val noteKey = remember(description) { ItemPresetMatcher.normalizeKey(description) }
    val alreadyPinnedExact = remember(noteKey, itemSuggestions) {
        noteKey.isNotEmpty() && itemSuggestions.any { it.isPinned && it.normalizedKey == noteKey }
    }
    val fuzzyMatches = remember(description, itemSuggestions, txType) {
        if (txType == TransactionType.TRANSFER) {
            emptyList()
        } else {
            ItemPresetMatcher.suggestMatches(
                query = description,
                candidates = itemSuggestions.filter { it.txType == txType },
                limit = 10,
            ).filterNot {
                description.trim().equals(it.title.trim(), ignoreCase = true)
            }
        }
    }
    // Shown only while the note field has focus, floating over the content below, so the
    // keypad never moves and never needs a scroll.
    // The note picked from the list; the list stays closed until the note is edited again.
    var pickedSuggestion by remember { mutableStateOf<String?>(null) }
    // Closed with the arrow in the note field; stays closed until it's opened again.
    var suggestionsHidden by remember(request.requestNonce) { mutableStateOf(false) }
    val hasSuggestions = txType != TransactionType.TRANSFER && fuzzyMatches.isNotEmpty() && description != pickedSuggestion
    val showSuggestionsBox = hasSuggestions && noteFieldFocused && !suggestionsHidden
    var noteFieldBounds by remember { mutableStateOf<Rect?>(null) }
    var entryRootOrigin by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        // Its own window, so it doesn't get the app's dark status bar icons: they'd be white on a light page.
        val entryView = androidx.compose.ui.platform.LocalView.current
        val lightPage = MaterialTheme.colorScheme.background.luminance() > 0.5f
        androidx.compose.runtime.SideEffect {
            (entryView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.let { w ->
                androidx.core.view.WindowCompat.getInsetsController(w, entryView).apply { isAppearanceLightStatusBars = lightPage; isAppearanceLightNavigationBars = lightPage }
            }
        }
        // The dialog is its own window: focus and the keyboard must be handled with its own instances.
        @Suppress("NAME_SHADOWING")
        val focusManager = LocalFocusManager.current
        @Suppress("NAME_SHADOWING")
        val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize().onGloballyPositioned { entryRootOrigin = it.positionInRoot() }) {
            val entryLayout = LocalWindowLayout.current
            val formContent: @Composable ColumnScope.() -> Unit = {
                // Clean Header (No Expense/Income/Transfer clutter)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = when {
                            editing != null && txType == TransactionType.INCOME -> "Edit Income"
                            editing != null && txType == TransactionType.TRANSFER -> "Edit Transfer"
                            editing != null -> "Edit Expense"
                            txType == TransactionType.INCOME -> "New Income"
                            txType == TransactionType.TRANSFER -> "New Transfer"
                            else -> "New Expense"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = accentColor,
                        modifier = Modifier.weight(1f),
                    )
                    if (editing != null) {
                        IconButton(onClick = { onDelete(editing.id) }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete",
                                tint = trackerColors.expense,
                            )
                        }
                    }
                }

                // Cancel / Returned / Replace are for orders: things bought or booked, not rides or everyday spends.
                val anOrder = orderTag != null || (!isMetroRide && viaGroup != null && viaGroup != ViaGroup.TRANSPORT)
                if (editing != null && editing.type == TransactionType.EXPENSE && onOrderIssue != null && anOrder) {
                    com.justtrack.app.ui.returns.OrderIssueRow(editing.amountMinor, editing.currency, orderTag) { kind, back ->
                        onOrderIssue(kind, back)
                        onDismiss()
                    }
                }

                if (multiAccountEnabled && editing == null && accounts.size >= 2) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        listOf(
                            TransactionType.EXPENSE to "Expense",
                            TransactionType.INCOME to "Income",
                            TransactionType.TRANSFER to "Transfer",
                        ).forEach { (typeOption, label) ->
                            FilterChip(
                                selected = txType == typeOption,
                                onClick = {
                                    haptics.tick()
                                    txType = typeOption
                                    if (typeOption != TransactionType.TRANSFER && selectedCategoryId != null) {
                                        val belongs = categories.any {
                                            it.id == selectedCategoryId &&
                                                it.type == if (typeOption == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                                        }
                                        if (!belongs) selectedCategoryId = null
                                    }
                                },
                                label = { Text(label, maxLines = 1) },
                            )
                        }
                    }
                }

                request.sourceBill?.let { bill ->
                    val nextDue = remember(bill) {
                        LocalDate.ofEpochDay(BillingCycleHelper.advance(bill))
                            .format(DateTimeFormatter.ofPattern("d MMM"))
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Paying ${bill.name} · next due moves to $nextDue",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                request.receipt?.let { receipt ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (receipt.warning) trackerColors.expenseContainer else MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = if (receipt.warning) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text(
                                receipt.note,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                            )
                            receipt.otherAmountMinor?.let { other ->
                                val typed = MoneyFormat.formatPlainNumber(other)
                                if (expression != typed) {
                                    TextButton(onClick = { expression = typed }) { Text("Or ${MoneyFormat.format(other, activeCurrency)}?") }
                                }
                            }
                        }
                    }
                }

                // Date, Account & Split Chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    AssistChip(
                        onClick = { showDatePicker = true },
                        leadingIcon = {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            val d = LocalDate.ofEpochDay(dateEpochDay)
                            val today = LocalDate.now()
                            val text = when {
                                d == today -> "Today"
                                d == today.minusDays(1) -> "Yesterday"
                                d == today.plusDays(1) -> "Scheduled • Tomorrow"
                                d.isAfter(today) -> "Scheduled • ${d.format(DateTimeFormatter.ofPattern("dd MMM"))}"
                                else -> d.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                            }
                            Text(text)
                        },
                    )

                    if (multiAccountEnabled && accounts.isNotEmpty() && txType != TransactionType.TRANSFER) {
                        // Paid with the metro card, the money comes off the card, so that's what it says and not a bank.
                        val fromCard = cardOnOffer?.card?.takeIf { paysWithCard && tripPaidBy == null && splitPaidBy == null }
                        // A friend's money: none of your accounts is touched, so there's nothing to pick.
                        val friendPays = txType == TransactionType.EXPENSE && if (tripTag != null) tripSplitEnabled && !tripPaidBy.isNullOrBlank()
                        else friendSplitOn && splitPaidBy?.let { p -> splitFriends.any { it.equals(p, ignoreCase = true) } } == true
                        Box {
                            FilterChip(
                                selected = false,
                                enabled = !friendPays,
                                onClick = { showAccountMenu = true },
                                leadingIcon = {
                                    if (fromCard != null) {
                                        com.justtrack.app.ui.cards.TinyCard(fromCard)
                                    } else if (selectedAccount?.cardId != null) {
                                        CreditThumb(selectedAccount.name)
                                    } else {
                                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                },
                                label = { Text(fromCard?.name ?: selectedAccount?.name ?: "Account", maxLines = 1) },
                            )
                            DropdownMenu(
                                expanded = showAccountMenu,
                                onDismissRequest = { showAccountMenu = false },
                            ) {
                                accounts.forEach { acc ->
                                    DropdownMenuItem(
                                        text = { AccountChoice(acc) },
                                        onClick = {
                                            selectedAccountId = acc.accountId
                                            if (fromCard != null) cardTicked = false
                                            showAccountMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    if (txType == TransactionType.EXPENSE && (tripsShown || tripTag != null || boughtFor != null)) {
                        FilterChip(
                            selected = tripTag != null || boughtFor != null,
                            onClick = {
                                focusManager.clearFocus()
                                showTripDialog = true
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.FlightTakeoff, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(tripTag ?: boughtFor?.let { "For $it" } ?: "Trip Tag") },
                        )
                        if (tripTag != null) {
                            FilterChip(
                                selected = tripSplitEnabled,
                                onClick = {
                                    haptics.tick()
                                    focusManager.clearFocus()
                                    val next = !tripSplitEnabled
                                    tripSplitEnabled = next
                                    if (next && selectedTripMembers.isEmpty() && availableTripMembers.isNotEmpty()) {
                                        val left = tripMembersLeft[tripTag?.trim()?.lowercase()].orEmpty()
                                        selectedTripMembers = availableTripMembers.filter { m -> left.none { it.equals(m, ignoreCase = true) } }
                                    }
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = {
                                    Text(
                                        if (tripSplitEnabled && selectedTripMembers.isNotEmpty()) {
                                            "For ${selectedTripMembers.joinToString(", ")}"
                                        } else {
                                            "Trip Split"
                                        },
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }

                    if (txType == TransactionType.EXPENSE && editing == null) {
                        Box {
                            FilterChip(
                                selected = !entryCurrency.equals(activeCurrency, ignoreCase = true),
                                onClick = { showCurrencyMenu = true },
                                label = { Text(entryCurrency, maxLines = 1) },
                            )
                            DropdownMenu(
                                expanded = showCurrencyMenu,
                                onDismissRequest = { showCurrencyMenu = false },
                            ) {
                                CurrencyConverter.supportedCurrencies.forEach { cur ->
                                    DropdownMenuItem(
                                        text = { Text("$cur (${MoneyFormat.symbolFor(cur).trim()})") },
                                        onClick = {
                                            entryCurrency = cur
                                            customRate = CurrencyConverter.defaultRate(cur, activeCurrency)
                                            showCurrencyMenu = false
                                        },
                                    )
                                }
                            }
                        }
                        if (tripTag == null && settleUpShown) {
                            FilterChip(
                                selected = friendSplitOn,
                                onClick = {
                                    haptics.tick()
                                    focusManager.clearFocus()
                                    friendSplitOn = !friendSplitOn
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = {
                                    Text(
                                        if (friendSplitOn && splitFriends.isNotEmpty()) {
                                            "Split with ${splitFriends.size + 1}"
                                        } else {
                                            "Split"
                                        },
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }
                }

                if (!entryCurrency.equals(activeCurrency, ignoreCase = true)) {
                    val rawForeign = evaluatedMinor ?: 0L
                    val converted = if (rawForeign > 0L) computeEffectiveMinor(rawForeign) else 0L
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                    ) {
                        Text(
                            text = if (converted > 0L) {
                                "≈ ${MoneyFormat.format(converted, activeCurrency)} (1 $entryCurrency = ${CurrencyConverter.formatRate(customRate)} $activeCurrency)"
                            } else {
                                "Rate: 1 $entryCurrency = ${CurrencyConverter.formatRate(customRate)} $activeCurrency"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        TextButton(
                            onClick = { showRateDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text("Edit Rate", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                if (showRateDialog) {
                    var rateDraft by remember { mutableStateOf(CurrencyConverter.formatRate(customRate)) }
                    AlertDialog(
                        onDismissRequest = { showRateDialog = false },
                        title = { Text("Exchange Rate") },
                        text = {
                            OutlinedTextField(
                                value = rateDraft,
                                onValueChange = { rateDraft = it },
                                label = { Text("1 $entryCurrency in $activeCurrency") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        confirmButton = {
                            val parsed = rateDraft.trim().toDoubleOrNull()
                            Button(
                                enabled = parsed != null && parsed > 0.0,
                                onClick = {
                                    if (parsed != null) customRate = parsed
                                    showRateDialog = false
                                },
                            ) { Text("Apply") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showRateDialog = false }) { Text("Cancel") }
                        },
                    )
                }

                if (txType == TransactionType.TRANSFER && multiAccountEnabled) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = trackerColors.transfer.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { showAccountMenu = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(selectedAccount?.name ?: "From", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                DropdownMenu(
                                    expanded = showAccountMenu,
                                    onDismissRequest = { showAccountMenu = false },
                                ) {
                                    accounts.forEach { acc ->
                                        DropdownMenuItem(
                                            text = { AccountChoice(acc) },
                                            onClick = {
                                                selectedAccountId = acc.accountId
                                                if (transferToAccountId == acc.accountId) {
                                                    transferToAccountId = accounts.firstOrNull { it.accountId != acc.accountId }?.accountId ?: acc.accountId
                                                }
                                                showAccountMenu = false
                                            },
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = {
                                    haptics.tick()
                                    val oldFrom = selectedAccountId
                                    val oldTo = transferToAccount?.accountId ?: oldFrom
                                    selectedAccountId = oldTo
                                    transferToAccountId = oldFrom
                                },
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap accounts", tint = trackerColors.transfer)
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { showToAccountMenu = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(transferToAccount?.name ?: "To", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                DropdownMenu(
                                    expanded = showToAccountMenu,
                                    onDismissRequest = { showToAccountMenu = false },
                                ) {
                                    accounts.forEach { acc ->
                                        DropdownMenuItem(
                                            text = { AccountChoice(acc) },
                                            onClick = {
                                                transferToAccountId = acc.accountId
                                                showToAccountMenu = false
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (editing != null && editing.tripSettledMinor > 0L) {
                    val originalPaid = editing.amountMinor + editing.tripSettledMinor
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Originally paid ${MoneyFormat.format(originalPaid, activeCurrency)} • ${MoneyFormat.format(editing.tripSettledMinor, activeCurrency)} settled back",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                AnimatedVisibility(visible = txType == TransactionType.EXPENSE && tripTag == null && friendSplitOn) {
                    FriendSplitPanel(
                        totalMinor = computeEffectiveMinor(evaluatedMinor ?: 0L),
                        currency = activeCurrency,
                        friends = splitFriends,
                        suggestions = friendSuggestions,
                        nameDraft = splitNameDraft,
                        onNameDraftChange = { splitNameDraft = it },
                        onAddFriend = { name ->
                            val clean = name.trim()
                            if (clean.isNotEmpty()) {
                                // Reuse the existing spelling so balances merge with that person.
                                val canonical = friendSuggestions.firstOrNull { it.equals(clean, ignoreCase = true) } ?: clean
                                if (splitFriends.none { it.equals(canonical, ignoreCase = true) }) {
                                    splitFriends = splitFriends + canonical
                                }
                            }
                            splitNameDraft = ""
                        },
                        onRemoveFriend = { name ->
                            splitFriends = splitFriends.filterNot { it.equals(name, ignoreCase = true) }
                            if (splitPaidBy.equals(name, ignoreCase = true)) splitPaidBy = null
                            splitCustomInputs.remove(name)
                        },
                        paidBy = splitPaidBy,
                        onPaidByChange = { splitPaidBy = it },
                        custom = splitCustom,
                        onCustomChange = { custom ->
                            splitCustom = custom
                            if (custom) {
                                val total = computeEffectiveMinor(evaluatedMinor ?: 0L)
                                val (_, eq) = TripSplitCodec.computeEqualShares(total, splitFriends, includeSelf = true)
                                splitCustomInputs.clear()
                                eq.forEach { (k, v) -> splitCustomInputs[k] = MoneyFormat.formatPlainNumber(v) }
                                splitCustomInputs[SPLIT_ME] = MoneyFormat.formatPlainNumber((total - eq.values.sum()).coerceAtLeast(0L))
                            }
                        },
                        customInputs = splitCustomInputs,
                        isValid = computeFriendSplitPayload(computeEffectiveMinor(evaluatedMinor ?: 0L)).isValid,
                        parseMinor = ::parseMinor,
                    )
                }

                AnimatedVisibility(visible = txType == TransactionType.EXPENSE && tripTag != null && tripSplitEnabled) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = if (tripPaidBy == null) "Split with" else "Shared by",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                            ) {
                                if (tripPaidBy != null) {
                                    FilterChip(
                                        selected = tripMeIn,
                                        onClick = {
                                            haptics.tick()
                                            tripMeIn = !tripMeIn
                                        },
                                        label = { Text("Me") },
                                    )
                                } else if (availableTripMembers.size >= 2) {
                                    val allSelected = selectedTripMembers.size == availableTripMembers.size
                                    FilterChip(
                                        selected = allSelected,
                                        onClick = {
                                            haptics.tick()
                                            selectedTripMembers = if (allSelected) emptyList() else availableTripMembers
                                        },
                                        label = { Text("All (${availableTripMembers.size})") },
                                    )
                                }
                                availableTripMembers.forEach { member ->
                                    val isChosen = selectedTripMembers.any { it.equals(member, ignoreCase = true) }
                                    FilterChip(
                                        selected = isChosen,
                                        onClick = {
                                            haptics.tick()
                                            selectedTripMembers = if (isChosen) {
                                                selectedTripMembers.filterNot { it.equals(member, ignoreCase = true) }
                                            } else {
                                                selectedTripMembers + member
                                            }
                                        },
                                        label = { Text(member) },
                                    )
                                }
                                AssistChip(
                                    onClick = { showAddTripMemberDialog = true },
                                    leadingIcon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                    label = { Text("Add") },
                                )
                            }
                            // Someone in the trip but not in this bill: say so, since their phone gets no share of it.
                            val leftOut = availableTripMembers.filter { m -> selectedTripMembers.none { it.equals(m, ignoreCase = true) } }
                            if (leftOut.isNotEmpty() && selectedTripMembers.isNotEmpty() && tripSplitMode != TripSplitMode.FULL_FOR_THEM) {
                                Text(
                                    text = "Not for ${leftOut.joinToString(", ")}. Leave them out only if this wasn't theirs.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
                                )
                            }
                            Text(
                                text = "Paid by",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                            ) {
                                FilterChip(
                                    selected = tripPaidBy == null,
                                    onClick = {
                                        haptics.tick()
                                        tripPaidBy = null
                                    },
                                    label = { Text("Me") },
                                )
                                availableTripMembers.forEach { member ->
                                    val isPayer = tripPaidBy.equals(member, ignoreCase = true)
                                    FilterChip(
                                        selected = isPayer,
                                        onClick = {
                                            haptics.tick()
                                            val first = tripPaidBy == null
                                            tripPaidBy = member
                                            // A friend paying is usually for the whole group: everyone in, you too,
                                            // so every phone gets its share. Untick anyone it wasn't for.
                                            if (first) {
                                                val left = tripMembersLeft[tripTag?.trim()?.lowercase()].orEmpty()
                                                selectedTripMembers = (selectedTripMembers + availableTripMembers.filter { m -> left.none { it.equals(m, ignoreCase = true) } })
                                                    .distinctBy { it.lowercase() }
                                                tripMeIn = true
                                            }
                                            if (selectedTripMembers.none { it.equals(member, ignoreCase = true) }) {
                                                selectedTripMembers = selectedTripMembers + member
                                            }
                                        },
                                        label = { Text(member) },
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                            ) {
                                TripSplitMode.entries.forEach { mode ->
                                    val labelText = if (tripPaidBy != null && mode == TripSplitMode.FULL_FOR_THEM) {
                                        "Full for me"
                                    } else {
                                        mode.label
                                    }
                                    FilterChip(
                                        selected = tripSplitMode == mode,
                                        onClick = {
                                            haptics.tick()
                                            tripSplitMode = mode
                                            if (mode == TripSplitMode.CUSTOM) {
                                                val amt = computeEffectiveMinor(evaluatedMinor ?: 0L)
                                                if (tripPaidBy != null) {
                                                    if (amt > 0L && (selectedTripMembers + SPLIT_ME).all { customShareInputs[it].isNullOrBlank() }) {
                                                        val equal = FriendPaidSplit.plan(amt, selectedTripMembers, tripMeIn, TripSplitMode.EQUAL)
                                                        equal.others.forEach { (m, share) -> customShareInputs[m] = MoneyFormat.formatPlainNumber(share) }
                                                        customShareInputs[SPLIT_ME] = MoneyFormat.formatPlainNumber(equal.mineMinor)
                                                    }
                                                } else if (amt > 0L && selectedTripMembers.isNotEmpty() && selectedTripMembers.all { customShareInputs[it].isNullOrBlank() }) {
                                                    val (_, shares) = TripSplitCodec.computeEqualShares(amt, selectedTripMembers, includeSelf = true)
                                                    shares.forEach { (m, shareMinor) ->
                                                        customShareInputs[m] = MoneyFormat.formatPlainNumber(shareMinor)
                                                    }
                                                }
                                            }
                                        },
                                        label = { Text(labelText, maxLines = 1) },
                                    )
                                }
                            }
                            val amt = computeEffectiveMinor(evaluatedMinor ?: 0L)
                            // Custom split: type only what you know; everyone you haven't typed shares what's left.
                            val splitKeys = (if (tripPaidBy == null || tripMeIn) listOf(SPLIT_ME) else emptyList()) + selectedTripMembers
                            fun rebalance() {
                                if (tripSplitMode != TripSplitMode.CUSTOM || amt <= 0L) return
                                val typed = splitKeys.filter { it in splitTouched }
                                val free = splitKeys - typed.toSet()
                                if (free.isEmpty()) return
                                val left = (amt - typed.sumOf { parseMinor(customShareInputs[it]) ?: 0L }).coerceAtLeast(0L)
                                val each = left / free.size
                                var extra = left - each * free.size
                                free.forEach { k ->
                                    val v = each + if (extra > 0) { extra--; 1 } else 0
                                    customShareInputs[k] = MoneyFormat.formatPlainNumber(v)
                                }
                            }
                            LaunchedEffect(amt, splitKeys, tripSplitMode) { rebalance() }
                            fun typeShare(key: String, value: String) {
                                customShareInputs[key] = value
                                if (key !in splitTouched) splitTouched.add(key)
                                if (splitKeys.all { customShareInputs[it].isNullOrBlank() }) splitTouched.clear()
                                rebalance()
                            }
                            val payload = computeTripSplitPayload(amt)
                            AnimatedVisibility(visible = tripSplitMode == TripSplitMode.CUSTOM && (tripPaidBy != null || selectedTripMembers.isNotEmpty())) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        "Type only the amounts you know. The rest is shared out by itself.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (tripPaidBy == null || tripMeIn) {
                                        OutlinedTextField(
                                            value = customShareInputs[SPLIT_ME] ?: "",
                                            onValueChange = { typeShare(SPLIT_ME, it) },
                                            supportingText = if (SPLIT_ME !in splitTouched) ({ Text("Worked out for you") }) else null,
                                            label = { Text("Your share (${MoneyFormat.symbolFor(activeCurrency)})") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    selectedTripMembers.forEach { member ->
                                        OutlinedTextField(
                                            value = customShareInputs[member] ?: "",
                                            onValueChange = { typeShare(member, it) },
                                            supportingText = if (member !in splitTouched) ({ Text("Worked out for you") }) else null,
                                            label = { Text("$member ${if (tripPaidBy == null) "owes" else "shared"} (${MoneyFormat.symbolFor(activeCurrency)})") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                            if (amt > 0L && (tripPaidBy != null || selectedTripMembers.isNotEmpty())) {
                                if (!payload.isValid) {
                                    Text(
                                        text = when {
                                            tripPaidBy == null -> "Share must be between 1 and total (${MoneyFormat.formatCompact(amt, activeCurrency)})"
                                            tripSplitMode == TripSplitMode.EQUAL -> "Pick who shared it"
                                            payload.leftMinor > 0L -> "${MoneyFormat.format(payload.leftMinor, activeCurrency)} left to share out"
                                            else -> "${MoneyFormat.format(-payload.leftMinor, activeCurrency)} more than the bill"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                } else if (tripPaidBy != null) {
                                    val unknown = !FriendPaidSplit.isComplete(amt, payload.owedMinor, payload.splitShares)
                                    Text(
                                        text = buildString {
                                            append(if (payload.owedMinor > 0L) "You owe $tripPaidBy ${MoneyFormat.formatCompact(payload.owedMinor, activeCurrency)}" else "None of it is yours")
                                            if (unknown) append(". Tick who shared the rest, then pick a split")
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                } else {
                                    val yourShare = (amt - payload.owedMinor).coerceAtLeast(0L)
                                    Text(
                                        text = "You ${MoneyFormat.formatCompact(yourShare, activeCurrency)} • Owes ${MoneyFormat.formatCompact(payload.owedMinor, activeCurrency)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                if (showAddTripMemberDialog) {
                    var memberDraft by remember { mutableStateOf("") }
                    AlertDialog(
                        onDismissRequest = { showAddTripMemberDialog = false },
                        title = { Text("Add Trip Member") },
                        text = {
                            OutlinedTextField(
                                value = memberDraft,
                                onValueChange = { memberDraft = it },
                                label = { Text("Friend's name (e.g. Rahul)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        confirmButton = {
                            Button(
                                enabled = memberDraft.trim().isNotEmpty(),
                                onClick = {
                                    val m = memberDraft.trim()
                                    if (availableTripMembers.none { it.equals(m, ignoreCase = true) }) {
                                        inlineExtraMembers = inlineExtraMembers + m
                                    }
                                    if (selectedTripMembers.none { it.equals(m, ignoreCase = true) }) {
                                        selectedTripMembers = selectedTripMembers + m
                                    }
                                    showAddTripMemberDialog = false
                                },
                            ) { Text("Add") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showAddTripMemberDialog = false }) { Text("Cancel") }
                        },
                    )
                }

                // Big Bold Amount Bar
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = accentColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp),
                    ) {
                        Text(
                            text = MoneyFormat.symbolFor(activeCurrency),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White.copy(alpha = 0.88f),
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                        ) {
                            Text(
                                text = if (expression.isEmpty()) "0" else expression,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (hasExprOperator && evaluatedMinor != null) {
                                Text(
                                    text = "= ${MoneyFormat.format(evaluatedMinor, activeCurrency)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.9f),
                                )
                            } else if (txType == TransactionType.EXPENSE && evaluatedMinor != null) {
                                val lifeHours = LifeHoursHelper.formatWorkHours(
                                    amountMinor = computeEffectiveMinor(evaluatedMinor),
                                    monthlyIncomeMinor = monthlyIncomeMinor,
                                    monthlyWorkHours = monthlyWorkHours,
                                )
                                if (lifeHours != null) {
                                    Text(
                                        text = "≈ $lifeHours",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.88f),
                                    )
                                }
                            }
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    onClick = {
                                        if (expression.isNotEmpty()) {
                                            expression = expression.dropLast(1)
                                        }
                                    },
                                    onLongClick = { expression = "" },
                                ),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Backspace,
                                contentDescription = "Backspace",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // Note Field + Pin Canonical Preset + Google-Style Fuzzy Suggestions

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    placeholder = {
                        Text(
                            when (txType) {
                                TransactionType.INCOME -> "Note (e.g. Salary, Freelance project)"
                                TransactionType.TRANSFER -> "Note (optional)"
                                else -> "Note (e.g. Groceries, Uber to office)"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.EditNote, contentDescription = null) },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                        if (hasSuggestions && noteFieldFocused) {
                            IconButton(onClick = { haptics.tick(); suggestionsHidden = !suggestionsHidden }) {
                                Icon(
                                    imageVector = if (suggestionsHidden) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = if (suggestionsHidden) "Show suggestions" else "Hide suggestions",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (txType != TransactionType.TRANSFER && description.trim().length >= 2) {
                            IconButton(
                                onClick = {
                                    haptics.confirm()
                                    if (alreadyPinnedExact) {
                                        onUnpinItemPreset(description.trim())
                                    } else {
                                        val amt = computeEffectiveMinor(evaluatedMinor ?: 0L)
                                        onPinItemPreset(
                                            description.trim(),
                                            selectedCategoryId,
                                            txType,
                                            amt,
                                            activeCurrency,
                                        )
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = if (alreadyPinnedExact) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkAdd,
                                    contentDescription = if (alreadyPinnedExact) "Remove from saved items" else "Save as a common item",
                                    tint = if (alreadyPinnedExact) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { noteFieldBounds = it.boundsInRoot() }
                        .onFocusChanged { noteFieldFocused = it.isFocused },
                )


                // Nothing to suggest once it's the category already chosen.
                AnimatedVisibility(visible = suggestedCategory != null && suggestedCategory?.id != selectedCategoryId) {
                    suggestedCategory?.let { sug ->
                        val catColor = Color(sug.colorHex)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            FilterChip(
                                selected = selectedCategoryId == sug.id,
                                onClick = {
                                    selectedCategoryId = sug.id
                                    userManuallyPickedCategory = true
                                    focusManager.clearFocus()
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Sell,
                                        contentDescription = null,
                                        tint = catColor,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = {
                                    Text("Suggested: ${sug.name}")
                                },
                            )
                        }
                    }
                }

                // Someone else paying means it wasn't your card.
                val someoneElsePaid = (tripTag != null && tripSplitEnabled && tripPaidBy != null) || (tripTag == null && friendSplitOn && splitPaidBy != null)
                // Hints, one at a time: a friend you owe > a friend paying back > a refund > a transfer.
                // Only on new entries, only on clear words or a friend's name. Closing one three times mutes that kind.
                val noteLc = description.lowercase()
                fun names(of: Collection<String>) = of.firstOrNull { name -> name.length >= 2 && Regex("\\b${Regex.escape(name.lowercase())}\\b").containsMatchIn(noteLc) }
                val fresh = editing == null && com.justtrack.app.Experiments.ON
                val owedTo = if (fresh && txType == TransactionType.EXPENSE) names(friendsYouOwe.keys) else null
                val payingBack = if (fresh && txType == TransactionType.INCOME) names(friendSuggestions) else null
                val looksRefund = fresh && txType == TransactionType.INCOME &&
                    Regex("\\b(refund\\w*|cancel\\w*|return\\w*|reversal|reversed|chargeback)\\b").containsMatchIn(noteLc)
                val looksTransfer = fresh && txType != TransactionType.TRANSFER && accounts.size > 1 &&
                    Regex("\\b(atm|withdraw\\w*|cash out|self transfer|own account|top ?up|add(ed)? money|wallet|credit card bill|cc bill|card bill|card payment|paid (my )?card)\\b").containsMatchIn(noteLc)
                var closedHere by remember(request.requestNonce) { mutableStateOf(setOf<String>()) }
                fun allowed(kind: String) = kind !in closedHere && hintsEnabled && kind !in mutedHints
                val hint = when {
                    owedTo != null && allowed("owe") -> "owe"
                    payingBack != null && allowed("payback") -> "payback"
                    // A refund from the tracker always offers its way.
                    looksRefund && (request.sourceRefund != null || allowed("refund")) && "refund" !in closedHere -> "refund"
                    looksTransfer && allowed("transfer") -> "transfer"
                    else -> null
                }
                var pickRefund by remember { mutableStateOf(false) }
                AnimatedVisibility(visible = hint != null) {
                    val close = { kind: String -> { closedHere = closedHere + kind; onCloseHint(kind) } }
                    when (hint) {
                        "owe" -> {
                            val who = owedTo ?: ""
                            EntryHint(
                                "You owe $who ${MoneyFormat.format(friendsYouOwe[who] ?: 0L, defaultCurrency)}. Paying them back isn't new spend.",
                                action = "Pay back",
                                onClose = close("owe"),
                            ) {
                                val amt = evaluatedMinor ?: 0L
                                val acc = selectedAccount?.accountId
                                if (amt > 0L && acc != null) {
                                    haptics.confirm()
                                    onPayFriendBack(who, amt, acc, description)
                                    onDismiss()
                                }
                            }
                        }
                        "payback" -> EntryHint(
                            "Is ${payingBack ?: ""} paying you back? Here it counts twice.",
                            action = "Settle instead",
                            onClose = close("payback"),
                        ) {
                            onSettleWith(payingBack ?: "")
                            onDismiss()
                        }
                        "refund" -> EntryHint(
                            "A refund lowers what you spent. Here it counts as income.",
                            action = "Take it off an expense",
                            onClose = close("refund"),
                        ) { pickRefund = true }
                        "transfer" -> EntryHint(
                            "Moving your own money is a transfer, not ${if (txType == TransactionType.INCOME) "income" else "spending"}.",
                            action = "Make it a transfer",
                            onClose = close("transfer"),
                        ) {
                            haptics.tick()
                            txType = TransactionType.TRANSFER
                        }
                        else -> Unit
                    }
                }
                if (pickRefund) {
                    RefundPicker(
                        note = noteLc,
                        expenses = recentExpenses,
                        amountMinor = evaluatedMinor ?: 0L,
                        onPick = { id ->
                            pickRefund = false
                            val amt = evaluatedMinor ?: 0L
                            if (amt > 0L) { haptics.confirm(); onRefund(id, amt); onDismiss() }
                        },
                        onDismiss = { pickRefund = false },
                    )
                }

                val showCard = cardOnOffer != null && !someoneElsePaid
                if (showCard || viaGroup != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    ) {
                        if (showCard && cardOnOffer != null) {
                            DeductFromCard(
                                held = cardOnOffer,
                                amountMinor = computeEffectiveMinor(evaluatedMinor ?: 0L) + (editing?.tripSettledMinor ?: 0L),
                                alreadyTakenMinor = editing?.takeIf { it.cardId == cardOnOffer.card.id }?.let(Cards::takenBy) ?: 0L,
                                ticked = paysWithCard,
                                onTick = {
                                    haptics.tick()
                                    focusManager.clearFocus()
                                    cardTicked = it
                                    // A metro card ride is the metro.
                                    if (it && viaGroup == ViaGroup.TRANSPORT && via == null) via = "metro"
                                },
                                onTopUp = { cards.onTopUp(cardOnOffer.card, it) },
                            )
                        }
                        // Every group asks "online?" first; the apps show once it's on, the
                        // offline ways (store, auto, bus, metro) while it's off.
                        val metroRide = viaGroup == ViaGroup.TRANSPORT && showCard && paysWithCard
                        if (viaGroup != null && !metroRide) {
                            ViaToggle(SpendVia.onlineLabel(viaGroup), on = online) {
                                haptics.tick()
                                focusManager.clearFocus()
                                viaPicked = true
                                via = null
                                onlineTapped = !online
                            }
                        }
                        viaGroup?.let { group ->
                            val shown = if (!metroRide && !online) SpendVia.offlineOptions(group) else SpendVia.options(group)
                            shown.filter { (if (metroRide) it.key in RIDES_ON_CARD else SpendVia.isOffline(it) != online) && "${group.name}:${it.key}" !in hiddenVia }.forEach { option ->
                                ViaChip(option, selected = via == option.key) {
                                    haptics.tick()
                                    focusManager.clearFocus()
                                    viaPicked = true
                                    via = if (via == option.key) null else option.key
                                }
                            }
                            // Shops you go to that aren't listed: add one here, it stays for next time.
                            if (!metroRide && !online && onAddShop != null && group in setOf(ViaGroup.SHOPPING, ViaGroup.GROCERIES, ViaGroup.TECH, ViaGroup.MEDICINE)) {
                                var naming by remember { mutableStateOf(false) }
                                AssistChip(
                                    onClick = { naming = true },
                                    label = { Text("Shop") },
                                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = "Add a shop", modifier = Modifier.size(16.dp)) },
                                )
                                if (naming) {
                                    var name by remember { mutableStateOf("") }
                                    AlertDialog(
                                        onDismissRequest = { naming = false },
                                        title = { Text("Add a shop") },
                                        text = {
                                            OutlinedTextField(
                                                value = name, onValueChange = { name = it.take(30) }, singleLine = true,
                                                placeholder = { Text("Like Westside, Lulu, a local store") },
                                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                            )
                                        },
                                        confirmButton = {
                                            TextButton(enabled = name.isNotBlank(), onClick = {
                                                onAddShop(group, name.trim())
                                                via = SpendVia.customKey(name.trim())
                                                viaPicked = true
                                                naming = false
                                            }) { Text("Add") }
                                        },
                                        dismissButton = { TextButton(onClick = { naming = false }) { Text("Cancel") } },
                                    )
                                }
                            }
                        }
                    }
                }
                if (isMetroRide) {
                    com.justtrack.app.ui.metro.MetroRideStops(
                        metro = metro,
                        note = description,
                        fromKey = fromStop,
                        toKey = toStop,
                        pickedByHand = stopsByHand,
                        onStops = { f, t, byHand ->
                            if (byHand) { haptics.tick(); focusManager.clearFocus(); stopsByHand = true }
                            fromStop = f; toStop = t
                        },
                        amountEmpty = editing == null && expression.isBlank(),
                        onUsualFare = { expression = MoneyFormat.formatPlainNumber(it) },
                        withCard = paysWithCard && cardOnOffer?.card?.kind == CardKind.METRO,
                    )
                }
                if (txType == TransactionType.EXPENSE && editing == null && !paysWithCard) {
                    WorthUsing(
                        // Nothing to suggest once it's the one being paid with.
                        card = Cards.toRemember(cards.cards, description, selectedCategoryId)?.takeIf { it.accountId == null || it.accountId != selectedAccountId },
                        coupons = Cards.couponsFor(cards.coupons, description, LocalDate.now().toEpochDay()),
                        onPick = { card -> card.accountId?.let { selectedAccountId = it } },
                    )
                }

            }
            // fillHeight: the keypad stretches to the height it is given (side-by-side layout).
            val keypadContent: @Composable ColumnScope.(Boolean) -> Unit = { fillHeight ->

                // Practical Fixed-Height Calculator Numpad
                PracticalCalculatorNumpad(
                    calculatorLayout = keypadCalculatorLayout,
                    onKey = { key ->
                        focusManager.clearFocus()
                        haptics.tick()
                        when (key) {
                            "=" -> {
                                CalculatorEngine.evaluateDisplay(expression)?.let { result ->
                                    expression = result
                                }
                            }
                            "+", "-", "*", "/" -> {
                                if (expression.isNotEmpty()) {
                                    val last = expression.last()
                                    expression = if (last in setOf('+', '-', '*', '/')) {
                                        expression.dropLast(1) + key
                                    } else {
                                        expression + key
                                    }
                                }
                            }
                            "." -> {
                                val lastSegment = expression.split('+', '-', '*', '/').lastOrNull().orEmpty()
                                if (!lastSegment.contains('.')) {
                                    expression += if (lastSegment.isEmpty()) "0." else "."
                                }
                            }
                            else -> {
                                if (expression.length < 18) {
                                    expression += key
                                }
                            }
                        }
                    },
                    keyHeight = if (fillHeight) null else 54.dp,
                    modifier = if (fillHeight) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth(),
                )
            }
            // TRANSFER / CHOOSE CATEGORY / ADD TO <CATEGORY>. Outside what scrolls, so nothing above can push it away.
            val saveContent: @Composable () -> Unit = {
                val hasValidAmount = evaluatedMinor != null && evaluatedMinor > 0L
                if (txType == TransactionType.TRANSFER) {
                    val fromId = selectedAccount?.accountId ?: 1L
                    val toId = transferToAccount?.accountId ?: fromId
                    Button(
                        onClick = {
                            val amt = evaluatedMinor ?: return@Button
                            haptics.confirm()
                            val effectiveAmt = computeEffectiveMinor(amt)
                            val effectiveDesc = computeEffectiveDescription(description, amt).let { if (isMetroRide) com.justtrack.app.ui.metro.metroRideNote(appContext, it, fromStop, toStop) else it }
                            onSave(
                                editing?.id,
                                fromId,
                                null,
                                TransactionType.TRANSFER,
                                toId,
                                effectiveAmt,
                                activeCurrency,
                                dateEpochDay,
                                effectiveDesc,
                                null,
                                false,
                                null,
                                0L,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                            )
                        },
                        enabled = hasValidAmount && fromId != toId,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (editing != null) "UPDATE TRANSFER" else "TRANSFER TO ${(transferToAccount?.name ?: "ACCOUNT").uppercase()}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else if (activeCategory != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = {
                                focusManager.clearFocus()
                                showCategoryPopup = true
                            },
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.height(54.dp),
                        ) {
                            Icon(
                                CategoryIconCatalog.iconFor(activeCategory.iconKey),
                                contentDescription = null,
                                tint = Color(activeCategory.colorHex),
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Change", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                val amt = evaluatedMinor ?: return@Button
                                haptics.confirm()
                                val effectiveAmt = computeEffectiveMinor(amt)
                                val effectiveDesc = computeEffectiveDescription(description, amt).let { if (isMetroRide) com.justtrack.app.ui.metro.metroRideNote(appContext, it, fromStop, toStop) else it }
                                val payload = computeTripSplitPayload(effectiveAmt)
                                onSave(
                                    editing?.id,
                                    selectedAccount?.accountId ?: 1L,
                                    activeCategory.id,
                                    txType,
                                    null,
                                    payload.amountOverride ?: effectiveAmt,
                                    activeCurrency,
                                    dateEpochDay,
                                    effectiveDesc,
                                    tripTag,
                                    excludeFromBudget,
                                    payload.splitWith,
                                    payload.owedMinor,
                                    payload.splitShares,
                                    payload.paidBy,
                                    payWithCardId(),
                                    viaToSave(),
                                    boughtFor,
                                    fromStop.takeIf { isMetroRide },
                                    toStop.takeIf { isMetroRide },
                                )
                            },
                            enabled = hasValidAmount && computeTripSplitPayload(computeEffectiveMinor(evaluatedMinor ?: 0L)).isValid,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp),
                        ) {
                            Text(
                                text = "${if (editing != null) "UPDATE" else "ADD"} • ${activeCategory.name.uppercase()}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            showCategoryPopup = true
                        },
                        enabled = hasValidAmount,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                    ) {
                        Icon(Icons.Rounded.Category, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "CHOOSE CATEGORY",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
            if (entryLayout.entrySideBySide) {
                // Landscape and wide screens: form on the left, keypad and save button on the right.
                val keypadWidth = (entryLayout.widthDp * 0.42f).coerceIn(300f, 440f).dp
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .imePadding()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        formContent()
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .width(keypadWidth)
                            .fillMaxHeight()
                            .padding(top = 4.dp),
                    ) {
                        keypadContent(true)
                        saveContent()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .imePadding()
                        .padding(horizontal = 16.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        formContent()
                        Spacer(Modifier.weight(1f))
                        keypadContent(false)
                    }
                    Box(Modifier.padding(top = 4.dp, bottom = 8.dp)) { saveContent() }
                }
            }
                val overlayBounds = noteFieldBounds
                if (showSuggestionsBox && overlayBounds != null) {
                    val bounds = overlayBounds
                    val density = LocalDensity.current
                    val gapPx = with(density) { 4.dp.roundToPx() }
                    Box(
                        modifier = Modifier
                            .zIndex(1f)
                            .offset {
                                IntOffset(
                                    (bounds.left - entryRootOrigin.x).roundToInt(),
                                    (bounds.bottom - entryRootOrigin.y).roundToInt() + gapPx,
                                )
                            },
                    ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 3.dp,
                        shadowElevation = 10.dp,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .width(with(density) { bounds.width.toDp() })
                            .heightIn(max = 172.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 4.dp)) {
                            fuzzyMatches.forEachIndexed { idx, sug ->
                                if (idx > 0) HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptics.tick()
                                            description = sug.title
                                            pickedSuggestion = sug.title
                                            keyboardController?.hide()
                                            if (sug.categoryId != null) {
                                                selectedCategoryId = sug.categoryId
                                                userManuallyPickedCategory = true
                                            }
                                            focusManager.clearFocus(force = true)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                ) {
                                    Icon(
                                        imageVector = when {
                                            sug.isPinned -> Icons.Rounded.PushPin
                                            description.isBlank() -> Icons.Rounded.History
                                            else -> Icons.Rounded.Search
                                        },
                                        contentDescription = null,
                                        tint = if (sug.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = sug.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val meta = buildString {
                                            sug.categoryName?.let { append(it) }
                                            if (sug.useCount > 1) {
                                                if (isNotEmpty()) append(" • ")
                                                append("${sug.useCount}x")
                                            }
                                            if (sug.lastAmountMinor > 0L) {
                                                if (isNotEmpty()) append(" • ")
                                                append("last ~${MoneyFormat.formatCompact(sug.lastAmountMinor, sug.currency)}")
                                            }
                                        }
                                        if (meta.isNotEmpty()) {
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (sug.isPinned) {
                                        IconButton(
                                            onClick = {
                                                haptics.tick()
                                                onUnpinItemPreset(sug.title)
                                            },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Remove ${sug.title} from saved items",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp),
                                            )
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
}

@Composable
private fun PracticalCalculatorNumpad(
    onKey: (String) -> Unit,
    modifier: Modifier = Modifier,
    calculatorLayout: Boolean = false,
    /** Fixed key height; null lets the rows share the height the keypad is given. */
    keyHeight: androidx.compose.ui.unit.Dp? = 54.dp,
) {
    val rows = if (calculatorLayout) {
        listOf(
            listOf("7", "8", "9", "/"),
            listOf("4", "5", "6", "*"),
            listOf("1", "2", "3", "-"),
            listOf(".", "0", "=", "+"),
        )
    } else {
        listOf(
            listOf("1", "2", "3", "/"),
            listOf("4", "5", "6", "*"),
            listOf("7", "8", "9", "-"),
            listOf(".", "0", "=", "+"),
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        rows.forEach { rowKeys ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = if (keyHeight == null) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth(),
            ) {
                rowKeys.forEach { key ->
                    val isOp = key in setOf("+", "-", "*", "/", "=")
                    val label = when (key) {
                        "/" -> "÷"
                        "*" -> "×"
                        else -> key
                    }
                    Surface(
                        onClick = { onKey(key) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isOp) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .weight(1f)
                            .then(if (keyHeight == null) Modifier.fillMaxHeight() else Modifier.height(keyHeight)),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = if (isOp) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FriendSplitPanel(
    totalMinor: Long,
    currency: String,
    friends: List<String>,
    suggestions: List<String>,
    nameDraft: String,
    onNameDraftChange: (String) -> Unit,
    onAddFriend: (String) -> Unit,
    onRemoveFriend: (String) -> Unit,
    paidBy: String?,
    onPaidByChange: (String?) -> Unit,
    custom: Boolean,
    onCustomChange: (Boolean) -> Unit,
    customInputs: MutableMap<String, String>,
    isValid: Boolean,
    parseMinor: (String?) -> Long,
) {
    val masked = LocalPrivacyBlur.current
    val people = friends.size + 1
    var showAllFriends by remember { mutableStateOf(false) }
    // Custom amounts: type the ones you know; the rest share what's left of the bill.
    val rows = if (paidBy == null) listOf(SPLIT_ME) + friends else listOf(SPLIT_ME)
    // An entry opened to edit keeps its saved amounts: they count as typed, so nothing is shared out again on opening.
    val typed = remember {
        androidx.compose.runtime.mutableStateListOf<String>().apply {
            if (custom && rows.all { !customInputs[it].isNullOrBlank() }) addAll(rows)
        }
    }
    fun rebalance() {
        if (!custom || totalMinor <= 0L || paidBy != null) return
        typed.retainAll(rows)
        val free = rows.filter { it !in typed }
        if (free.isEmpty()) return
        val leftOver = (totalMinor - typed.sumOf { parseMinor(customInputs[it]) }).coerceAtLeast(0L)
        val each = leftOver / free.size
        var extra = leftOver - each * free.size
        free.forEach { k -> customInputs[k] = MoneyFormat.formatPlainNumber(each + if (extra > 0) { extra--; 1 } else 0) }
    }
    LaunchedEffect(totalMinor, rows, custom, paidBy) { rebalance() }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = if (friends.isEmpty()) "Split with" else "Split between $people people",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            )

            // Chosen friends (tap to remove) + known names not yet chosen.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                friends.forEach { name ->
                    InputChip(
                        selected = true,
                        onClick = { onRemoveFriend(name) },
                        label = { Text(name) },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove $name", modifier = Modifier.size(14.dp)) },
                    )
                }
                val query = nameDraft.trim()
                val left = suggestions
                    .filter { s -> friends.none { it.equals(s, ignoreCase = true) } }
                    .filter { query.isEmpty() || it.contains(query, ignoreCase = true) }
                // The people you split with most come first; the rest wait behind "More" so a long
                // friend list doesn't fill the sheet. Typing a name searches everyone.
                val shown = if (query.isNotEmpty() || showAllFriends) left.take(30) else left.take(5)
                shown.forEach { name ->
                    AssistChip(
                        onClick = { onAddFriend(name) },
                        label = { Text(name) },
                    )
                }
                if (query.isEmpty() && left.size > 5) {
                    AssistChip(
                        onClick = { showAllFriends = !showAllFriends },
                        label = { Text(if (showAllFriends) "Fewer" else "More (${left.size - 5})") },
                    )
                }
            }

            OutlinedTextField(
                value = nameDraft,
                onValueChange = onNameDraftChange,
                placeholder = { Text("Add a name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAddFriend(nameDraft) }),
                trailingIcon = {
                    if (nameDraft.isNotBlank()) {
                        IconButton(onClick = { onAddFriend(nameDraft) }) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = "Add")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (friends.isNotEmpty()) {
                Text("Who paid?", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    FilterChip(selected = paidBy == null, onClick = { onPaidByChange(null) }, label = { Text("I paid") })
                    friends.forEach { name ->
                        FilterChip(
                            selected = paidBy.equals(name, ignoreCase = true),
                            onClick = { onPaidByChange(name) },
                            label = { Text("$name paid") },
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = !custom, onClick = { onCustomChange(false) }, label = { Text("Equally") })
                    FilterChip(selected = custom, onClick = { onCustomChange(true) }, label = { Text("Custom amounts") })
                }

                if (!custom) {
                    val each = if (totalMinor > 0L) totalMinor / people else 0L
                    Text(
                        text = if (paidBy == null) {
                            "Each owes you ${MoneyFormat.format(each, currency, masked = masked)} · they owe ${MoneyFormat.format(each * friends.size, currency, masked = masked)} in total"
                        } else {
                            "You owe $paidBy ${MoneyFormat.format(each, currency, masked = masked)} (your share)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    if (paidBy == null) Text("Type only what you know. The rest is shared out by itself.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    rows.forEach { key ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (key == SPLIT_ME) "You" else key,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = customInputs[key].orEmpty(),
                                onValueChange = {
                                    customInputs[key] = it
                                    // A box you clear stays empty (₹0) instead of refilling; clear them all to start over.
                                    if (key !in typed) typed.add(key)
                                    // Every box set by hand leaves nowhere for the change to go: the others take it.
                                    if (rows.all { it in typed }) typed.retainAll(listOf(key))
                                    if (rows.all { r -> customInputs[r].isNullOrBlank() }) typed.clear()
                                    rebalance()
                                },
                                singleLine = true,
                                prefix = { Text(MoneyFormat.symbolFor(currency).trim()) },
                                supportingText = if (paidBy == null && key !in typed) ({ Text("Auto") }) else null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.width(140.dp),
                            )
                        }
                    }
                    if (paidBy == null) {
                        val assigned = rows.sumOf { parseMinor(customInputs[it]) }
                        val left = totalMinor - assigned
                        Text(
                            text = when {
                                left > 0L -> "${MoneyFormat.format(left, currency, masked = masked)} left to assign"
                                left < 0L -> "${MoneyFormat.format(-left, currency, masked = masked)} more than the total"
                                else -> "Adds up to the total"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (left == 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Text(
                            text = "Only your share is saved as your expense; you'll owe $paidBy that amount.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (!isValid && totalMinor > 0L && !custom) {
                    Text("Enter an amount to split", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun CreditThumb(name: String) =
    com.justtrack.app.ui.cards.CreditPicture(
        com.justtrack.app.domain.CreditDesign.fromName(name),
        Modifier.size(width = 24.dp, height = 16.dp).clip(RoundedCornerShape(3.dp)),
    )

/** An account to pay from, with what's in it, or what's owed when it's a credit card. */
@Composable
private fun AccountChoice(account: AccountBalanceRow) {
    val masked = com.justtrack.app.ui.theme.LocalPrivacyBlur.current
    fun money(minor: Long) = if (masked) MoneyFormat.format(minor, account.currency, masked = true) else MoneyFormat.formatCompact(minor, account.currency)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (account.cardId != null) CreditThumb(account.name)
        Text(
            if (account.cardId == null) "${account.name} (${money(account.currentBalanceMinor)})"
            else "${account.name} (${money((-account.currentBalanceMinor).coerceAtLeast(0L))} owed)",
        )
    }
}

@Composable
private fun EntryHint(text: String, action: String, onClose: () -> Unit, onAction: () -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, top = 2.dp, bottom = 2.dp)) {
            Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.weight(1f))
            TextButton(onClick = onAction) { Text(action) }
            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close hint", tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** Which expense is this refund for? Ones that share a word with the note come first. */
@Composable
private fun RefundPicker(
    note: String,
    expenses: List<com.justtrack.app.data.local.TransactionDetailRow>,
    amountMinor: Long,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val words = note.split(Regex("\\W+")).filter { it.length > 2 && it !in setOf("refund", "refunded", "cancelled", "canceled", "return", "returned", "for", "the", "from") }
    val sorted = expenses.sortedByDescending { tx ->
        val hay = (tx.description + " " + (tx.via ?: "") + " " + (tx.categoryName ?: "")).lowercase()
        words.count { it in hay }
    }.take(30)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Refund for which expense?") },
        text = {
            if (amountMinor <= 0L) {
                Text("Type the refund amount first.")
            } else if (sorted.isEmpty()) {
                Text("No recent expenses.")
            } else {
                androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.heightIn(max = 420.dp)) {
                    items(sorted.size) { i ->
                        val tx = sorted[i]
                        Surface(onClick = { onPick(tx.id) }, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(tx.description.ifBlank { tx.categoryName ?: "Expense" }, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                    Text(
                                        LocalDate.ofEpochDay(tx.dateEpochDay).format(DateTimeFormatter.ofPattern("d MMM")) + (tx.categoryName?.let { " · $it" } ?: ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                com.justtrack.app.ui.components.ViaBadge(tx.via)
                                Text(MoneyFormat.format(tx.amountMinor, tx.currency), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** The rides a metro card can pay for. */
private val RIDES_ON_CARD = setOf("bus", "metro")

private val METRO_WORD = Regex("\\bmetro\\b", RegexOption.IGNORE_CASE)
