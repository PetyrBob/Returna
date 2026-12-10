package com.example.returna.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * How far the round Report button sticks up above the navigation bar.
 * ReturnaApp lets screen content run under this see-through strip.
 */
val ReportButtonOverlap = 28.dp

/** Width of the empty space at each end of the bar, relative to one tab (1f = a full tab). */
private const val EdgeSpaceWeight = 0.35f

private data class BottomDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val leftDestinations = listOf(
    BottomDestination(Routes.HOME, "Home", Icons.Outlined.Home),
    BottomDestination(Routes.SEARCH, "Search", Icons.Outlined.Search)
)

private val rightDestinations = listOf(
    BottomDestination(Routes.ALERTS, "Alerts", Icons.Outlined.Notifications),
    BottomDestination(Routes.PROFILE, "Profile", Icons.Outlined.Person)
)

/** Bottom bar like the Figma design: Home · Search · (+) · Alerts · Profile. */
@Composable
fun ReturnaBottomBar(
    currentRoute: String?,
    unreadCount: Int,
    onNavigate: (String) -> Unit,
    onReportClick: () -> Unit
) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    Box(Modifier.fillMaxWidth()) {
        // White bar with a thin top border (bg-white border-t border-slate-200)
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 0.dp,
            modifier = Modifier
                .padding(top = ReportButtonOverlap)
                .drawWithContent {
                    drawContent()
                    drawLine(
                        color = borderColor,
                        start = Offset(0f, 0f),
                        end = Offset(size.width, 0f),
                        strokeWidth = 1.dp.toPx()
                    )
                }
        ) {
            // Small spacers at both ends pull Home and Profile in from the screen edges.
            Spacer(Modifier.weight(EdgeSpaceWeight))
            leftDestinations.forEach { destination ->
                BottomItem(destination, currentRoute, unreadCount, onNavigate)
            }
            // Empty middle slot; the raised Report button sits above it.
            Spacer(Modifier.weight(1f))
            rightDestinations.forEach { destination ->
                BottomItem(destination, currentRoute, unreadCount, onNavigate)
            }
            Spacer(Modifier.weight(EdgeSpaceWeight))
        }

        FloatingActionButton(
            onClick = onReportClick,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 10.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 4.dp)
                .size(60.dp)
        ) {
            Icon(
                Icons.Outlined.AddCircleOutline,
                contentDescription = "Report an item",
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BottomItem(
    destination: BottomDestination,
    currentRoute: String?,
    unreadCount: Int,
    onNavigate: (String) -> Unit
) {
    NavigationBarItem(
        selected = currentRoute == destination.route,
        onClick = { onNavigate(destination.route) },
        icon = {
            if (destination.route == Routes.ALERTS && unreadCount > 0) {
                BadgedBox(badge = { Badge { Text(unreadCount.toString()) } }) {
                    Icon(destination.icon, contentDescription = destination.label)
                }
            } else {
                Icon(destination.icon, contentDescription = destination.label)
            }
        },
        label = { Text(destination.label, style = MaterialTheme.typography.labelSmall) },
        // Active tab = blue icon and label, no pill behind it (like the design)
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = Color.Transparent,
            unselectedIconColor = MaterialTheme.colorScheme.outline,
            unselectedTextColor = MaterialTheme.colorScheme.outline
        )
    )
}
