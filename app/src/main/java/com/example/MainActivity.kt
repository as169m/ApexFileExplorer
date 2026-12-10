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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.storage.FileCategory
import com.example.core.storage.FileNode
import com.example.core.storage.FileProviderType
import com.example.core.storage.FormatUtils
import com.example.ui.components.ApexWallpaperBackdrop
import com.example.ui.screens.ArchiveExplorerScreen
import com.example.ui.screens.BatchRenameScreen
import com.example.ui.screens.CodeEditorScreen
import com.example.ui.screens.CompareSyncScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeveloperToolsScreen
import com.example.ui.screens.ExplorerScreen
import com.example.ui.screens.HexViewerScreen
import com.example.ui.screens.ImageViewerScreen
import com.example.ui.screens.MediaPlayerScreen
import com.example.ui.screens.NetworkWirelessScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PdfViewerScreen
import com.example.ui.screens.RecycleBinScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SecureVaultScreen
import com.example.ui.screens.SettingsStudioScreen
import com.example.ui.screens.SmartOrgBackupHistoryScreen
import com.example.ui.screens.StorageScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.screens.WorkspacesAndApkScreen
import com.example.ui.theme.ApexFileExplorerTheme
import com.example.ui.viewmodel.ApexViewModel

data class TopNavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topLevelDestinations = listOf(
    TopNavDestination("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    TopNavDestination("explorer", "Explorer", Icons.Filled.Folder, Icons.Outlined.Folder),
    TopNavDestination("search", "Search", Icons.Filled.Search, Icons.Outlined.Search),
    TopNavDestination("storage", "Storage", Icons.Filled.PieChart, Icons.Outlined.PieChart),
    TopNavDestination("tools", "Tools", Icons.Filled.Build, Icons.Outlined.Build)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: ApexViewModel = viewModel()
            ApexRootApp(viewModel = viewModel)
        }
    }
}

@Composable
fun ApexRootApp(viewModel: ApexViewModel) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()

    LaunchedEffect(statusBanner) {
        val msg = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.dismissMessage()
    }

    ApexFileExplorerTheme(themeId = prefs.activeThemeId) {
        Box(modifier = Modifier.fillMaxSize()) {
            ApexWallpaperBackdrop(style = prefs.wallpaperStyle, opacity = prefs.wallpaperOpacity)

            if (!prefs.onboardingCompleted) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    Box(Modifier.fillMaxSize().padding(innerPadding)) {
                        OnboardingScreen(viewModel = viewModel, onFinish = { viewModel.completeOnboarding() })
                    }
                }
            } else {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route ?: "home"
                val showTopNav = currentRoute in topLevelDestinations.map { it.route }

                fun navigateTop(route: String) {
                    navController.navigate(route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                fun openNodeFromSearch(node: FileNode) {
                    if (node.isDirectory) {
                        viewModel.openPathInActiveTab(node.path, node.providerType)
                        navigateTop("explorer")
                    } else {
                        viewModel.recordFileAccess(node)
                        viewModel.setActiveViewerFile(node.path)
                        when {
                            node.extension == "zip" -> {
                                viewModel.openArchive(node.path)
                                navController.navigate("archive_explorer")
                            }
                            node.extension == "pdf" -> navController.navigate("pdf_viewer")
                            node.category == FileCategory.IMAGES -> navController.navigate("image_viewer")
                            node.category == FileCategory.AUDIO || node.category == FileCategory.VIDEOS -> navController.navigate("media_player")
                            FormatUtils.isTextEditable(node.extension) -> navController.navigate("code_editor")
                            else -> navController.navigate("hex_viewer")
                        }
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 680.dp && showTopNav

                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (showTopNav && !useRail) {
                                NavigationBar {
                                    topLevelDestinations.forEach { dest ->
                                        val selected = currentRoute == dest.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateTop(dest.route) },
                                            icon = {
                                                Icon(
                                                    if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.label
                                                )
                                            },
                                            label = { Text(dest.label) },
                                            modifier = Modifier.testTag("nav_${dest.route}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            if (useRail) {
                                NavigationRail {
                                    topLevelDestinations.forEach { dest ->
                                        val selected = currentRoute == dest.route
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { navigateTop(dest.route) },
                                            icon = {
                                                Icon(
                                                    if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.label
                                                )
                                            },
                                            label = { Text(dest.label) }
                                        )
                                    }
                                }
                            }

                            NavHost(
                                navController = navController,
                                startDestination = "home",
                                modifier = Modifier.weight(1f).fillMaxSize()
                            ) {
                                composable("home") {
                                    DashboardScreen(
                                        viewModel = viewModel,
                                        onOpenExplorerPath = { path, providerType ->
                                            viewModel.openPathInActiveTab(path, providerType)
                                            navigateTop("explorer")
                                        },
                                        onOpenCategorySearch = { cat ->
                                            viewModel.runSearch("", cat)
                                            navigateTop("search")
                                        },
                                        onOpenRoute = { route ->
                                            if (route in topLevelDestinations.map { it.route }) navigateTop(route)
                                            else navController.navigate(route)
                                        }
                                    )
                                }
                                composable("explorer") {
                                    ExplorerScreen(
                                        viewModel = viewModel,
                                        onOpenRoute = { route -> navController.navigate(route) }
                                    )
                                }
                                composable("search") {
                                    SearchScreen(
                                        viewModel = viewModel,
                                        onOpenFile = { node -> openNodeFromSearch(node) }
                                    )
                                }
                                composable("storage") {
                                    StorageScreen(
                                        viewModel = viewModel,
                                        onOpenFolder = { path ->
                                            viewModel.openPathInActiveTab(path, FileProviderType.LOCAL)
                                            navigateTop("explorer")
                                        },
                                        onOpenRoute = { route -> navController.navigate(route) }
                                    )
                                }
                                composable("tools") {
                                    ToolsHubScreen(
                                        viewModel = viewModel,
                                        onOpenRoute = { route -> navController.navigate(route) }
                                    )
                                }
                                composable("recycle_bin") {
                                    RecycleBinScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                                }
                                composable("code_editor") {
                                    CodeEditorScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                                }
                                composable("hex_viewer") {
                                    HexViewerScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                                }
                                composable("image_viewer") {
                                    ImageViewerScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                                }
                                composable("pdf_viewer") {
                                    PdfViewerScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                                }
                                composable("media_player") {
                                    MediaPlayerScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                                }
                                composable("archive_explorer") {
                                    ArchiveExplorerScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                                }
                                composable("dev_tools") {
                                    DeveloperToolsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                                }
                                composable("batch_rename") {
                                    BatchRenameScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                                }
                                composable("compare_sync") {
                                    CompareSyncScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                                }
                                composable("terminal") {
                                    TerminalScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                                }
                                composable("vault") {
                                    SecureVaultScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                                }
                                composable("network") {
                                    NetworkWirelessScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                                }
                                composable("workspaces_apk") {
                                    WorkspacesAndApkScreen(
                                        viewModel = viewModel,
                                        onOpenFolder = { path ->
                                            viewModel.openPathInActiveTab(path, FileProviderType.LOCAL)
                                            navigateTop("explorer")
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("org_backup") {
                                    SmartOrgBackupHistoryScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                                }
                                composable("settings_studio") {
                                    SettingsStudioScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
