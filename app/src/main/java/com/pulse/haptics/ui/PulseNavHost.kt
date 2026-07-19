package com.pulse.haptics.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.pulse.haptics.ui.library.LibraryScreen
import com.pulse.haptics.ui.library.LibraryViewModel
import com.pulse.haptics.ui.player.PlayerScreen
import com.pulse.haptics.ui.player.PlayerViewModel

private const val ROUTE_LIBRARY = "library"
private const val ROUTE_PLAYER = "player"

@Composable
fun PulseNavHost() {
    val navController = rememberNavController()
    val playerViewModel: PlayerViewModel = viewModel()

    NavHost(navController = navController, startDestination = ROUTE_LIBRARY) {
        composable(ROUTE_LIBRARY) {
            val libraryViewModel: LibraryViewModel = viewModel()
            LibraryScreen(
                viewModel = libraryViewModel,
                playerViewModel = playerViewModel,
                onOpenPlayer = { navController.navigate(ROUTE_PLAYER) },
            )
        }
        composable(ROUTE_PLAYER) {
            PlayerScreen(
                viewModel = playerViewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
