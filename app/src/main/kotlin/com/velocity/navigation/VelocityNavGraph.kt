package com.velocity.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.calculateBottomPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.velocity.core.domain.model.Movie
import com.velocity.ui.details.DetailsRoute
import com.velocity.ui.home.HomeRoute
import com.velocity.ui.library.LibraryRoute
import com.velocity.ui.player.PlayerRoute
import com.velocity.ui.profile.ProfileScreen
import com.velocity.ui.search.SearchRoute

@Composable
fun VelocityApp() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = currentRoute in topDestinations.map(TopDestination::route)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) VelocityBottomBar(navController, currentRoute)
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = if (showBottomBar) padding.calculateBottomPadding() else 0.dp),
        ) {
            VelocityNavHost(navController)
        }
    }
}

@Composable
private fun VelocityNavHost(navController: NavHostController) {
    fun details(movie: Movie) {
        navController.navigate(VelocityRoutes.details(movie.subjectId, movie.detailPath))
    }
    fun play(movie: Movie, season: Int = 0, episode: Int = 0) {
        navController.navigate(
            VelocityRoutes.player(movie.subjectId, movie.detailPath, season, episode),
        )
    }

    NavHost(
        navController = navController,
        startDestination = VelocityRoutes.HOME,
    ) {
        composable(VelocityRoutes.HOME) {
            HomeRoute(
                onDetails = ::details,
                onPlay = { movie, season, episode -> play(movie, season, episode) },
            )
        }
        composable(VelocityRoutes.SEARCH) {
            SearchRoute(onDetails = ::details)
        }
        composable(VelocityRoutes.LIBRARY) {
            LibraryRoute(
                onDetails = ::details,
                onPlay = { movie, season, episode -> play(movie, season, episode) },
            )
        }
        composable(VelocityRoutes.PROFILE) {
            ProfileScreen()
        }
        composable(
            route = VelocityRoutes.DETAILS,
            arguments = listOf(
                navArgument(VelocityRoutes.ARG_SUBJECT_ID) { type = NavType.StringType },
                navArgument(VelocityRoutes.ARG_DETAIL_PATH) { type = NavType.StringType },
            ),
        ) {
            DetailsRoute(
                onBack = navController::popBackStack,
                onPlay = { movie, season, episode -> play(movie, season, episode) },
            )
        }
        composable(
            route = VelocityRoutes.PLAYER,
            arguments = listOf(
                navArgument(VelocityRoutes.ARG_SUBJECT_ID) { type = NavType.StringType },
                navArgument(VelocityRoutes.ARG_DETAIL_PATH) { type = NavType.StringType },
                navArgument(VelocityRoutes.ARG_SEASON) {
                    type = NavType.IntType
                    defaultValue = 0
                },
                navArgument(VelocityRoutes.ARG_EPISODE) {
                    type = NavType.IntType
                    defaultValue = 0
                },
            ),
        ) {
            PlayerRoute(onBack = navController::popBackStack)
        }
    }
}

@Composable
private fun VelocityBottomBar(
    navController: NavHostController,
    currentRoute: String?,
) {
    NavigationBar(
        containerColor = Color(0xF2111923),
        tonalElevation = androidx.compose.ui.unit.Dp.Hairline,
    ) {
        topDestinations.forEach { destination ->
            val selected = currentRoute == destination.route
            NavigationBarItem(
                selected = selected,
                onClick = {
                    navController.navigate(destination.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = {
                    Icon(
                        if (selected) destination.selectedIcon else destination.icon,
                        contentDescription = destination.label,
                    )
                },
                label = { Text(destination.label) },
            )
        }
    }
}

private data class TopDestination(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
)

private val topDestinations = listOf(
    TopDestination(VelocityRoutes.HOME, "Home", Icons.Outlined.Home, Icons.Filled.Home),
    TopDestination(VelocityRoutes.SEARCH, "Discover", Icons.Outlined.Search, Icons.Filled.Search),
    TopDestination(
        VelocityRoutes.LIBRARY,
        "Library",
        Icons.Outlined.VideoLibrary,
        Icons.Filled.VideoLibrary,
    ),
    TopDestination(VelocityRoutes.PROFILE, "Profile", Icons.Outlined.Person, Icons.Filled.Person),
)
