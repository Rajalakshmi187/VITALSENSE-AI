package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.ai.HealthAssistantViewModel
import com.example.domain.model.MetricType
import com.example.firebase.signOutGoogle
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.screens.assistant.AssistantScreen
import com.example.ui.screens.auth.WelcomeAuthScreen
import com.example.ui.screens.detail.MetricDetailScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.insights.InsightsScreen
import com.example.ui.screens.onboarding.OnboardingScreen
import com.example.ui.screens.profile.ProfileSettingsScreen
import com.example.ui.screens.profile.ProfileSetupScreen
import com.example.ui.screens.splash.SplashScreen
import com.example.ui.screens.tabs.HistoryScreen
import com.example.ui.screens.tabs.TrendsScreen
import com.example.ui.screens.wellness.BreathingExerciseScreen
import com.example.ui.screens.wellness.RemindersGoalsBadgesScreen

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val WELCOME_AUTH = "welcome_auth"
    const val PROFILE_SETUP = "profile_setup"
    const val PROFILE_EDIT = "profile_edit"
    const val HOME = "home"
    const val TRENDS = "trends"
    const val ASSISTANT = "assistant"
    const val HISTORY = "history"
    const val PROFILE = "profile"
    const val INSIGHTS = "insights"
    const val WELLNESS = "wellness"
    const val BREATHING = "breathing"
    const val METRIC_DETAIL = "metric_detail/{metricType}"

    fun metricDetail(metricType: MetricType) = "metric_detail/${metricType.routeKey}"
}

private data class BottomDest(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val mainDestinations = listOf(
    BottomDest(Routes.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    BottomDest(Routes.TRENDS, R.string.nav_trends, Icons.Rounded.ShowChart, Icons.Outlined.ShowChart, "nav_trends"),
    BottomDest(Routes.ASSISTANT, R.string.nav_assistant, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_assistant"),
    BottomDest(Routes.HISTORY, R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
    BottomDest(Routes.PROFILE, R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
)

private val bottomNavRoutes = mainDestinations.map { it.route }.toSet()

@Composable
fun VitalSenseAppNav(
    uiState: MainUiState,
    viewModel: MainViewModel
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = CredentialManager.create(context)
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showMainChrome = currentRoute in bottomNavRoutes

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showMainChrome && !useRail) {
                    NavigationBar(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        mainDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showMainChrome && useRail) {
                    NavigationRail {
                        mainDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.SPLASH,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.SPLASH) {
                        SplashScreen(
                            isBootstrapped = !uiState.isLoading,
                            onFinished = {
                                val target = when {
                                    !uiState.prefs.onboardingCompleted -> Routes.ONBOARDING
                                    !uiState.prefs.guestSessionStarted && !uiState.authUser.isSignedIn -> Routes.WELCOME_AUTH
                                    !uiState.profile.isCompleted -> Routes.PROFILE_SETUP
                                    else -> Routes.HOME
                                }
                                navController.navigate(target) {
                                    popUpTo(Routes.SPLASH) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(Routes.ONBOARDING) {
                        OnboardingScreen(
                            onFinished = { acceptedDisclaimer ->
                                viewModel.completeOnboarding(acceptedDisclaimer)
                                navController.navigate(Routes.WELCOME_AUTH) {
                                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(Routes.WELCOME_AUTH) {
                        WelcomeAuthScreen(
                            onGoogleAuthSuccess = {
                                viewModel.continueAsGuest()
                                val target = if (uiState.profile.isCompleted) Routes.HOME else Routes.PROFILE_SETUP
                                navController.navigate(target) {
                                    popUpTo(Routes.WELCOME_AUTH) { inclusive = true }
                                }
                            },
                            onContinueAsGuest = {
                                viewModel.continueAsGuest()
                                val target = if (uiState.profile.isCompleted) Routes.HOME else Routes.PROFILE_SETUP
                                navController.navigate(target) {
                                    popUpTo(Routes.WELCOME_AUTH) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(Routes.PROFILE_SETUP) {
                        ProfileSetupScreen(
                            existingProfile = uiState.profile,
                            isEditing = false,
                            onSave = { savedProfile ->
                                viewModel.saveProfile(savedProfile) {
                                    navController.navigate(Routes.HOME) {
                                        popUpTo(Routes.PROFILE_SETUP) { inclusive = true }
                                    }
                                }
                            }
                        )
                    }

                    composable(Routes.PROFILE_EDIT) {
                        ProfileSetupScreen(
                            existingProfile = uiState.profile,
                            isEditing = true,
                            onBack = { navController.popBackStack() },
                            onSave = { savedProfile ->
                                viewModel.saveProfile(savedProfile) {
                                    navController.popBackStack()
                                }
                            }
                        )
                    }

                    composable(Routes.HOME) {
                        HomeScreen(
                            uiState = uiState,
                            onSelectScenario = viewModel::setDemoScenario,
                            onToggleDemoPaused = viewModel::toggleDemoPaused,
                            onToggleTheme = viewModel::cycleQuickTheme,
                            onOpenProfile = { navigateTopTab(Routes.PROFILE) },
                            onOpenMetricDetail = { metric ->
                                navController.navigate(Routes.metricDetail(metric))
                            },
                            onOpenInsights = { navController.navigate(Routes.INSIGHTS) },
                            onOpenWellness = { navController.navigate(Routes.WELLNESS) },
                            onOpenBreathing = { navController.navigate(Routes.BREATHING) },
                            onExportPdf = viewModel::exportWeeklyPdf,
                            onAddManualReading = viewModel::addManualReading,
                            onDismissAlert = viewModel::dismissAlert
                        )
                    }

                    composable(Routes.WELLNESS) {
                        RemindersGoalsBadgesScreen(
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onSaveReminder = viewModel::saveReminder,
                            onToggleReminder = viewModel::toggleReminder,
                            onDeleteReminder = viewModel::deleteReminder,
                            onTestReminder = viewModel::sendTestReminder,
                            onUpdateGoal = viewModel::updateGoal
                        )
                    }

                    composable(Routes.BREATHING) {
                        BreathingExerciseScreen(
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = Routes.METRIC_DETAIL,
                        arguments = listOf(navArgument("metricType") { type = NavType.StringType })
                    ) { entry ->
                        val type = MetricType.fromRouteKey(entry.arguments?.getString("metricType"))
                        MetricDetailScreen(
                            metricType = type,
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onUpdateReading = viewModel::updateReading,
                            onDeleteReading = viewModel::deleteReading
                        )
                    }

                    composable(Routes.INSIGHTS) {
                        InsightsScreen(
                            uiState = uiState,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.TRENDS) {
                        TrendsScreen(
                            uiState = uiState,
                            onOpenInsights = { navController.navigate(Routes.INSIGHTS) }
                        )
                    }

                    composable(Routes.ASSISTANT) {
                        val assistantKey = uiState.authUser.uid ?: "guest"
                        val assistantViewModel: HealthAssistantViewModel = viewModel(key = assistantKey)
                        AssistantScreen(
                            uiState = uiState,
                            assistantViewModel = assistantViewModel
                        )
                    }

                    composable(Routes.HISTORY) {
                        HistoryScreen(
                            uiState = uiState,
                            onAddManualReading = viewModel::addManualReading,
                            onUpdateReading = viewModel::updateReading,
                            onDeleteReading = viewModel::deleteReading
                        )
                    }

                    composable(Routes.PROFILE) {
                        ProfileSettingsScreen(
                            uiState = uiState,
                            hasNotificationPermission = viewModel.hasNotificationPermission(),
                            healthConnectPermissions = viewModel.requiredHealthConnectPermissions(),
                            onHealthConnectPermissionsResult = viewModel::onHealthConnectPermissionsResult,
                            onSyncHealthConnect = viewModel::syncFromHealthConnect,
                            onEditProfile = { navController.navigate(Routes.PROFILE_EDIT) },
                            onOpenWellness = { navController.navigate(Routes.WELLNESS) },
                            onOpenBreathing = { navController.navigate(Routes.BREATHING) },
                            onSelectDataSource = viewModel::setPreferredDataSource,
                            onToggleDemoMode = viewModel::setDemoModeEnabled,
                            onRegenerateDemoHistory = viewModel::regenerateDemoHistory,
                            onSelectTheme = viewModel::setThemeMode,
                            onSelectLanguage = viewModel::setLanguage,
                            onUpdateGoal = viewModel::updateGoal,
                            onUpdateAlertLimits = viewModel::updateAlertLimits,
                            onExportPdf = viewModel::exportWeeklyPdf,
                            onExportCsv = viewModel::exportReadingsCsv,
                            onSyncNow = viewModel::syncNow,
                            onSignOut = {
                                signOutGoogle(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onBeforeSignOut = { viewModel.detachCloudListeners() },
                                    onSignOutComplete = {
                                        navController.navigate(Routes.WELCOME_AUTH) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                )
                            },
                            onDeleteAccountAndData = {
                                viewModel.deleteAccountAndAllData { success, _ ->
                                    if (success) {
                                        signOutGoogle(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onBeforeSignOut = { viewModel.detachCloudListeners() },
                                            onSignOutComplete = {
                                                navController.navigate(Routes.WELCOME_AUTH) {
                                                    popUpTo(0) { inclusive = true }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
