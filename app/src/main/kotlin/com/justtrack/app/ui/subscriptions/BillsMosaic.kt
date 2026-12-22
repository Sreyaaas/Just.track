package com.justtrack.app.ui.subscriptions

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.domain.BillingCycleHelper
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.Treemap
import com.justtrack.app.domain.moneyIn
import com.justtrack.app.ui.components.BrandLogo

/** The colour a brand is known by: its tile's, or the strongest one in its icon. */
private object BrandColours {
    private val known = HashMap<Int, Color?>()

    fun of(context: Context, logo: BrandLogo): Color? = known.getOrPut(logo.res) {
        // A black or white tile says nothing; its mark does.
        listOfNotNull(logo.tile, logo.ink.takeIf { logo.tile != null }).firstOrNull { strength(it) > 0.25f } ?: runCatching { strongest(context, logo.res) }.getOrNull()
    }

    private fun strength(c: Color): Float {
        val top = maxOf(c.red, c.green, c.blue)
        return if (top <= 0.12f) 0f else (top - minOf(c.red, c.green, c.blue)) / top
    }

    private fun strongest(context: Context, res: Int): Color? {
        val picture = BitmapFactory.decodeResource(context.resources, res, BitmapFactory.Options().apply { inSampleSize = 4 }) ?: return null
        var r = 0f; var g = 0f; var b = 0f; var all = 0f
        for (x in 0 until picture.width step 2) for (y in 0 until picture.height step 2) {
            val c = Color(picture.getPixel(x, y))
            val weight = if (c.alpha < 0.5f) 0f else strength(c).let { if (it > 0.25f) it else 0f }
            r += c.red * weight; g += c.green * weight; b += c.blue * weight; all += weight
        }
        picture.recycle()
        return if (all <= 0f) null else Color(r / all, g / all, b / all)
    }
}

/** What a month goes on: a tile for each bill in its brand's colour, as big as its share. Tap one to open it. */
@Composable
internal fun BillsMosaic(bills: List<RecurringBillEntity>, currency: String, masked: Boolean, categoryById: Map<Long, CategoryEntity>, onOpen: (RecurringBillEntity) -> Unit) {
    val each = remember(bills, currency) {
        bills.map { it to moneyIn(BillingCycleHelper.monthlyEquivalentMinor(it), it.currency, currency) }.filter { it.second > 0L }.sortedByDescending { it.second }
    }
    if (each.size < 2) return
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val dark = cs.surface.luminance() < 0.5f
    val shown = if (each.size > 7) each.take(6) else each
    val rest = each.drop(shown.size)
    val sums = shown.map { it.second } + listOfNotNull(rest.sumOf { it.second }.takeIf { rest.isNotEmpty() })
    val tall = if (sums.size <= 3) 132.dp else 188.dp
    BoxWithConstraints(Modifier.padding(top = 14.dp).fillMaxWidth().height(tall)) {
        val wide = maxWidth
        val tiles = remember(sums, wide) { Treemap.of(sums, wide.value, tall.value) }
        tiles.forEachIndexed { n, t ->
            val bill = shown.getOrNull(n)?.first
            val category = bill?.categoryId?.let { categoryById[it] }
            val colour = bill?.let { b -> billLogo(b)?.let { BrandColours.of(context, it) } } ?: category?.let { Color(it.colorHex) } ?: if (bill == null) cs.outline else cs.primary
            val name = bill?.name ?: "${rest.size} more"
            val amount = MoneyFormat.format(sums[n], currency, masked = masked)
            val roomy = t.width > 76f && t.height > 84f
            Box(
                Modifier.offset(t.x.dp, t.y.dp).size(t.width.dp, t.height.dp).padding(2.dp).clip(RoundedCornerShape(14.dp))
                    .background(colour.copy(alpha = if (dark) 0.30f else 0.18f).compositeOver(cs.surface))
                    .clickable(enabled = bill != null) { bill?.let(onOpen) }
                    .semantics(mergeDescendants = true) { contentDescription = "$name, $amount a month" },
            ) {
                if (bill != null) BillLogo(
                    bill, category, if (roomy) 32.dp else 26.dp,
                    Modifier.align(if (roomy || t.width > 76f) Alignment.TopStart else Alignment.Center).padding(if (roomy || t.width > 76f) 8.dp else 0.dp),
                )
                if (roomy) Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text(name, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(amount, style = MaterialTheme.typography.titleSmall, color = cs.onSurface, maxLines = 1)
                } else if (bill == null) Text(name, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.align(Alignment.Center))
                else if (t.width > 100f) Text(amount, style = MaterialTheme.typography.labelLarge, color = cs.onSurface, maxLines = 1, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp))
            }
        }
    }
}
