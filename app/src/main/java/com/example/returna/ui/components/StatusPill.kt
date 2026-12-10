package com.example.returna.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.returna.data.ItemStatus
import com.example.returna.ui.theme.Amber100
import com.example.returna.ui.theme.Amber200
import com.example.returna.ui.theme.Amber500
import com.example.returna.ui.theme.Amber600
import com.example.returna.ui.theme.Amber800
import com.example.returna.ui.theme.Slate100
import com.example.returna.ui.theme.Slate200
import com.example.returna.ui.theme.Slate700
import com.example.returna.ui.theme.Slate800
import com.example.returna.ui.theme.Teal100
import com.example.returna.ui.theme.Teal200
import com.example.returna.ui.theme.Teal500
import com.example.returna.ui.theme.Teal600
import com.example.returna.ui.theme.Teal800

/** Accent color for a status (amber = lost, teal = found, grey = returned). */
@Composable
fun statusColor(status: ItemStatus): Color = when (status) {
    ItemStatus.LOST -> Amber600
    ItemStatus.FOUND -> Teal600
    ItemStatus.CLAIMED -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun badgeText(status: ItemStatus) = when (status) {
    ItemStatus.LOST -> "Lost"
    ItemStatus.FOUND -> "Found"
    ItemStatus.CLAIMED -> "Returned"
}

/** Small tag on compact cards: bg-amber-100 text-amber-800 border-amber-200 (or teal). */
@Composable
fun StatusTag(status: ItemStatus, modifier: Modifier = Modifier) {
    val (background, text, border) = when (status) {
        ItemStatus.LOST -> Triple(Amber100, Amber800, Amber200)
        ItemStatus.FOUND -> Triple(Teal100, Teal800, Teal200)
        ItemStatus.CLAIMED -> Triple(Slate100, Slate700, Slate200)
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = background,
        border = BorderStroke(1.dp, border)
    ) {
        Text(
            text = badgeText(status),
            color = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

/** Badge on top of the photo in large cards: white/90 with amber or teal text. */
@Composable
fun FloatingStatusBadge(status: ItemStatus, modifier: Modifier = Modifier) {
    val (text, border) = when (status) {
        ItemStatus.LOST -> Amber600 to Amber200
        ItemStatus.FOUND -> Teal600 to Teal200
        ItemStatus.CLAIMED -> Slate700 to Slate200
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, border),
        shadowElevation = 1.dp
    ) {
        Text(
            text = badgeText(status),
            color = text,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/** Big solid badge overlapping the photo on the details screen. */
@Composable
fun LargeStatusBadge(status: ItemStatus, modifier: Modifier = Modifier) {
    val (background, label) = when (status) {
        ItemStatus.LOST -> Amber500 to "Lost"
        ItemStatus.FOUND -> Teal500 to "Found"
        ItemStatus.CLAIMED -> Slate800 to "Claimed"
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = background,
        contentColor = Color.White,
        border = BorderStroke(2.dp, Color.White),
        shadowElevation = 6.dp
    ) {
        Text(
            text = label,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

/** Kept for older call sites. */
@Composable
fun StatusPill(status: ItemStatus, modifier: Modifier = Modifier) = StatusTag(status, modifier)
