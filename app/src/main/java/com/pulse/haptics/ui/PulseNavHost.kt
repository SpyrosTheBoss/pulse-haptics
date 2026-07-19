package com.pulse.haptics.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pulse.haptics.ui.components.PulseBottomBar
import com.pulse.haptics.ui.library.LibraryScreen
import com.pulse.haptics.ui.library.LibraryViewModel
import com.pulse.haptics.ui.player.PlayerScreen
import com.pulse.haptics.ui.player.PlayerViewModel

/**
 * Reserved route names for the app's top-level (bottom-nav) destinations plus
 * the full-screen player. Search/Queue/Settings are declared here so the
 * bottom bar and other units can reference stable route constants, but their
 * `composable(...)` destinations are intentionally not registered yet.
 */
object Routes {
    const val LIBRARY = "library"
    const val PLAYER = "player"
    const val SEARCH = "search"
    const val QUEUE = "queue"
    const val SETTINGS = "settings"
}

/** Top-level destinations that show the floating bottom navigation bar. */
private val BottomBarRoutes = setOf(Routes.LIBRARY, Routes.SEARCH, Routes.QUEUE, Routes.SETTINGS)

@Composable
fun PulseNavHost() {
    val navController = rememberNavController()
    val playerViewModel: PlayerViewModel = viewModel()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = currentDestination?.hierarchy?.any { it.route in BottomBarRoutes } == true

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                PulseBottomBar(
                    currentDestination = currentDestination,
                    onNavigate = { route ->
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.LIBRARY,
            modifier = Modifier.padding(padding),
        ) {
            composable(Routes.LIBRARY) {
                val libraryViewModel: LibraryViewModel = viewModel()
                LibraryScreen(
                    viewModel = libraryViewModel,
                    playerViewModel = playerViewModel,
                    onOpenPlayer = { navController.navigate(Routes.PLAYER) },
                )
            }
            composable(Routes.PLAYER) {
                PlayerScreen(
                    viewModel = playerViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
            // TODO(coordinator): wire in SearchScreen/QueueScreen/SettingsScreen once merged
        }
    }
}
