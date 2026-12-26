package com.vibeflow.translator.ui.navigation

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.vibeflow.translator.di.AppContainer
import com.vibeflow.translator.ui.components.FloatingBottomNav
import com.vibeflow.translator.ui.components.VibeTab
import com.vibeflow.translator.ui.screens.apps.AppsWhitelistScreen
import com.vibeflow.translator.ui.screens.apps.AppsWhitelistViewModel
import com.vibeflow.translator.ui.screens.history.HistoryScreen
import com.vibeflow.translator.ui.screens.history.HistoryViewModel
import com.vibeflow.translator.ui.screens.home.HomeScreen
import com.vibeflow.translator.ui.screens.home.HomeViewModel
import com.vibeflow.translator.ui.screens.onboarding.OnboardingScreen
import com.vibeflow.translator.ui.screens.onboarding.OnboardingViewModel
import com.vibeflow.translator.ui.screens.settings.SettingsScreen
import com.vibeflow.translator.ui.screens.settings.SettingsViewModel
import com.vibeflow.translator.ui.theme.VibeFlowThemeTokens

private const val ROUTE_ONBOARDING = "onboarding"

@Composable
fun VibeFlowNavHost(
    container: AppContainer,
    onboardingCompleted: Boolean
) {
    val tokens = VibeFlowThemeTokens.colors
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute != null && currentRoute != ROUTE_ONBOARDING

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvas)
    ) {
        NavHost(
            navController = navController,
            startDestination = if (onboardingCompleted) VibeTab.HOME.route else ROUTE_ONBOARDING,
            enterTransition = { fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) },
            exitTransition = { fadeOut(spring(stiffness = Spring.StiffnessMediumLow)) },
            modifier = Modifier.fillMaxSize()
        ) {
            composable(ROUTE_ONBOARDING) {
                val vm: OnboardingViewModel = viewModel(
                    factory = OnboardingViewModel.Factory(
                        prefsManager = container.securePrefsManager,
                        dualAiEngine = container.dualAiEngine,
                        appsRepository = container.installedAppsRepository
                    )
                )
                OnboardingScreen(
                    viewModel = vm,
                    appsRepository = container.installedAppsRepository,
                    onFinished = {
                        navController.navigate(VibeTab.HOME.route) {
                            popUpTo(ROUTE_ONBOARDING) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(VibeTab.HOME.route) {
                val vm: HomeViewModel = viewModel(
                    factory = HomeViewModel.Factory(
                        repository = container.translationRepository,
                        prefsManager = container.securePrefsManager
                    )
                )
                HomeScreen(
                    viewModel = vm,
                    onNavigateToSettings = {
                        navController.navigate(VibeTab.SETTINGS.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }

            composable(VibeTab.APPS.route) {
                val vm: AppsWhitelistViewModel = viewModel(
                    factory = AppsWhitelistViewModel.Factory(
                        prefsManager = container.securePrefsManager,
                        appsRepository = container.installedAppsRepository
                    )
                )
                AppsWhitelistScreen(
                    viewModel = vm,
                    appsRepository = container.installedAppsRepository
                )
            }

            composable(VibeTab.HISTORY.route) {
                val vm: HistoryViewModel = viewModel(
                    factory = HistoryViewModel.Factory(
                        repository = container.translationRepository
                    )
                )
                HistoryScreen(viewModel = vm)
            }

            composable(VibeTab.SETTINGS.route) {
                val vm: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.Factory(
                        prefsManager = container.securePrefsManager,
                        dualAiEngine = container.dualAiEngine,
                        repository = container.translationRepository
                    )
                )
                SettingsScreen(
                    viewModel = vm,
                    onReplayOnboarding = {
                        navController.navigate(ROUTE_ONBOARDING) {
                            launchSingleTop = true
                        }
                    }
                )
            }
        }

        if (showBottomBar) {
            FloatingBottomNav(
                currentRoute = currentRoute,
                onSelectTab = { tab ->
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
