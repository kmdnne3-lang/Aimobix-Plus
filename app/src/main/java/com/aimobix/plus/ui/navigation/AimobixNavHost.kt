package com.aimobix.plus.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aimobix.plus.AimobixApp
import com.aimobix.plus.R
import com.aimobix.plus.ui.components.AimobixBottomBar
import com.aimobix.plus.ui.screens.home.HomeScreen
import com.aimobix.plus.ui.screens.home.HomeViewModel
import com.aimobix.plus.ui.screens.profile.ProfileScreen
import com.aimobix.plus.ui.screens.profile.ProfileViewModel
import com.aimobix.plus.ui.screens.reports.ReportsScreen
import com.aimobix.plus.ui.screens.reports.ReportsViewModel
import com.aimobix.plus.ui.screens.servers.ServersScreen
import com.aimobix.plus.ui.screens.servers.ServersViewModel
import com.aimobix.plus.ui.screens.services.ServicesScreen
import com.aimobix.plus.ui.screens.services.ServicesViewModel
import com.aimobix.plus.ui.screens.settings.ExceptionsScreen
import com.aimobix.plus.ui.screens.settings.SettingsScreen
import com.aimobix.plus.ui.screens.settings.SettingsViewModel
import com.aimobix.plus.ui.screens.settings.ThemeSelectScreen

private val bottomRoutes = listOf("home", "services", "reports", "profile")

@Composable
fun AimobixNavHost(app: AimobixApp) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"

    val accent by app.settingsRepo.accent.collectAsState()
    val themeMode by app.settingsRepo.themeMode.collectAsState()
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val dark = when (themeMode) {
        com.aimobix.plus.data.ThemeMode.DARK -> true
        com.aimobix.plus.data.ThemeMode.LIGHT -> false
        com.aimobix.plus.data.ThemeMode.SYSTEM -> systemDark
    }

    Scaffold(
        bottomBar = {
            if (currentRoute in bottomRoutes) {
                AimobixBottomBar(
                    selectedRoute = currentRoute,
                    onSelect = { route ->
                        navController.navigate(route) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    labels = listOf(
                        androidx.compose.ui.res.stringResource(R.string.nav_home),
                        androidx.compose.ui.res.stringResource(R.string.nav_services),
                        androidx.compose.ui.res.stringResource(R.string.nav_reports),
                        androidx.compose.ui.res.stringResource(R.string.nav_profile)
                    )
                )
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            composable("home") {
                val vm = remember { HomeViewModel(app) }
                HomeScreen(
                    vm = vm,
                    accent = accent,
                    dark = dark,
                    onOpenSettings = { navController.navigate("settings") }
                )
            }
            composable("services") {
                val vm = remember { ServicesViewModel(app) }
                ServicesScreen(
                    vm = vm,
                    onOpenServers = { navController.navigate("servers") }
                )
            }
            composable("servers") {
                val vm = remember { ServersViewModel(app) }
                ServersScreen(vm = vm, accent = accent, dark = dark)
            }
            composable("settings") {
                val vm = remember { SettingsViewModel(app) }
                SettingsScreen(
                    vm = vm,
                    onOpenExceptions = { navController.navigate("exceptions") },
                    onOpenTheme = { navController.navigate("theme") },
                    onOpenReports = { navController.navigate("reports") }
                )
            }
            composable("exceptions") {
                val vm = remember { SettingsViewModel(app) }
                ExceptionsScreen(vm = vm)
            }
            composable("theme") {
                val vm = remember { SettingsViewModel(app) }
                ThemeSelectScreen(vm = vm)
            }
            composable("reports") {
                val vm = remember { ReportsViewModel(app) }
                ReportsScreen(vm = vm, app = app)
            }
            composable("profile") {
                val vm = remember { ProfileViewModel(app) }
                ProfileScreen(
                    vm = vm,
                    accent = accent,
                    onOpenSettings = { navController.navigate("settings") }
                )
            }
        }
    }
}
