package com.example.returna.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.returna.data.Category
import com.example.returna.data.ItemStatus

fun Category.icon(): ImageVector = when (this) {
    Category.ELECTRONICS -> Icons.Filled.Headphones
    Category.KEYS -> Icons.Filled.Key
    Category.WALLET -> Icons.Filled.AccountBalanceWallet
    Category.CLOTHING -> Icons.Filled.Checkroom
    Category.BOOKS -> Icons.AutoMirrored.Filled.MenuBook
    Category.OTHER -> Icons.Filled.Inventory2
}

/** Rounded square with the category icon, tinted by the item's status. */
@Composable
fun CategoryAvatar(
    category: Category,
    status: ItemStatus,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val tint = statusColor(status)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = category.icon(),
            contentDescription = category.label,
            tint = tint,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}
