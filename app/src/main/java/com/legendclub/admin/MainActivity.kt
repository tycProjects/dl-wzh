package com.legendclub.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.legendclub.admin.data.Session
import com.legendclub.admin.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); enableEdgeToEdge(); setContent { AppTheme { Root() } } }
}

private const val MS = 200

@Composable
private fun Root() {
    val nav = rememberNavController()
    val loggedIn by Session.loggedIn.collectAsStateWithLifecycle()
    LaunchedEffect(loggedIn) { if (!loggedIn && nav.currentDestination?.route.let { it != "welcome" && it != "login" }) nav.navigate("welcome") { popUpTo(0) } }   // signed out or session expired
    val go: (String) -> Unit = { nav.navigate(it) }; val back: () -> Unit = { nav.popBackStack() }
    val id = listOf(navArgument("id") { type = NavType.IntType })
    NavHost(nav, "welcome",
        enterTransition = { slideInHorizontally(tween(MS)) { it / 5 } + fadeIn(tween(MS)) }, exitTransition = { fadeOut(tween(MS / 2)) },
        popEnterTransition = { fadeIn(tween(MS)) }, popExitTransition = { slideOutHorizontally(tween(MS)) { it / 5 } + fadeOut(tween(MS)) }) {
        composable("welcome") { WelcomeScreen { nav.navigate("login") } }
        composable("login") { LoginScreen { nav.navigate("main") { popUpTo(0) } } }
        composable("main") { AdminMain(go) { nav.navigate("welcome") { popUpTo(0) } } }
        composable("matches") { MatchesScreen(go, back) }
        composable("tdetail/{id}", id) { TournamentDetailScreen(it.arguments!!.getInt("id"), go, back) }
        composable("tform/{id}", id) { TournamentFormScreen(it.arguments!!.getInt("id"), back) }
        composable("tresults/{id}", id) { ResultsScreen(it.arguments!!.getInt("id"), back) }
        composable("categories") { CategoriesScreen(back) }
        composable("users") { UsersScreen(back) }
        composable("results") { ResultsListScreen(go, back) }
        composable("rule_cats") { RuleCatsScreen(back) }
        composable("money") { MoneyScreen(back) }
        composable("sliders") { SlidersScreen(back) }
        composable("shop") { Page("Shop", back) { ListPane("shop_items") } }
        composable("notify") { NotifyScreen(back) }
        composable("update") { UpdateScreen(back) }
        composable("change_pin") { ChangePinScreen(back) }
        composable("server") { ServerScreen(back) }
        composable("edit") { EditContentScreen(go, back) }
        composable("settings") { SettingsFormScreen("App Settings", listOf("min_deposit" to "Minimum deposit", "min_withdraw" to "Minimum withdraw", "bkash_number" to "bKash number (shown to users)", "nagad_number" to "Nagad number (shown to users)",
            "refer_min" to "Refer: friend's first deposit at least", "refer_bonus" to "Refer: bonus for you"), back) { SmsAndServerCard(go) } }
        composable("edit_texts") { SettingsFormScreen("Texts & popup", listOf("app_name" to "App name", "notice" to "Scrolling notice on Home", "!popup_enabled" to "Show welcome popup", "popup_title" to "Popup title", "popup_message" to "Popup message", "popup_button" to "Popup button text"), back) }
        composable("support_social") { SettingsFormScreen("Support & Social", listOf("support_note" to "Support note (shown on Support page)", "support_telegram" to "Telegram link", "support_whatsapp" to "WhatsApp link",
            "social_youtube" to "YouTube link", "social_tiktok" to "TikTok link", "social_facebook" to "Facebook link", "social_instagram" to "Instagram link",
            "help_add_money" to "Help link: How to add money", "help_join" to "Help link: How to join a match", "help_room" to "Help link: How to get Room ID"), back) }
    }
}
