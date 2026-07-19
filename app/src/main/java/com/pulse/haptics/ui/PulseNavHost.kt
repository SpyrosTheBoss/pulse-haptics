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
import com.pulse.haptics.ui.queue.QueueScreen
import com.pulse.haptics.ui.queue.QueueViewModel
import com.pulse.haptics.ui.search.SearchScreen
import com.pulse.haptics.ui.search.SearchViewModel
import com.pulse.haptics.ui.settings.SettingsScreen
import com.pulse.haptics.ui.settings.SettingsViewModel

/**
 * Reserved route names for the app's top-level (bottom-nav) destinations plus
 * the full-screen player.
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
                    onOpenSearch = { navController.navigate(Routes.SEARCH) },
                )
            }
            composable(Routes.PLAYER) {
                PlayerScreen(
                    viewModel = playerViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.SEARCH) {
                val searchViewModel: SearchViewModel = viewModel()
                SearchScreen(
                    viewModel = searchViewModel,
                    onSongClick = { song ->
                        playerViewModel.playQueue(listOf(song), 0)
                        navController.navigate(Routes.PLAYER)
                    },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.QUEUE) {
                val queueViewModel: QueueViewModel = viewModel()
                QueueScreen(
                    viewModel = queueViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.SETTINGS) {
                val settingsViewModel: SettingsViewModel = viewModel()
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}
