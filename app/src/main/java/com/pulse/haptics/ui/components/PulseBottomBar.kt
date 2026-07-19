package com.pulse.haptics.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavDestination
import com.pulse.haptics.ui.Routes

private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

private val BottomNavItems = listOf(
    BottomNavItem(Routes.LIBRARY, "Library", Icons.Filled.MusicNote),
    BottomNavItem(Routes.SEARCH, "Search", Icons.Filled.Search),
    BottomNavItem(Routes.QUEUE, "Queue", Icons.AutoMirrored.Filled.QueueMusic),
    BottomNavItem(Routes.SETTINGS, "Settings", Icons.Filled.Settings),
)

/**
 * Floating, pill-shaped bottom navigation bar for the top-level destinations
 * (Library, Search, Queue, Settings). Styled distinctly from the stock
 * [NavigationBar] with rounded top corners and an elevated surface so it
 * reads as a deliberate design choice rather than the Material default.
 */
@Composable
fun PulseBottomBar(
    currentDestination: NavDestination?,
    onNavigate: (String) -> Unit,
) {
    NavigationBar(
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 20.dp, bottomEnd = 20.dp)),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
    ) {
        BottomNavItems.forEach { item ->
            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
            PulseBottomBarItem(
                selected = selected,
                onClick = { onNavigate(item.route) },
                icon = item.icon,
                label = item.label,
            )
        }
    }
}

@Composable
private fun RowScope.PulseBottomBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = { Icon(imageVector = icon, contentDescription = label) },
        label = { Text(label) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedTextColor = MaterialTheme.colorScheme.secondary,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}
