package com.pulse.haptics.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pulse.haptics.ui.components.BeatGlow
import com.pulse.haptics.ui.components.Island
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
import com.pulse.haptics.ui.workout.WorkoutScreen
import com.pulse.haptics.ui.workout.WorkoutViewModel

/**
 * Reserved route names for the app's top-level (bottom-nav) destinations plus
 * the full-screen player.
 */
object Routes {
    const val LIBRARY = "library"
    const val PLAYER = "player"
    const val SEARCH = "search"
    const val QUEUE = "queue"
    const val WORKOUT = "workout"
    const val SETTINGS = "settings"
}

/** Top-level destinations that show the floating island. */
private val IslandRoutes =
    setOf(Routes.LIBRARY, Routes.SEARCH, Routes.QUEUE, Routes.WORKOUT, Routes.SETTINGS)

@Composable
fun PulseNavHost() {
    val navController = rememberNavController()
    val playerViewModel: PlayerViewModel = viewModel()
    val playback by playerViewModel.playbackState.collectAsState()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showIsland = currentDestination?.hierarchy?.any { it.route in IslandRoutes } == true

    // The island floats *over* content rather than occupying a Scaffold bottom bar, so
    // screens can let their lists scroll underneath it. Each screen is responsible for
    // padding its own scrollable content by IslandContentBottomPadding.
    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Routes.LIBRARY,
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
            composable(Routes.WORKOUT) {
                val workoutViewModel: WorkoutViewModel = viewModel()
                WorkoutScreen(
                    viewModel = workoutViewModel,
                    playerViewModel = playerViewModel,
                    onOpenPlayer = { navController.navigate(Routes.PLAYER) },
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

        if (showIsland) {
            // Under the island, over screen content: the whole app breathes on the downbeat.
            // The Player route is excluded -- its full-bleed background already does this.
            BeatGlow(ticks = playerViewModel.ticks)
            Island(
                currentDestination = currentDestination,
                playback = playback,
                ticks = playerViewModel.ticks,
                onNavigate = { route ->
                    navController.navigate(route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onChipClick = { navController.navigate(Routes.PLAYER) },
                onTogglePlayPause = playerViewModel::togglePlayPause,
                onSkipPrevious = playerViewModel::skipPrevious,
                onSkipNext = playerViewModel::skipNext,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
