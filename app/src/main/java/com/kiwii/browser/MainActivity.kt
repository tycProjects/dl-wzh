package com.kiwii.browser

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kiwii.browser.ui.KiWiiViewModel
import com.kiwii.browser.ui.screens.*
import com.kiwii.browser.ui.theme.KiWiiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialUrl = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString

        setContent {
            val vm: KiWiiViewModel = viewModel()
            val customization by vm.customization.collectAsState()

            if (!initialUrl.isNullOrBlank()) {
                vm.navigateToInput(initialUrl)
            }

            KiWiiTheme(config = customization) {
                val navController = rememberNavController()
                NavHost(navController = navController, startDestination = "browser") {
                    composable("browser") {
                        BrowserScreen(
                            viewModel = vm,
                            onOpenCustomize = { navController.navigate("customize") },
                            onOpenExtensions = { navController.navigate("extensions") },
                            onOpenSearchEngines = { navController.navigate("search_engines") },
                            onOpenAccounts = { navController.navigate("accounts") },
                            onOpenLibrary = { navController.navigate("library") }
                        )
                    }
                    composable("customize") {
                        CustomizationStudioScreen(viewModel = vm, onBack = { navController.popBackStack() })
                    }
                    composable("extensions") {
                        ExtensionsScreen(viewModel = vm, onBack = { navController.popBackStack() })
                    }
                    composable("search_engines") {
                        SearchEnginesScreen(viewModel = vm, onBack = { navController.popBackStack() })
                    }
                    composable("accounts") {
                        AccountScreen(viewModel = vm, onBack = { navController.popBackStack() })
                    }
                    composable("library") {
                        LibraryScreen(
                            viewModel = vm,
                            onOpenUrl = { url ->
                                vm.navigateToInput(url)
                                navController.popBackStack()
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
