package com.example.returna.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.returna.data.Item
import com.example.returna.data.ItemStatus
import com.example.returna.ui.components.FullScreenImageViewer
import com.example.returna.ui.components.ItemImage
import com.example.returna.ui.components.LargeStatusBadge
import com.example.returna.ui.components.UserAvatar
import com.example.returna.ui.theme.Blue100
import com.example.returna.ui.theme.Blue600
import com.example.returna.ui.theme.Teal100
import com.example.returna.ui.theme.Teal500
import com.example.returna.ui.theme.Teal600
import com.example.returna.util.Formatters
import com.example.returna.viewmodel.ItemLoadState
import com.example.returna.viewmodel.ReturnaViewModel

@Composable
fun ItemDetailsScreen(
    itemId: Long,
    viewModel: ReturnaViewModel,
    onBack: () -> Unit,
    onContact: (String) -> Unit,
    onRecovered: () -> Unit
) {
    val loadState by remember(itemId) { viewModel.itemState(itemId) }
        .collectAsStateWithLifecycle(initialValue = ItemLoadState(loaded = false, item = null))
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    // Items opened from an alert may not be in the list yet: fetch them from Supabase.
    LaunchedEffect(itemId) { viewModel.ensureItem(itemId) }

    var showRecoverDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showFullImage by remember { mutableStateOf(false) }

    val item = loadState.item
    val isMine = item != null && item.ownerId == currentUserId

    when {
        item == null && !loadState.loaded -> Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            contentAlignment = Alignment.Center
        ) { CircularProgressIndicator() }

        item == null -> ItemNotFound(onBack)

        else -> Scaffold(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (item.status != ItemStatus.CLAIMED) {
                    DetailsActionBar(
                        item = item,
                        isMine = isMine,
                        onRecover = { showRecoverDialog = true },
                        onContact = { onContact(item.ownerId) }
                    )
                }
            }
        ) { padding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    HeroImage(item = item, onImageClick = { showFullImage = true })
                    DetailsContent(
                        item = item,
                        isMine = isMine,
                        onContact = { onContact(item.ownerId) }
                    )
                }
                TopOverlay(
                    onBack = onBack,
                    onDelete = if (isMine) ({ showDeleteDialog = true }) else null
                )
            }
        }
    }

    if (showFullImage && item?.imageUrl != null) {
        FullScreenImageViewer(
            model = item.imageUrl,
            contentDescription = item.title,
            onDismiss = { showFullImage = false }
        )
    }

    if (showRecoverDialog && item != null) {
        AlertDialog(
            onDismissRequest = { showRecoverDialog = false },
            icon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null) },
            title = { Text("Mark as recovered?") },
            text = { Text("Are you sure you want to mark \"${item.title}\" as claimed? It moves to your history.") },
            confirmButton = {
                TextButton(onClick = {
                    showRecoverDialog = false
                    viewModel.markRecovered(item)
                    onRecovered()
                }) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showRecoverDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteDialog && item != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            title = { Text("Delete this post?") },
            text = { Text("\"${item.title}\" will be removed permanently.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.deleteItem(item)
                    onBack()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

/** Full-width photo (h-80) with the big status badge overlapping its bottom-right corner. */
@Composable
private fun HeroImage(item: Item, onImageClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(320.dp)
    ) {
        ItemImage(
            item = item,
            iconSize = 96.dp,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (item.imageUrl != null) {
                        Modifier.clickable(onClickLabel = "View full photo", onClick = onImageClick)
                    } else Modifier
                )
        )
        if (item.imageUrl != null) {
            // Hint that the photo can be opened in full.
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.5f),
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.OpenInFull, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tap to view", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        LargeStatusBadge(
            status = item.status,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-24).dp, y = 24.dp)
        )
    }
}

/** Dark gradient at the top with round glass buttons (back, and delete for your own post). */
@Composable
private fun TopOverlay(onBack: () -> Unit, onDelete: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent)))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        GlassButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Back", onBack)
        if (onDelete != null) GlassButton(Icons.Outlined.Delete, "Delete post", onDelete)
    }
}

@Composable
private fun GlassButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.2f),
        contentColor = Color.White,
        modifier = Modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun DetailsContent(item: Item, isMine: Boolean, onContact: () -> Unit) {
    val verb = if (item.reportedAs == ItemStatus.LOST) "Lost" else "Found"
    Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 24.dp)) {
        Text(
            text = item.category.label.uppercase(),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (item.description.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(24.dp))

        // Location + date panel (bg-slate-50 rounded-2xl)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            InfoRow(Icons.Outlined.Place, Blue100, Blue600, "Location $verb", item.location)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            InfoRow(Icons.Outlined.CalendarToday, Teal100, Teal600, "Date $verb", Formatters.longDate(item.dateMillis))
        }
        Spacer(Modifier.height(32.dp))

        // Reported by
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(name = item.ownerName, size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Reported by",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        if (isMine) "You" else item.ownerName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (!isMine && item.status != ItemStatus.CLAIMED) {
                    Surface(
                        onClick = onContact,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = "Message", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(icon: ImageVector, circle: Color, tint: Color, label: String, value: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(circle),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** Fixed bottom bar: teal "Mark as Recovered" for your post, blue "Contact" for others. */
@Composable
private fun DetailsActionBar(
    item: Item,
    isMine: Boolean,
    onRecover: () -> Unit,
    onContact: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            Box(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                if (isMine) {
                    Button(
                        onClick = onRecover,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Teal500, contentColor = Color.White),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Mark as Recovered", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                    }
                } else {
                    Button(
                        onClick = onContact,
                        shape = RoundedCornerShape(12.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (item.status == ItemStatus.LOST) "Contact Owner" else "Contact Finder",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemNotFound(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Item not found", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onBack) {
            Text("Go Back", fontWeight = FontWeight.Medium)
        }
    }
}
