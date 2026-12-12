package com.example.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.domain.model.AuthSession
import com.example.ui.screens.CreateRepositoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProjectExplorerScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.GitHubGreenBright
import com.example.ui.theme.NearBlackNav
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.HomeViewModel
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute

@Serializable data object ProjectsRoute

@Serializable data object SettingsRoute

@Serializable data object CreateRepositoryRoute

@Serializable
data class ProjectExplorerRoute(
  val owner: String,
  val repoName: String,
  val defaultBranch: String,
)

@Composable
fun ZipExplorerAuthenticatedShell(
  session: AuthSession,
  totalPendingChanges: Int,
  onChangeGitHubAccount: () -> Unit,
  onSignOut: () -> Unit,
) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination

  val showBottomBar =
    currentDestination?.hasRoute<HomeRoute>() == true ||
      currentDestination?.hasRoute<ProjectsRoute>() == true ||
      currentDestination?.hasRoute<SettingsRoute>() == true

  Scaffold(
    containerColor = CharcoalBg,
    contentWindowInsets = WindowInsets.navigationBars,
    bottomBar = {
      if (showBottomBar) {
        NavigationBar(
          containerColor = NearBlackNav,
          windowInsets = WindowInsets.navigationBars,
        ) {
          val itemColors =
            NavigationBarItemDefaults.colors(
              selectedIconColor = GitHubGreenBright,
              selectedTextColor = TextPrimary,
              indicatorColor = ElevatedCard,
              unselectedIconColor = TextSecondary,
              unselectedTextColor = TextSecondary,
            )

          val homeSelected = currentDestination?.hasRoute<HomeRoute>() == true
          NavigationBarItem(
            selected = homeSelected,
            onClick = {
              navController.navigate(HomeRoute) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
              }
            },
            icon = {
              Icon(
                if (homeSelected) Icons.Filled.Home else Icons.Outlined.Home,
                contentDescription = stringResource(R.string.nav_home),
              )
            },
            label = { Text(stringResource(R.string.nav_home)) },
            colors = itemColors,
            modifier = Modifier.testTag("bottom_nav_home"),
          )

          val projectsSelected = currentDestination?.hasRoute<ProjectsRoute>() == true
          NavigationBarItem(
            selected = projectsSelected,
            onClick = {
              navController.navigate(ProjectsRoute) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
              }
            },
            icon = {
              Icon(
                if (projectsSelected) Icons.Filled.Folder else Icons.Outlined.Folder,
                contentDescription = stringResource(R.string.nav_projects),
              )
            },
            label = { Text(stringResource(R.string.nav_projects)) },
            colors = itemColors,
            modifier = Modifier.testTag("bottom_nav_projects"),
          )

          val settingsSelected = currentDestination?.hasRoute<SettingsRoute>() == true
          NavigationBarItem(
            selected = settingsSelected,
            onClick = {
              navController.navigate(SettingsRoute) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
              }
            },
            icon = {
              Icon(
                if (settingsSelected) Icons.Filled.Settings else Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.nav_settings),
              )
            },
            label = { Text(stringResource(R.string.nav_settings)) },
            colors = itemColors,
            modifier = Modifier.testTag("bottom_nav_settings"),
          )
        }
      }
    },
  ) { innerPadding ->
    NavHost(
      navController = navController,
      startDestination = HomeRoute,
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      composable<HomeRoute> {
        val homeViewModel: HomeViewModel = hiltViewModel()
        val recentProjects by homeViewModel.recentProjects.collectAsStateWithLifecycle()
        val totalCount by homeViewModel.totalProjectCount.collectAsStateWithLifecycle()
        val pendingCount by homeViewModel.pendingChangesCount.collectAsStateWithLifecycle()
        val isRefreshing by homeViewModel.isRefreshing.collectAsStateWithLifecycle()
        val errorMessage by homeViewModel.errorMessage.collectAsStateWithLifecycle()

        HomeScreen(
          user = session.user,
          recentProjects = recentProjects,
          totalProjectCount = totalCount,
          pendingChangesCount = pendingCount,
          isRefreshing = isRefreshing,
          errorMessage = errorMessage,
          onRefresh = homeViewModel::refresh,
          onCreateNewRepository = { navController.navigate(CreateRepositoryRoute) },
          onOpenProject = { repo ->
            navController.navigate(
              ProjectExplorerRoute(
                owner = repo.ownerLogin,
                repoName = repo.name,
                defaultBranch = repo.defaultBranch,
              )
            )
          },
          onViewAllProjects = {
            navController.navigate(ProjectsRoute) {
              popUpTo(navController.graph.findStartDestination().id) { saveState = true }
              launchSingleTop = true
              restoreState = true
            }
          },
        )
      }

      composable<ProjectsRoute> {
        ProjectsScreen(
          onOpenProject = { repo ->
            navController.navigate(
              ProjectExplorerRoute(
                owner = repo.ownerLogin,
                repoName = repo.name,
                defaultBranch = repo.defaultBranch,
              )
            )
          }
        )
      }

      composable<SettingsRoute> {
        SettingsScreen(
          session = session,
          pendingChangesCount = totalPendingChanges,
          onChangeGitHubAccount = onChangeGitHubAccount,
          onSignOut = onSignOut,
        )
      }

      composable<CreateRepositoryRoute> {
        CreateRepositoryScreen(
          onBack = { navController.popBackStack() },
          onRepositoryCreatedOpen = { repo ->
            navController.navigate(
              ProjectExplorerRoute(
                owner = repo.ownerLogin,
                repoName = repo.name,
                defaultBranch = repo.defaultBranch,
              )
            ) {
              popUpTo(HomeRoute)
            }
          },
        )
      }

      composable<ProjectExplorerRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<ProjectExplorerRoute>()
        ProjectExplorerScreen(
          owner = route.owner,
          repoName = route.repoName,
          defaultBranch = route.defaultBranch,
          onBack = { navController.popBackStack() },
        )
      }
    }
  }
}
