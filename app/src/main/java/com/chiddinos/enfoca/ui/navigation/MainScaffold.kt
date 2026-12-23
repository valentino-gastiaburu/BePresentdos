package com.chiddinos.enfoca.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.chiddinos.enfoca.R
import com.chiddinos.enfoca.ui.home.HomeScreen
import com.chiddinos.enfoca.ui.intentions.PickerScreen
import com.chiddinos.enfoca.ui.onboarding.PermissionsScreen
import com.chiddinos.enfoca.ui.screentime.ScreenTimeScreen
import com.chiddinos.enfoca.ui.sessions.SessionsScreen
import com.chiddinos.enfoca.ui.settings.SettingsScreen
import com.chiddinos.enfoca.ui.stats.StatsScreen

private enum class TopLevel(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
) {
    Home("home", R.string.nav_home, Icons.Filled.Home),
    Sessions("sessions", R.string.nav_sessions, Icons.Filled.Schedule),
    ScreenTime("screentime", R.string.nav_screen_time, Icons.Filled.BarChart),
    Settings("settings", R.string.nav_settings, Icons.Filled.Settings),
}

private const val ROUTE_PERMISSIONS = "permissions"
private const val ROUTE_PICKER = "picker"
private const val ROUTE_STATS = "stats"

@Composable
fun MainScaffold() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBottomBar = TopLevel.entries.any { top -> destination?.hierarchy?.any { it.route == top.route } == true }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevel.entries.forEach { top ->
                        NavigationBarItem(
                            selected = destination?.hierarchy?.any { it.route == top.route } == true,
                            onClick = {
                                navController.navigate(top.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(top.icon, contentDescription = null) },
                            label = { Text(stringResource(top.labelRes), maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(bottom = padding.calculateBottomPadding())) {
            NavHost(
                navController = navController,
                startDestination = TopLevel.Home.route,
                enterTransition = { fadeIn() },
                exitTransition = { fadeOut() },
            ) {
                composable(TopLevel.Home.route) {
                    HomeScreen(
                        onAddApp = { navController.navigate(ROUTE_PICKER) },
                        onOpenPermissions = { navController.navigate(ROUTE_PERMISSIONS) },
                        onOpenStats = { navController.navigate(ROUTE_STATS) },
                    )
                }
                composable(ROUTE_PICKER) {
                    PickerScreen(onDone = { navController.popBackStack() })
                }
                composable(TopLevel.Sessions.route) {
                    SessionsScreen()
                }
                composable(TopLevel.ScreenTime.route) {
                    ScreenTimeScreen()
                }
                composable(TopLevel.Settings.route) {
                    SettingsScreen(
                        onOpenPermissions = { navController.navigate(ROUTE_PERMISSIONS) },
                        onOpenStats = { navController.navigate(ROUTE_STATS) },
                    )
                }
                composable(ROUTE_STATS) {
                    StatsScreen(onBack = { navController.popBackStack() })
                }
                composable(ROUTE_PERMISSIONS) {
                    PermissionsScreen(
                        continueLabel = stringResource(R.string.perm_back),
                        onContinue = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}
