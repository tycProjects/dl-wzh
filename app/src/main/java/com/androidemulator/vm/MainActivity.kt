package com.androidemulator.vm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.androidemulator.vm.data.repository.VmRepository
import com.androidemulator.vm.emulation.EmulationEngine
import com.androidemulator.vm.ui.screens.AddVmScreen
import com.androidemulator.vm.ui.screens.HomeScreen
import com.androidemulator.vm.ui.screens.SettingsScreen
import com.androidemulator.vm.ui.screens.VmDetailScreen
import com.androidemulator.vm.ui.theme.AndroidEmulatorTheme

class MainActivity : ComponentActivity() {

    private lateinit var repository: VmRepository
    private lateinit var engine: EmulationEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        repository = VmRepository().also { it.seedDemo() }
        engine = EmulationEngine(this)

        setContent {
            AndroidEmulatorTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavigation(repository, engine)
                }
            }
        }
    }
}

@Composable
fun AppNavigation(repository: VmRepository, engine: EmulationEngine) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                repository = repository,
                engine = engine,
                onAddVm = { navController.navigate("add") },
                onVmClick = { id -> navController.navigate("detail/$id") },
                onSettings = { navController.navigate("settings") }
            )
        }
        composable("add") {
            AddVmScreen(
                repository = repository,
                engine = engine,
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route = "detail/{vmId}",
            arguments = listOf(navArgument("vmId") { type = NavType.StringType })
        ) { backStackEntry ->
            val vmId = backStackEntry.arguments?.getString("vmId") ?: return@composable
            VmDetailScreen(
                vmId = vmId,
                repository = repository,
                engine = engine,
                onBack = { navController.popBackStack() }
            )
        }
        composable("settings") {
            SettingsScreen(
                engine = engine,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
