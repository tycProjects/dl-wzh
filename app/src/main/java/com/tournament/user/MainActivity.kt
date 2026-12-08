package com.tournament.user

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.tournament.user.data.Session
import com.tournament.user.push.Push
import com.tournament.user.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppTheme { Root() } }
    }
}

private const val MS = 200   // fast transitions; back is as quick as forward

@Composable
private fun Root() {
    val nav = rememberNavController()
    val loggedIn by Session.loggedIn.collectAsStateWithLifecycle()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(loggedIn) {
        if (loggedIn) {
            Push.sync()
            if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (nav.currentDestination?.route?.let { it != "splash" && it != "welcome" && it != "login" && it != "register" && it != "forgot" } == true) {
            nav.navigate("welcome") { popUpTo(0) }        // token expired or account banned
        }
    }
    val go: (String) -> Unit = { nav.navigate(it) }
    val back: () -> Unit = { nav.popBackStack() }
    NavHost(nav, "splash",
        enterTransition = { slideInHorizontally(tween(MS)) { it / 5 } + fadeIn(tween(MS)) },
        exitTransition = { fadeOut(tween(MS / 2)) },
        popEnterTransition = { fadeIn(tween(MS)) },
        popExitTransition = { slideOutHorizontally(tween(MS)) { it / 5 } + fadeOut(tween(MS)) }) {
        composable("splash") { SplashScreen { li -> nav.navigate(if (li) "main" else "welcome") { popUpTo("splash") { inclusive = true } } } }
        composable("welcome") { WelcomeScreen({ go("login") }, { go("register") }) }
        composable("login") { LoginScreen(back, { nav.navigate("main") { popUpTo(0) } }, { go("forgot") }, { go("register") }) }
        composable("register") { RegisterScreen(back) { nav.navigate("main") { popUpTo(0) } } }
        composable("forgot") { ForgotScreen(back) }
        composable("main") { MainScreen(go) { nav.navigate("welcome") { popUpTo(0) } } }
        composable("list/{ckey}/{title}", listOf(navArgument("ckey") { type = NavType.StringType }, navArgument("title") { type = NavType.StringType })) {
            TournamentListScreen(it.arguments!!.getString("ckey")!!, it.arguments!!.getString("title")!!, go, back)
        }
        composable("players/{id}", listOf(navArgument("id") { type = NavType.IntType })) { PlayerListScreen(it.arguments!!.getInt("id"), go, back) }
        composable("join/{id}", listOf(navArgument("id") { type = NavType.IntType })) {
            val id = it.arguments!!.getInt("id")
            JoinScreen(id, back) { nav.navigate("players/$id") { popUpTo("join/$id") { inclusive = true } } }
        }
        composable("deposit") { DepositScreen(back) }
        composable("withdraw") { WithdrawScreen(back) }
        composable("notifications") { NotificationsScreen(back) }
    }
}
