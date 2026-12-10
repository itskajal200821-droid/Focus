package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.navigation.AppRoutes
import com.example.ui.screens.AppBlockingScreen
import com.example.ui.screens.AppSelectionScreen
import com.example.ui.screens.FocusTimerScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ScreenTimeStatsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StrictModeScreen
import com.example.ui.screens.StudyScheduleScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.FocusLockTheme
import com.example.ui.viewmodel.FocusViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: FocusViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            // Re-check permissions & stats whenever returning from Android System Settings
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.refreshAll()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            FocusLockTheme(
                themeMode = state.settings.themeMode,
                accentTheme = state.settings.accentTheme,
            ) {
                FocusLockAppShell(viewModel = viewModel, state = state)
            }
        }
    }
}

private data class TopNavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

@Composable
private fun FocusLockAppShell(
    viewModel: FocusViewModel,
    state: com.example.ui.viewmodel.FocusUiState,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val snackbarHostState = remember { SnackbarHostState() }
    val bannerText = state.statusBannerMessage ?: state.timerState.lastCompletedMessage
    LaunchedEffect(bannerText) {
        if (!bannerText.isNullOrBlank()) {
            snackbarHostState.showSnackbar(bannerText)
            viewModel.dismissBanner()
        }
    }

    // Automatically route past welcome on return visits once onboarding state settles
    val startDestination = if (state.settings.onboardingCompleted) AppRoutes.HOME else AppRoutes.WELCOME
    LaunchedEffect(state.settings.onboardingCompleted) {
        if (state.settings.onboardingCompleted && currentRoute == AppRoutes.WELCOME) {
            navController.navigate(AppRoutes.HOME) {
                popUpTo(AppRoutes.WELCOME) { inclusive = true }
            }
        }
    }

    val topDestinations = remember {
        listOf(
            TopNavDestination(AppRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
            TopNavDestination(AppRoutes.APP_BLOCKING, "Block", Icons.Rounded.Block, Icons.Outlined.Block),
            TopNavDestination(AppRoutes.FOCUS_TIMER, "Focus", Icons.Rounded.Timer, Icons.Outlined.Timer),
            TopNavDestination(AppRoutes.SCREEN_TIME, "Stats", Icons.Rounded.QueryStats, Icons.Outlined.QueryStats),
            TopNavDestination(AppRoutes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
        )
    }

    val showChrome = currentRoute != null && currentRoute != AppRoutes.WELCOME

    val navigateToTop: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showChrome && useRail) {
                    NavigationRail {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.route}"),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(AppRoutes.WELCOME) {
                        WelcomeScreen(
                            health = state.systemHealth,
                            onRefreshPermissions = viewModel::refreshPermissions,
                            onContinueToApp = {
                                viewModel.completeOnboarding()
                                navController.navigate(AppRoutes.HOME) {
                                    popUpTo(AppRoutes.WELCOME) { inclusive = true }
                                }
                            },
                        )
                    }

                    composable(AppRoutes.HOME) {
                        HomeDashboardScreen(
                            state = state,
                            onNavigate = { route ->
                                if (route in topDestinations.map { it.route }) {
                                    navigateToTop(route)
                                } else {
                                    navController.navigate(route)
                                }
                            },
                            onRefreshPermissions = viewModel::refreshPermissions,
                            onQuickStartFocus = {
                                viewModel.startFocusTimer(
                                    mode = "POMODORO",
                                    minutes = state.settings.pomodoroWorkMinutes,
                                    label = "Pomodoro Focus",
                                    strict = false,
                                )
                                navigateToTop(AppRoutes.FOCUS_TIMER)
                            },
                        )
                    }

                    composable(AppRoutes.APP_SELECTION) {
                        AppSelectionScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onRefreshApps = viewModel::loadInstalledApps,
                            onToggleApp = viewModel::toggleAppInBlockList,
                            onConfigureRules = {
                                navController.navigate(AppRoutes.APP_BLOCKING) {
                                    popUpTo(AppRoutes.APP_SELECTION) { inclusive = true }
                                }
                            },
                        )
                    }

                    composable(AppRoutes.APP_BLOCKING) {
                        AppBlockingScreen(
                            state = state,
                            onOpenAppSelection = { navController.navigate(AppRoutes.APP_SELECTION) },
                            onUpdateAppRule = viewModel::updateAppBlockingRule,
                            onQuickTempBlock = viewModel::applyQuickTempBlock,
                            onRemoveBlockedApp = { pkg ->
                                val target = state.installedApps.firstOrNull { it.packageName == pkg }
                                if (target != null) {
                                    viewModel.toggleAppInBlockList(target, false)
                                } else {
                                    viewModel.toggleAppInBlockList(
                                        com.example.system.InstalledAppInfo(pkg, pkg, "App", null),
                                        false,
                                    )
                                }
                            },
                            onToggleDistractionRule = viewModel::setDistractionRuleEnabled,
                            onSetDistractionAction = viewModel::setDistractionRuleAction,
                        )
                    }

                    composable(AppRoutes.STUDY_SCHEDULE) {
                        StudyScheduleScreen(
                            state = state,
                            onSaveSchedule = viewModel::saveStudySchedule,
                            onToggleSchedule = viewModel::toggleScheduleEnabled,
                            onDeleteSchedule = viewModel::deleteSchedule,
                            onOpenAppSelection = { navController.navigate(AppRoutes.APP_SELECTION) },
                        )
                    }

                    composable(AppRoutes.FOCUS_TIMER) {
                        FocusTimerScreen(
                            state = state,
                            onStartTimer = viewModel::startFocusTimer,
                            onPauseTimer = viewModel::pauseFocusTimer,
                            onResumeTimer = viewModel::resumeFocusTimer,
                            onStopTimer = viewModel::stopFocusTimer,
                            onEmergencyUnlock = viewModel::unlockStrictModeEmergency,
                        )
                    }

                    composable(AppRoutes.SCREEN_TIME) {
                        ScreenTimeStatsScreen(
                            state = state,
                            onRefreshStats = viewModel::refreshUsageStats,
                        )
                    }

                    composable(AppRoutes.STRICT_MODE) {
                        StrictModeScreen(
                            state = state,
                            onActivateStrictMode = viewModel::activateStrictMode,
                            onEmergencyUnlock = viewModel::unlockStrictModeEmergency,
                            onUpdateEmergencyConfig = viewModel::updateEmergencyExitConfig,
                        )
                    }

                    composable(AppRoutes.SETTINGS) {
                        SettingsScreen(
                            state = state,
                            onThemeModeChange = viewModel::setThemeMode,
                            onAccentThemeChange = viewModel::setAccentTheme,
                            onDailyGoalChange = viewModel::setDailyStudyGoal,
                            onPomodoroDurationsChange = viewModel::updatePomodoroDurations,
                            onSaveGlobalMessage = viewModel::setGlobalBlockMessage,
                            onUpdateNotifications = viewModel::updateNotificationSettings,
                            onClearHistory = viewModel::clearLocalHistory,
                            onOpenWelcome = { navController.navigate(AppRoutes.WELCOME) },
                            onRefreshPermissions = viewModel::refreshPermissions,
                        )
                    }
                }
            }
        }
    }
}
