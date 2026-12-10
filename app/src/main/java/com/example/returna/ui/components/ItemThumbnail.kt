package com.example.returna.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.returna.data.Item

/**
 * The item's photo (cropped to fill, like CSS object-cover).
 * Posts without a photo show their category icon on a grey background instead.
 */
@Composable
fun ItemImage(
    item: Item,
    modifier: Modifier = Modifier,
    iconSize: Dp = 40.dp
) {
    val imageUrl = item.imageUrl
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = item.category.icon(),
                contentDescription = item.category.label,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
