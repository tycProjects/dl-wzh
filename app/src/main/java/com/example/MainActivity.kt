package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessAlarm
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AccessAlarm
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.outlined.Person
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.model.AlarmSoundSource
import com.example.domain.model.AppLanguage
import com.example.ui.localization.AppStrings
import com.example.ui.screens.AlarmScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PrayerScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.ManOfFajarTheme
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.MainViewModel

object AppRoutes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val PRAYER = "prayer"
    const val ALARM = "alarm"
    const val PROGRESS = "progress"
    const val PROFILE = "profile"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val prefs = uiState.preferences

            val layoutDir = if (prefs.language == AppLanguage.ARABIC) LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                ManOfFajarTheme(
                    themeStyle = prefs.themeStyle,
                    themeMode = prefs.themeMode,
                    accentOption = prefs.accentColor,
                    reduceMotionOverride = prefs.reduceMotionOverride
                ) {
                    ManOfFajarAppRoot(uiState = uiState, viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
fun ManOfFajarAppRoot(
    uiState: MainUiState,
    viewModel: MainViewModel
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var openQiblaOnPrayerTab by remember { mutableStateOf(false) }
    var openNotificationsOnProfileTab by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.statusBannerMessage) {
        val msg = uiState.statusBannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBannerMessage()
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.SPLASH
    val showNavigationChrome = currentRoute in setOf(
        AppRoutes.HOME,
        AppRoutes.PRAYER,
        AppRoutes.ALARM,
        AppRoutes.PROGRESS,
        AppRoutes.PROFILE
    )

    val strings = AppStrings.forLanguage(uiState.preferences.language)
    val tabs = remember(strings) {
        listOf(
            BottomTab(AppRoutes.HOME, strings.navHome, Icons.Filled.Home, Icons.Outlined.Home),
            BottomTab(AppRoutes.PRAYER, strings.navPrayer, Icons.Filled.Mosque, Icons.Outlined.Mosque),
            BottomTab(AppRoutes.ALARM, strings.navAlarm, Icons.Filled.AccessAlarm, Icons.Outlined.AccessAlarm),
            BottomTab(AppRoutes.PROGRESS, strings.navProgress, Icons.Filled.BarChart, Icons.Outlined.BarChart),
            BottomTab(AppRoutes.PROFILE, strings.navProfile, Icons.Filled.Person, Icons.Outlined.Person)
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 720.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showNavigationChrome && !isWideScreen) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    openQiblaOnPrayerTab = false
                                    openNotificationsOnProfileTab = false
                                    navController.navigate(tab.route) {
                                        popUpTo(AppRoutes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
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
                if (showNavigationChrome && isWideScreen) {
                    NavigationRail {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    openQiblaOnPrayerTab = false
                                    openNotificationsOnProfileTab = false
                                    navController.navigate(tab.route) {
                                        popUpTo(AppRoutes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.SPLASH,
                        modifier = if (showNavigationChrome) Modifier.widthIn(max = 760.dp).fillMaxSize() else Modifier.fillMaxSize()
                    ) {
                        composable(AppRoutes.SPLASH) {
                            SplashScreen(
                                onFinished = {
                                    val dest = if (uiState.preferences.onboardingCompleted) AppRoutes.HOME else AppRoutes.ONBOARDING
                                    navController.navigate(dest) {
                                        popUpTo(AppRoutes.SPLASH) { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable(AppRoutes.ONBOARDING) {
                            OnboardingScreen(
                                preferences = uiState.preferences,
                                exactAlarmPermitted = uiState.exactAlarmPermitted,
                                onSelectThemeStyle = viewModel::updateThemeStyle,
                                onSelectThemeMode = viewModel::updateThemeMode,
                                onSelectLanguage = viewModel::updateLanguage,
                                onLocationDetected = viewModel::updateLocation,
                                onComplete = {
                                    viewModel.completeOnboarding()
                                    navController.navigate(AppRoutes.HOME) {
                                        popUpTo(AppRoutes.ONBOARDING) { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable(AppRoutes.HOME) {
                            HomeDashboardScreen(
                                uiState = uiState,
                                onTogglePrayerCompleted = viewModel::recordPrayerStatus,
                                onOpenQibla = {
                                    openQiblaOnPrayerTab = true
                                    navController.navigate(AppRoutes.PRAYER) {
                                        popUpTo(AppRoutes.HOME) { saveState = true }
                                        launchSingleTop = true
                                    }
                                },
                                onOpenNotifications = {
                                    openNotificationsOnProfileTab = true
                                    navController.navigate(AppRoutes.PROFILE) {
                                        popUpTo(AppRoutes.HOME) { saveState = true }
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable(AppRoutes.PRAYER) {
                            PrayerScreen(
                                uiState = uiState,
                                initialTabQibla = openQiblaOnPrayerTab,
                                onLocationSelected = viewModel::updateLocation
                            )
                        }

                        composable(AppRoutes.ALARM) {
                            AlarmScreen(
                                uiState = uiState,
                                onSaveAlarm = viewModel::saveAlarmConfig,
                                onAddCustomAlarm = viewModel::addCustomAlarm,
                                onDeleteCustomAlarm = viewModel::deleteCustomAlarm,
                                onTogglePreview = { previewId, src, vol ->
                                    viewModel.togglePreviewSound(context, previewId, src, vol)
                                },
                                onTestAlarm = viewModel::triggerTestAlarm,
                                onRestoreUploadedAdhanForAll = viewModel::restoreAllAlarmsToUploadedAdhan
                            )
                        }

                        composable(AppRoutes.PROGRESS) {
                            ProgressScreen(
                                uiState = uiState,
                                onRecordPrayer = viewModel::recordPrayerStatus,
                                onSelectChallengeDays = viewModel::updateChallengeGoalDays,
                                onCheckInFajr = viewModel::checkInFajrToday
                            )
                        }

                        composable(AppRoutes.PROFILE) {
                            ProfileScreen(
                                uiState = uiState,
                                openNotificationsInitially = openNotificationsOnProfileTab,
                                onUpdateThemeStyle = viewModel::updateThemeStyle,
                                onUpdateThemeMode = viewModel::updateThemeMode,
                                onUpdateAccentColor = viewModel::updateAccentColor,
                                onUpdateLanguage = viewModel::updateLanguage,
                                onUpdateLocation = viewModel::updateLocation,
                                onUpdateCalcMethod = viewModel::updateCalculationSettings,
                                onUpdateAsrMethod = { viewModel.updateCalculationSettings(asrMethod = it) },
                                onUpdateHighLatMethod = { viewModel.updateCalculationSettings(highLatitudeMethod = it) },
                                onUpdateHijriOffset = { viewModel.updateCalculationSettings(hijriOffset = it) },
                                onUpdateFajrAdjustment = { fajrMin ->
                                    viewModel.updateCalculationSettings(
                                        adjustments = uiState.preferences.adjustments.copy(fajrMin = fajrMin)
                                    )
                                },
                                onUpdateNotifyPref = viewModel::updateNotificationPrefs,
                                onUpdateReduceMotion = viewModel::updateReduceMotion,
                                onUpdatePrivateMode = viewModel::updatePrivateMode,
                                onTogglePreviewUploadedAdhan = {
                                    viewModel.togglePreviewSound(
                                        context,
                                        "settings_uploaded_azan",
                                        AlarmSoundSource.UPLOADED_ADHAN,
                                        90
                                    )
                                },
                                onRestoreUploadedAdhanForAll = viewModel::restoreAllAlarmsToUploadedAdhan,
                                onMarkNotificationsRead = viewModel::markAllNotificationsRead,
                                onClearNotifications = viewModel::clearNotificationHistory,
                                onExportBackupJson = viewModel::exportBackupJson,
                                onRestoreBackupJson = viewModel::restoreBackupJson
                            )
                        }
                    }
                }
            }
        }
    }
}
