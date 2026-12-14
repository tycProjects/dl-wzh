package com.aiscreentranslator

import android.Manifest
import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.aiscreentranslator.domain.model.CaptureMode
import com.aiscreentranslator.service.PermissionHelper
import com.aiscreentranslator.service.ScreenTranslatorForegroundService
import com.aiscreentranslator.ui.dashboard.DashboardScreen
import com.aiscreentranslator.ui.history.HistoryScreen
import com.aiscreentranslator.ui.settings.SettingsScreen
import com.aiscreentranslator.ui.theme.AiScreenTranslatorTheme
import com.aiscreentranslator.ui.theme.CyanGlow
import com.aiscreentranslator.ui.theme.DarkGraphite
import com.aiscreentranslator.ui.theme.ElectricBlue
import com.aiscreentranslator.ui.theme.PremiumDarkBackdrop
import com.aiscreentranslator.ui.theme.TextSecondary
import com.aiscreentranslator.ui.translate.TranslationScreen
import com.aiscreentranslator.ui.viewmodel.TranslatorViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: TranslatorViewModel by viewModels()

    private var pendingStartMode: CaptureMode = CaptureMode.INSTANT
    private var hasOverlayPermState by mutableStateOf(false)
    private var hasNotifPermState by mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermState = granted || PermissionHelper.hasNotificationPermission(this)
    }

    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            ScreenTranslatorForegroundService.startWithProjection(
                context = this,
                resultCode = result.resultCode,
                projectionData = data,
                mode = pendingStartMode
            )
            Toast.makeText(
                this,
                "เริ่มระบบแปลหน้าจอแล้ว (${if (pendingStartMode == CaptureMode.LIVE) "Live Mode" else "Instant Mode"})",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(
                this,
                "ผู้ใช้ปฏิเสธสิทธิ์จับภาพหน้าจอ ระบบจะไม่เริ่มการทำงาน",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshPermissions()

        setContent {
            val settings by viewModel.settings.collectAsState()
            AiScreenTranslatorTheme(themeMode = settings.themeMode) {
                MainAppShell(
                    viewModel = viewModel,
                    hasOverlayPermission = hasOverlayPermState,
                    hasNotificationPermission = hasNotifPermState,
                    onRequestOverlayPermission = {
                        startActivity(PermissionHelper.createOverlayPermissionIntent(this))
                    },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onStartCapture = { mode ->
                        startCaptureFlow(mode)
                    },
                    onStopCapture = {
                        ScreenTranslatorForegroundService.stop(this)
                    },
                    onSwitchLiveMode = { mode ->
                        ScreenTranslatorForegroundService.switchMode(this, mode)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
    }

    private fun refreshPermissions() {
        hasOverlayPermState = PermissionHelper.canDrawOverlays(this)
        hasNotifPermState = PermissionHelper.hasNotificationPermission(this)
    }

    private fun startCaptureFlow(mode: CaptureMode) {
        refreshPermissions()
        if (!hasOverlayPermState) {
            Toast.makeText(this, "กรุณาอนุญาตสิทธิ์แสดงหน้าต่างลอยก่อน", Toast.LENGTH_LONG).show()
            startActivity(PermissionHelper.createOverlayPermissionIntent(this))
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermState) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        pendingStartMode = mode
        mediaProjectionLauncher.launch(PermissionHelper.createScreenCaptureIntent(this))
    }
}

private data class NavTab(val label: String, val icon: ImageVector)

@Composable
private fun MainAppShell(
    viewModel: TranslatorViewModel,
    hasOverlayPermission: Boolean,
    hasNotificationPermission: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onStartCapture: (CaptureMode) -> Unit,
    onStopCapture: () -> Unit,
    onSwitchLiveMode: (CaptureMode) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        NavTab("แดชบอร์ด", Icons.Rounded.Dashboard),
        NavTab("แปลข้อความ", Icons.Rounded.Translate),
        NavTab("ประวัติ", Icons.Rounded.History),
        NavTab("ตั้งค่า AI", Icons.Rounded.Settings)
    )

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            NavigationBar(containerColor = DarkGraphite) {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = CyanGlow,
                            selectedTextColor = CyanGlow,
                            indicatorColor = ElectricBlue.copy(alpha = 0.22f),
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        PremiumDarkBackdrop {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    0 -> DashboardScreen(
                        viewModel = viewModel,
                        hasOverlayPermission = hasOverlayPermission,
                        hasNotificationPermission = hasNotificationPermission,
                        onRequestOverlayPermission = onRequestOverlayPermission,
                        onRequestNotificationPermission = onRequestNotificationPermission,
                        onStartCapture = onStartCapture,
                        onStopCapture = onStopCapture,
                        onSwitchLiveMode = onSwitchLiveMode,
                        onOpenTranslateTab = { selectedTab = 1 },
                        onOpenSettingsTab = { selectedTab = 3 }
                    )

                    1 -> TranslationScreen(
                        viewModel = viewModel,
                        onOpenSettingsTab = { selectedTab = 3 }
                    )

                    2 -> HistoryScreen(viewModel = viewModel)

                    3 -> SettingsScreen(viewModel = viewModel)
                }
            }
        }
    }
}
