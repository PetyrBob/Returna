package com.example.returna.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Pill toggle from the design (grey track, selected option raised in white or a color).
 * Built on Material 3's SegmentedButton so it keeps its accessibility and selection behavior.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReturnaToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Background of the selected option; null = white. */
    selectedColor: (Int) -> Color? = { null },
    trackRadius: Dp = 12.dp,
    buttonRadius: Dp = 8.dp,
    bold: Boolean = false
) {
    SingleChoiceSegmentedButtonRow(
        modifier = modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                RoundedCornerShape(trackRadius)
            )
            .padding(4.dp)
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val custom = selectedColor(index)
            SegmentedButton(
                selected = selected,
                onClick = { onSelect(index) },
                shape = RoundedCornerShape(buttonRadius),
                border = BorderStroke(0.dp, Color.Transparent),
                icon = {},
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = custom ?: MaterialTheme.colorScheme.surfaceContainerLowest,
                    activeContentColor = if (custom != null) Color.White else MaterialTheme.colorScheme.onSurface,
                    inactiveContainerColor = Color.Transparent,
                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
