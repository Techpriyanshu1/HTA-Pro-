package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.model.BuildFormat
import com.example.model.SourceType
import com.example.ui.screens.BuildResultScreen
import com.example.ui.screens.BuildsHistoryScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LiveRunnerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.screens.WizardContainerScreen
import com.example.ui.theme.HtaProTheme
import com.example.viewmodel.StudioViewModel

private data class TopTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HtaProApp()
        }
    }
}

@Composable
fun HtaProApp(vm: StudioViewModel = viewModel()) {
    val projects by vm.projects.collectAsStateWithLifecycle()
    val builds by vm.builds.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val wizardProject by vm.wizardProject.collectAsStateWithLifecycle()
    val currentStep by vm.currentStep.collectAsStateWithLifecycle()
    val urlProbe by vm.urlProbe.collectAsStateWithLifecycle()
    val isProbingUrl by vm.isProbingUrl.collectAsStateWithLifecycle()
    val serverHealth by vm.serverHealth.collectAsStateWithLifecycle()
    val buildState by vm.buildState.collectAsStateWithLifecycle()
    val banner by vm.statusBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(banner) {
        banner?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearBanner()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "projects"
    val context = LocalContext.current

    val tabs = remember {
        listOf(
            TopTab("projects", "Projects", Icons.Rounded.FolderCopy, Icons.Outlined.FolderCopy),
            TopTab("templates", "Templates", Icons.Rounded.AutoAwesomeMosaic, Icons.Outlined.AutoAwesomeMosaic),
            TopTab("builds", "Builds", Icons.Rounded.Build, Icons.Outlined.Build),
            TopTab("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
        )
    }
    val showTopChrome = currentRoute in tabs.map { it.route }
    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600

    HtaProTheme(darkTheme = settings.darkMode) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showTopChrome && !isWideScreen) {
                    NavigationBar {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo("projects") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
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
                if (showTopChrome && isWideScreen) {
                    NavigationRail {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo("projects") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(navController = navController, startDestination = "projects") {
                        composable("projects") {
                            DashboardScreen(
                                projects = projects,
                                recentBuilds = builds,
                                onStartWizard = { src ->
                                    vm.startNewProject(src)
                                    vm.setStep(if (src == SourceType.HTML_CODE) 2 else 1)
                                    navController.navigate("wizard")
                                },
                                onQuickBuild = {
                                    vm.startNewProject(SourceType.HTML_CODE)
                                    vm.setStep(1)
                                    navController.navigate("wizard")
                                },
                                onOpenTemplates = { navController.navigate("templates") },
                                onOpenBuilds = { navController.navigate("builds") },
                                onEditProject = { proj ->
                                    vm.openProject(proj, 1)
                                    navController.navigate("wizard")
                                },
                                onBuildProject = { proj ->
                                    vm.openProject(proj, 11)
                                    navController.navigate("wizard")
                                },
                                onDuplicateProject = vm::duplicateProject,
                                onRenameProject = vm::renameProject,
                                onDeleteProject = vm::deleteProject,
                                onViewBuildResult = { buildId ->
                                    navController.navigate("build_result/$buildId")
                                }
                            )
                        }

                        composable("templates") {
                            TemplatesScreen(
                                templates = vm.templates,
                                onUseTemplate = { tpl ->
                                    vm.applyTemplate(tpl)
                                    navController.navigate("wizard")
                                }
                            )
                        }

                        composable("builds") {
                            BuildsHistoryScreen(
                                builds = builds,
                                onOpenBuild = { id -> navController.navigate("build_result/$id") },
                                onDeleteBuild = vm::deleteBuild
                            )
                        }

                        composable("settings") {
                            SettingsScreen(
                                settings = settings,
                                serverHealth = serverHealth,
                                onSaveBackendUrl = vm::updateBackendUrl,
                                onCheckServerHealth = vm::checkServerHealth,
                                onSaveDeveloperName = vm::updateDeveloperName,
                                onToggleDarkMode = vm::updateDarkMode,
                                onSaveLimits = vm::updateLimits
                            )
                        }

                        composable("wizard") {
                            WizardContainerScreen(
                                config = wizardProject,
                                currentStep = currentStep,
                                urlProbe = urlProbe,
                                isProbingUrl = isProbingUrl,
                                backendUrl = settings.backendBaseUrl,
                                buildState = buildState,
                                onBackToDashboard = { navController.popBackStack() },
                                onSelectStep = vm::setStep,
                                onUpdateConfig = vm::updateWizard,
                                onSaveProject = { vm.saveCurrentProject(silent = false) },
                                onProbeUrl = vm::probeUrl,
                                onImportZip = vm::importZip,
                                onImportFiles = vm::importMultipleFiles,
                                onLaunchLiveRunner = { navController.navigate("live_runner") },
                                onBuildApk = { vm.startRemoteBuild(BuildFormat.APK) },
                                onBuildAab = { vm.startRemoteBuild(BuildFormat.AAB) },
                                onExportBundle = vm::exportGradleProjectBundle,
                                onOpenSettings = { navController.navigate("settings") },
                                onOpenBuildResult = { id -> navController.navigate("build_result/$id") },
                                onShareBundleFile = { file ->
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/zip"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share Android Project Bundle"))
                                }
                            )
                        }

                        composable("live_runner") {
                            LiveRunnerScreen(
                                config = wizardProject,
                                onClose = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = "build_result/{buildId}",
                            arguments = listOf(navArgument("buildId") { type = NavType.StringType })
                        ) { entry ->
                            val buildId = entry.arguments?.getString("buildId")
                            val record = builds.firstOrNull { it.id == buildId }
                            BuildResultScreen(
                                build = record,
                                onBack = { navController.popBackStack() },
                                onBuildAgain = { projectId ->
                                    val proj = projects.firstOrNull { it.id == projectId }
                                    if (proj != null) {
                                        vm.openProject(proj, 11)
                                        navController.navigate("wizard")
                                    } else {
                                        navController.popBackStack()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
