package app.tonex.wallet.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.tonex.wallet.R
import app.tonex.wallet.data.AppVm

private class Tab(val route: String, val label: Int, val icon: ImageVector)
private val tabs = listOf(
    Tab("wallet", R.string.nav_wallet, Icons.Rounded.AccountBalanceWallet),
    Tab("swap", R.string.nav_swap, Icons.Rounded.SwapHoriz),
    Tab("activity", R.string.nav_activity, Icons.AutoMirrored.Rounded.ReceiptLong),
    Tab("settings", R.string.nav_settings, Icons.Rounded.Settings),
)

@Composable fun TonexApp(vm: AppVm) {
    val nav = rememberNavController()
    val loaded by vm.loaded.collectAsState(); val s by vm.settings.collectAsState()
    var unlocked by remember { mutableStateOf(false) }
    LaunchedEffect(loaded) { if (loaded && !s.appLock) unlocked = true }

    CompositionLocalProvider(LocalVm provides vm) {
        GlassBackground {
            if (!unlocked) { if (loaded) LockScreen { unlocked = true }; return@GlassBackground }
            val route = nav.currentBackStackEntryAsState().value?.destination?.route
            NavHost(nav, "wallet", Modifier.fillMaxSize().statusBarsPadding(),
                enterTransition = { fadeIn(tween(320)) + slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 8 } + scaleIn(tween(320), 0.96f) },
                exitTransition = { fadeOut(tween(200)) },
                popEnterTransition = { fadeIn(tween(300)) },
                popExitTransition = { fadeOut(tween(200)) + slideOutHorizontally(spring(stiffness = Spring.StiffnessMedium)) { it / 8 } }) {
                composable("wallet") { WalletScreen(vm, nav) }
                composable("swap") { SwapScreen(vm) }
                composable("activity") { ActivityScreen(vm) }
                composable("settings") { SettingsScreen(vm, nav) }
                composable("send") { SendScreen(vm, nav) }
                composable("receive") { ReceiveScreen(vm, nav) }
                composable("nft") { NftScreen(vm, nav) }
                composable("card") { CardScreen(vm, nav) }
                composable("wallets") { WalletsScreen(vm, nav) }
                composable("tonconnect") { TonConnectScreen(vm, nav) }
                composable("security") { SecurityScreen(vm, nav) }
                composable("passcode") { PasscodeSetupScreen(vm, nav) }
                composable("language") { LanguageScreen(vm, nav) }
                composable("theme") { ThemeScreen(vm, nav) }
                composable("account") { AccountScreen(vm, nav) }
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                AnimatedVisibility(route in tabs.map { it.route }, enter = slideInVertically(spring(stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    BottomBar(route, nav)
                }
            }
            AuthGate()
        }
    }
}

/** Floating toolbar: the selected item expands into a labelled pill. */
@Composable private fun BottomBar(route: String?, nav: NavController) {
    Row(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth().glass(RoundedCornerShape(36.dp)).padding(6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        tabs.forEach { t ->
            val sel = route == t.route
            val tint = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            Row(Modifier.animateContentSize(spring(0.7f, Spring.StiffnessMedium)).clip(RoundedCornerShape(28.dp))
                .background(if (sel) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                .pressable { nav.navigate(t.route) { popUpTo(nav.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } }
                .padding(horizontal = if (sel) 18.dp else 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(t.icon, stringResource(t.label), tint = tint)
                if (sel) Text(stringResource(t.label), fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, color = tint, maxLines = 1)
            }
        }
    }
}
