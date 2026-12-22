package com.justtrack.app.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.RingAlignment
import com.justtrack.app.ui.CategorySlice
import com.justtrack.app.ui.home.budgetColor
import com.justtrack.app.ui.theme.LocalAnimationsEnabled
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RadialDonutDashboard(
    slices: List<CategorySlice>,
    allCategoriesForMode: List<CategoryEntity>,
    breakdownMode: CategoryType,
    periodIncomeMinor: Long,
    periodExpenseMinor: Long,
    currency: String,
    activeFilterCategoryId: Long?,
    selectedSliceCategoryId: Long? = null,
    ringSlotCount: Int = 8,
    showRingPercentages: Boolean = true,
    /** Category id -> share of its monthly budget spent; such icons get a progress ring. */
    budgetProgress: Map<Long, Float> = emptyMap(),
    compact: Boolean = false,
    onCenterClick: () -> Unit,
    onCategoryTap: (CategoryEntity) -> Unit,
    onSliceTap: ((CategoryEntity?) -> Unit)? = null,
    onOpenCategoryTransactions: (CategoryEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackerColors = LocalTrackerColors.current
    val animationsEnabled = LocalAnimationsEnabled.current
    val privacyBlur = LocalPrivacyBlur.current
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceBg = MaterialTheme.colorScheme.surface

    var internalHighlightedSliceId by remember(slices) { mutableStateOf<Long?>(null) }
    val highlightedSliceId = selectedSliceCategoryId ?: internalHighlightedSliceId
    val selectedSlice = slices.firstOrNull { it.category.id == highlightedSliceId }

    val clampedSlots = ringSlotCount.coerceIn(6, 12)
    val ringItems: List<RingNode> = remember(slices, allCategoriesForMode, clampedSlots) {
        buildList {
            val sliceMap = slices.associateBy { it.category.id }
            slices.take(clampedSlots).forEach { slice ->
                add(RingNode(slice.category, slice.percentage, slice.amountMinor))
            }
            if (size < clampedSlots) {
                allCategoriesForMode
                    .filter { it.id !in sliceMap }
                    .take(clampedSlots - size)
                    .forEach { cat ->
                        add(RingNode(cat, 0f, 0L))
                    }
            }
        }
    }

    // Intro sweep: animateFloatAsState(targetValue = 1f) starts *at* its target, so the old code never
    // animated at all. An Animatable driven from 0 -> 1 gives a real sweep-in (re-run when the
    // breakdown flips between spent/received). Read only inside draw/graphicsLayer lambdas so the
    // animation invalidates drawing, not composition (smoother on low-end phones).
    val introSweep = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    LaunchedEffect(breakdownMode, animationsEnabled) {
        if (animationsEnabled) {
            introSweep.snapTo(0f)
            introSweep.animateTo(1f, tween(durationMillis = 720, easing = FastOutSlowInEasing))
        } else {
            introSweep.snapTo(1f)
        }
    }

    // Per-slice share morphs smoothly when data changes (new entry, edit, account switch) instead of
    // jumping. Held by category id so values follow their slice when the list reorders.
    val slicePercentages = remember(slices) { slices.associate { it.category.id to it.percentage } }
    val pctValues = animatedById(slicePercentages, if (animationsEnabled) tween(480, easing = FastOutSlowInEasing) else snap())

    // Slice pop-out on selection.
    val slicePops = remember(slices, highlightedSliceId) {
        slices.associate { it.category.id to if (highlightedSliceId == it.category.id) 1f else 0f }
    }
    val popValues = animatedById(
        slicePops,
        if (animationsEnabled) {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        } else {
            snap()
        },
    )

    // Rotate the donut (and nudge the icons) so each slice sits beside its own category icon.
    val ringLayout = remember(slices, ringItems.size) {
        RingAlignment.layout(
            sliceFractions = slices.take(ringItems.size).map { it.percentage },
            nodeCount = ringItems.size,
            totalFraction = slices.sumOf { it.percentage.toDouble() }.toFloat(),
        )
    }
    val donutRotation by animatedAngle(ringLayout.donutRotation, animationsEnabled, "donutRotation")

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        val minDimPx = with(density) { minOf(maxWidth, maxHeight).toPx() }
        // Short screens (small phones, split screen) have no room for names around the chart. They get
        // icons only, or just the chart; the strip below still names the categories.
        val space = minOf(maxWidth, maxHeight)
        val ring = when {
            space < 170.dp -> RingStyle.NONE
            // Names need room: below this the circles and their names spill past the chart's edges
            // (under the strip above it, or into the donut).
            space < (if (compact) 250.dp else 340.dp) -> RingStyle.ICONS
            else -> RingStyle.NAMED
        }
        val circleDp = if (compact || ring == RingStyle.ICONS) 34.dp else 44.dp
        val iconSlotPx = with(density) { (circleDp + if (budgetProgress.isEmpty()) 0.dp else 8.dp).toPx() }
        val ringRadiusPx = when (ring) {
            RingStyle.NAMED -> minDimPx * (if (compact) 0.39f else 0.42f)
            else -> (minDimPx - iconSlotPx) / 2f - with(density) { 4.dp.toPx() }
        }
        val donutDiameterPx = when (ring) {
            // Each name sits under its circle, pointing in towards the chart: keep the donut inside them so
            // it never covers a name or its share when the chart is short (a tall panel open below it).
            RingStyle.NAMED -> minOf(
                minDimPx * (if (compact) 0.54f else 0.61f),
                2f * (ringRadiusPx - with(density) { (circleDp / 2 + 36.dp).toPx() }),
            ).coerceAtLeast(minDimPx * 0.36f)
            RingStyle.ICONS -> 2f * ringRadiusPx - iconSlotPx - with(density) { 8.dp.toPx() }
            RingStyle.NONE -> minDimPx * 0.9f
        }
        val baseStrokePx = donutDiameterPx * (if (compact) 0.19f else 0.21f)

        // Optional chart-centred decoration (Spend Glow / Orbit Rings) chosen in Settings.
        val decor = LocalHomeDecor.current
        val decorAccents = remember(slices) { slices.take(3).map { Color(it.category.colorHex) } }
        DonutDecorLayer(
            decor = decor,
            donutRadiusPx = donutDiameterPx / 2f,
            ringRadiusPx = ringRadiusPx,
            accents = decorAccents,
            modifier = Modifier.matchParentSize(),
        )

        // Donut: tap a slice to highlight it.
        Canvas(
            modifier = Modifier
                .size(with(density) { donutDiameterPx.toDp() })
                .pointerInput(slices, highlightedSliceId) {
                    detectTapGestures { tapOffset ->
                        if (slices.isEmpty()) {
                            internalHighlightedSliceId = null
                            onSliceTap?.invoke(null)
                            return@detectTapGestures
                        }
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = tapOffset.x - cx
                        val dy = tapOffset.y - cy
                        val dist = hypot(dx, dy)
                        val midRadius = (size.width - baseStrokePx) / 2f
                        val innerHit = midRadius - baseStrokePx * 0.9f
                        val outerHit = midRadius + baseStrokePx * 0.9f

                        if (dist !in innerHit..outerHit) {
                            internalHighlightedSliceId = null
                            onSliceTap?.invoke(null)
                            return@detectTapGestures
                        }

                        // Convert atan2 (-PI..PI, 0 at 3 o'clock) into clockwise degrees from 12 o'clock (-90 deg)
                        val degFromTop = RingAlignment.wrap360(
                            Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f - donutRotation,
                        )

                        var accAngle = 0f
                        val hitSlice = slices.firstOrNull { slice ->
                            val sweep = slice.percentage * 360f
                            val matched = degFromTop >= accAngle && degFromTop < accAngle + sweep
                            accAngle += sweep
                            matched
                        } ?: slices.lastOrNull()

                        if (hitSlice != null) {
                            if (onSliceTap != null) {
                                val next = if (highlightedSliceId == hitSlice.category.id) null else hitSlice.category
                                onSliceTap(next)
                            } else if (highlightedSliceId == hitSlice.category.id) {
                                // A second tap on the highlighted slice opens its transactions.
                                onOpenCategoryTransactions(hitSlice.category)
                            } else {
                                internalHighlightedSliceId = hitSlice.category.id
                            }
                        }
                    }
                },
        ) {
            val maxExtraStroke = baseStrokePx * 0.26f
            val arcDiameter = size.minDimension - baseStrokePx - maxExtraStroke
            val baseOffset = (baseStrokePx + maxExtraStroke) / 2f

            if (slices.isEmpty()) {
                drawArc(
                    color = surfaceVariantColor.copy(alpha = 0.5f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(baseOffset, baseOffset),
                    size = Size(arcDiameter, arcDiameter),
                    style = Stroke(width = baseStrokePx, cap = StrokeCap.Butt),
                )
            } else {
                val progress = introSweep.value
                val gapDegrees = if (slices.size > 1) 2.2f * progress else 0f
                val totalSweep = 360f * progress
                val pctTotal = slices.sumOf { (pctValues[it.category.id]?.value ?: it.percentage).toDouble() }
                    .toFloat().takeIf { it > 0f } ?: 1f
                // Slight spin-in while sweeping for a livelier entrance.
                var currentAngle = -90f + donutRotation - 60f * (1f - progress)
                slices.forEach { slice ->
                    val pct = (pctValues[slice.category.id]?.value ?: slice.percentage) / pctTotal
                    val rawSweep = pct * totalSweep
                    if (rawSweep <= 0.05f) return@forEach
                    val sweep = (rawSweep - gapDegrees).coerceAtLeast(minOf(1.8f, rawSweep))
                    val sliceColor = Color(slice.category.colorHex)
                    val pop = popValues[slice.category.id]?.value ?: 0f
                    val strokeW = baseStrokePx + (maxExtraStroke * pop)
                    val shrinkAdjust = (maxExtraStroke * pop) * 0.22f
                    val isDimmed = (highlightedSliceId != null && highlightedSliceId != slice.category.id) ||
                        (activeFilterCategoryId != null && activeFilterCategoryId != slice.category.id)

                    drawArc(
                        color = if (isDimmed) sliceColor.copy(alpha = 0.30f) else sliceColor,
                        startAngle = currentAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(baseOffset - shrinkAdjust, baseOffset - shrinkAdjust),
                        size = Size(arcDiameter + shrinkAdjust * 2f, arcDiameter + shrinkAdjust * 2f),
                        style = Stroke(width = strokeW, cap = StrokeCap.Butt),
                    )
                    currentAngle += rawSweep
                }
            }
        }

        // Centre: period totals, or the selected slice's details.
        val hubDiameterDp = with(density) {
            ((donutDiameterPx - baseStrokePx * (if (compact) 2.0f else 2.2f)) * (if (compact) 0.94f else 0.90f)).toDp()
        }
        Surface(
            onClick = {
                if (selectedSlice != null) {
                    onOpenCategoryTransactions(selectedSlice.category)
                } else {
                    onCenterClick()
                }
            },
            shape = CircleShape,
            color = surfaceBg,
            modifier = Modifier.size(hubDiameterDp),
        ) {
            com.justtrack.app.ui.home.LocalBudgetLiquid.current?.let { com.justtrack.app.ui.home.LiquidFill(it, Modifier.fillMaxSize()) }
            AnimatedContent(
                targetState = selectedSlice,
                transitionSpec = {
                    if (animationsEnabled) {
                        (fadeIn(tween(180)) + scaleIn(initialScale = 0.92f)) togetherWith
                            (fadeOut(tween(140)) + scaleOut(targetScale = 0.92f))
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                label = "centerHub",
            ) { slice ->
                if (slice != null) {
                    val catColor = Color(slice.category.colorHex)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(8.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(catColor.copy(alpha = 0.18f)),
                        ) {
                            Icon(
                                CategoryIconCatalog.iconFor(slice.category.iconKey),
                                contentDescription = null,
                                tint = catColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = slice.category.name,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = MoneyFormat.formatCompact(slice.amountMinor, currency, masked = privacyBlur),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = catColor,
                            maxLines = 1,
                        )
                        Text(
                            text = "${(slice.percentage * 100f).roundToInt()}% • Tap to open",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(8.dp),
                    ) {
                        if (breakdownMode == CategoryType.EXPENSE) {
                            HubText(
                                text = "SPENT",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                min = 6.sp,
                                max = 10.sp,
                            )
                            HubAmountText(text = MoneyFormat.formatCompact(periodExpenseMinor, currency, masked = privacyBlur), color = trackerColors.expense)
                            if (periodIncomeMinor > 0L) {
                                HubText(
                                    text = "+${MoneyFormat.formatCompact(periodIncomeMinor, currency, masked = privacyBlur)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = trackerColors.income,
                                    min = 7.sp,
                                    max = 12.sp,
                                )
                            }
                        } else {
                            HubText(
                                text = "RECEIVED",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                min = 6.sp,
                                max = 10.sp,
                            )
                            HubAmountText(text = MoneyFormat.formatCompact(periodIncomeMinor, currency, masked = privacyBlur), color = trackerColors.income)
                            HubText(
                                text = "-${MoneyFormat.formatCompact(periodExpenseMinor, currency, masked = privacyBlur)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = trackerColors.expense,
                                min = 7.sp,
                                max = 12.sp,
                            )
                        }
                    }
                }
            }
        }

        // Surrounding Category Icon Ring
        val nodeCount = ringItems.size
        val iconDp = circleDp / 2
        val labelSp = if (compact) 9.5.sp else 10.5.sp
        val pctSp = if (compact) 9.sp else 10.sp
        if (ring != RingStyle.NONE) ringItems.forEachIndexed { index, node ->
            // One key around the icon and its animation. Keying only the animation made release builds
            // remove the wrong icons, and crash, when spent/received switched to fewer categories.
            key(node.category.id) {
            val targetAngle = ringLayout.nodeAngles.getOrElse(index) { index * 360f / nodeCount.coerceAtLeast(1) }
            val nodeAngle by animatedAngle(targetAngle, animationsEnabled, "ringNodeAngle")
            val catColor = Color(node.category.colorHex)
            val isFiltered = activeFilterCategoryId == node.category.id || highlightedSliceId == node.category.id

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .offset {
                        // Read the animated angle here so movement only re-places the icon.
                        val angleRad = Math.toRadians((nodeAngle - 90f).toDouble())
                        IntOffset(
                            (ringRadiusPx * cos(angleRad)).roundToInt(),
                            (ringRadiusPx * sin(angleRad)).roundToInt(),
                        )
                    }
                    .graphicsLayer {
                        // Staggered pop-in of the icon ring that follows the donut sweep.
                        val t = ((introSweep.value - index * 0.045f) / 0.55f).coerceIn(0f, 1f)
                        alpha = t
                        val sc = 0.72f + 0.28f * t
                        scaleX = sc
                        scaleY = sc
                    }
                    .widthIn(max = if (compact) 62.dp else 72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .combinedClickable(
                        onClick = { onCategoryTap(node.category) },
                        onLongClick = { onOpenCategoryTransactions(node.category) },
                    )
                    .padding(horizontal = if (compact) 2.dp else 3.dp, vertical = 2.dp),
            ) {
                val budgetFill = budgetProgress[node.category.id]
                val ringColor = budgetColor(budgetFill ?: 0f, catColor)
                val ringTrack = surfaceVariantColor
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(circleDp + if (budgetProgress.isEmpty()) 0.dp else 8.dp)
                        .drawBehind {
                            if (budgetFill != null) {
                                val stroke = 3.dp.toPx()
                                val inset = stroke / 2f
                                val arcSize = Size(size.width - stroke, size.height - stroke)
                                drawArc(ringTrack, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                                drawArc(
                                    ringColor,
                                    -90f,
                                    360f * budgetFill.coerceIn(0f, 1f),
                                    false,
                                    Offset(inset, inset),
                                    arcSize,
                                    style = Stroke(stroke, cap = StrokeCap.Round),
                                )
                            }
                        },
                ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(circleDp)
                        .clip(CircleShape)
                        .background(
                            if (isFiltered) catColor else catColor.copy(alpha = 0.16f),
                        )
                        .border(
                            width = if (isFiltered) 2.2.dp else 1.2.dp,
                            color = if (isFiltered) primaryColor else catColor.copy(alpha = 0.8f),
                            shape = CircleShape,
                        ),
                ) {
                    Icon(
                        imageVector = CategoryIconCatalog.iconFor(node.category.iconKey),
                        contentDescription = node.category.name,
                        tint = if (isFiltered) Color.White else catColor,
                        modifier = Modifier.size(iconDp),
                    )
                }
                }
                if (ring == RingStyle.NAMED) Text(
                    text = node.category.name,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = labelSp,
                        fontWeight = if (node.amountMinor > 0L) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (ring == RingStyle.NAMED && showRingPercentages && node.amountMinor > 0L) {
                    Text(
                        text = "${(node.percentage * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = pctSp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = catColor,
                    )
                }
            }
            }
        }
    }
}

/**
 * One animated number per id. New ids start at their target; ids that leave are dropped.
 * Read the values while drawing, so the animation redraws without recomposing.
 */
@Composable
private fun animatedById(
    targets: Map<Long, Float>,
    animationSpec: AnimationSpec<Float>,
): Map<Long, Animatable<Float, AnimationVector1D>> {
    val values = remember { mutableMapOf<Long, Animatable<Float, AnimationVector1D>>() }
    values.keys.retainAll(targets.keys)
    targets.forEach { (id, target) -> if (id !in values) values[id] = Animatable(target) }
    LaunchedEffect(targets) {
        targets.forEach { (id, target) -> launch { values[id]?.animateTo(target, animationSpec) } }
    }
    return values
}

/** Animates an angle along the short way round, so 350° -> 10° turns 20°, not 340°. */
@Composable
private fun animatedAngle(target: Float, enabled: Boolean, label: String): State<Float> {
    val last = remember { floatArrayOf(target) }
    val unwrapped = last[0] + RingAlignment.wrap180(target - last[0])
    last[0] = unwrapped
    return animateFloatAsState(
        targetValue = unwrapped,
        animationSpec = if (enabled) spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow) else snap(),
        label = label,
    )
}

/** How much of the category ring fits around the chart. */
private enum class RingStyle { NAMED, ICONS, NONE }

private data class RingNode(
    val category: CategoryEntity,
    val percentage: Float,
    val amountMinor: Long,
)

/** The total in the middle of the chart: shrinks to fit a small chart instead of being cut off. */
@Composable
private fun HubAmountText(text: String, color: Color) =
    HubText(text, MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color, min = 8.sp, max = 20.sp)

/** One line in the middle of the chart. Gets smaller on small phones and with large text, never cut. */
@Composable
private fun HubText(text: String, style: TextStyle, color: Color, min: TextUnit, max: TextUnit) {
    androidx.compose.foundation.text.BasicText(
        text = text,
        style = style.copy(color = color, textAlign = TextAlign.Center),
        maxLines = 1,
        softWrap = false,
        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = min, maxFontSize = max, stepSize = 0.5.sp),
    )
}
