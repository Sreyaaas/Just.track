package com.justtrack.app.ui.wishlist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.WishlistHints
import com.justtrack.app.domain.WishlistHints.Kind

/** One way to afford it, opening up to the others. [start] picks the first one, so a list of items doesn't repeat itself. */
@Composable
internal fun WishlistHintCard(hints: List<WishlistHints.Hint>, start: Int) {
    if (hints.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    val first = hints[start.mod(minOf(3, hints.size))]
    Surface(
        onClick = { open = !open },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HintText(first, detailed = open, modifier = Modifier.weight(1f))
                if (hints.size > 1 || !open) {
                    Icon(
                        if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (open) "Fewer ideas" else "More ideas",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            AnimatedVisibility(visible = open) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
                    hints.filter { it != first }.forEach { HintText(it, detailed = true) }
                }
            }
        }
    }
}

@Composable
private fun HintText(hint: WishlistHints.Hint, detailed: Boolean, modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier) {
        Icon(
            when (hint.kind) {
                Kind.SKIP -> Icons.Rounded.Lightbulb
                Kind.CUT -> Icons.Rounded.ContentCut
                Kind.SPARE -> Icons.Rounded.Wallet
                Kind.SAVE -> Icons.Rounded.Savings
            },
            contentDescription = null,
            modifier = Modifier.padding(top = 1.dp).size(18.dp),
        )
        Column {
            Text(hint.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            if (detailed) {
                Text(hint.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
