package dev.pocketdev.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.pocketdev.R
import dev.pocketdev.ui.agent.AgentRoute
import dev.pocketdev.ui.agent.AgentWorkspaceViewModel
import dev.pocketdev.ui.dashboard.DashboardRoute
import dev.pocketdev.ui.dashboard.DashboardViewModel
import dev.pocketdev.ui.editor.EditorRoute
import dev.pocketdev.ui.editor.EditorViewModel
import dev.pocketdev.ui.files.FilesRoute
import dev.pocketdev.ui.files.FilesViewModel
import dev.pocketdev.ui.devserver.DevServerRoute
import dev.pocketdev.ui.git.GitRoute
import dev.pocketdev.ui.packages.PackageRoute
import dev.pocketdev.ui.projects.ProjectsRoute
import dev.pocketdev.ui.projects.ProjectsViewModel
import dev.pocketdev.ui.settings.SettingsRoute
import dev.pocketdev.ui.settings.SettingsViewModel
import dev.pocketdev.ui.terminal.TerminalRoute
import dev.pocketdev.ui.terminal.TerminalViewModel

private enum class Destination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val showInBottomBar: Boolean = true,
) {
    Dashboard("dashboard", R.string.nav_dashboard, Icons.Filled.Home),
    Agent("agent", R.string.nav_chat, Icons.Filled.Build),
    Files("files", R.string.nav_files, Icons.AutoMirrored.Filled.List),
    Editor("editor", R.string.nav_editor, Icons.Filled.Edit),
    Terminal("terminal", R.string.nav_terminal, Icons.Filled.PlayArrow),
    Projects("projects", R.string.nav_projects, Icons.AutoMirrored.Filled.List),
    Settings("settings", R.string.nav_settings, Icons.Filled.Settings),
    Packages("packages", R.string.nav_packages, Icons.Filled.Build, false),
    Git("git", R.string.nav_git, Icons.AutoMirrored.Filled.List, false),
    Servers("servers", R.string.nav_servers, Icons.Filled.Build, false),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PocketDevApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val projectsViewModel: ProjectsViewModel = viewModel()
    val settingsViewModel: SettingsViewModel = viewModel()
    val dashboardViewModel: DashboardViewModel = viewModel()
    val agentWorkspaceViewModel: AgentWorkspaceViewModel = viewModel()
    val filesViewModel: FilesViewModel = viewModel()
    val editorViewModel: EditorViewModel = viewModel()

    val projectsState by projectsViewModel.uiState.collectAsStateWithLifecycle()
    val runtimeState by dashboardViewModel.runtimeState.collectAsStateWithLifecycle()
    val provisioning by dashboardViewModel.provisioning.collectAsStateWithLifecycle()
    val agentState by dashboardViewModel.agentState.collectAsStateWithLifecycle()
    val agentProvisioning by dashboardViewModel.agentProvisioning.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            if (currentRoute != Destination.Agent.route) {
                TopAppBar(
                    title = {
                        Text(
                            text = destinationForRoute(currentRoute)?.labelRes?.let { stringResource(it) }
                                ?: stringResource(R.string.app_name),
                        )
                    },
                )
            }
        },
        bottomBar = {
            NavigationBar {
                Destination.entries.filter { it.showInBottomBar }.forEach { destination ->
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(destination.icon, contentDescription = null) },
                        label = { Text(stringResource(destination.labelRes)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Destination.Agent.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Destination.Dashboard.route) {
                DashboardRoute(
                    projectCount = projectsState.projects.size,
                    runtimeState = runtimeState,
                    provisioning = provisioning,
                    onInstall = dashboardViewModel::installRuntime,
                    agentState = agentState,
                    agentProvisioning = agentProvisioning,
                    onInstallAgent = dashboardViewModel::installAgent,
                    onOpenPackages = { navController.navigate(Destination.Packages.route) },
                    onOpenGit = { navController.navigate(Destination.Git.route) },
                    onOpenServers = { navController.navigate(Destination.Servers.route) },
                )
            }
            composable(Destination.Agent.route) {
                AgentRoute(viewModel = agentWorkspaceViewModel)
            }
            composable(Destination.Files.route) {
                FilesRoute(
                    viewModel = filesViewModel,
                    onOpenInEditor = { entry ->
                        editorViewModel.open(entry.relativePath)
                        navController.navigate(Destination.Editor.route)
                    },
                )
            }
            composable(Destination.Editor.route) {
                EditorRoute(viewModel = editorViewModel)
            }
            composable(Destination.Terminal.route) {
                TerminalRoute(viewModel = viewModel())
            }
            composable(Destination.Projects.route) {
                ProjectsRoute(viewModel = projectsViewModel)
            }
            composable(Destination.Settings.route) {
                SettingsRoute(viewModel = settingsViewModel)
            }
            composable(Destination.Packages.route) {
                PackageRoute(viewModel = viewModel())
            }
            composable(Destination.Git.route) {
                GitRoute(viewModel = viewModel())
            }
            composable(Destination.Servers.route) {
                DevServerRoute(viewModel = viewModel())
            }
        }
    }
}

private fun destinationForRoute(route: String?): Destination? =
    Destination.entries.firstOrNull { it.route == route }