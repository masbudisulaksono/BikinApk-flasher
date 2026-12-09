package com.example.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.HardwareLinkStatus
import com.example.model.OperationStatus
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.FlasherDashboardScreen
import com.example.ui.screens.GuideAndSafetyScreen
import com.example.ui.theme.B860HFlasherTheme
import com.example.ui.theme.LocalHardwareStatusColors
import com.example.viewmodel.FlasherViewModel

const val ROUTE_FLASHER = "flasher_dashboard"
const val ROUTE_DIAGNOSTICS = "hardware_diagnostics"
const val ROUTE_GUIDE = "guide_and_safety"

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_ITEMS = listOf(
    NavDestinationItem(
        route = ROUTE_FLASHER,
        label = "UBL & Flash",
        selectedIcon = Icons.Rounded.Build,
        unselectedIcon = Icons.Outlined.Build,
        testTag = "nav_flasher_tab"
    ),
    NavDestinationItem(
        route = ROUTE_DIAGNOSTICS,
        label = "Diagnosa",
        selectedIcon = Icons.Rounded.Memory,
        unselectedIcon = Icons.Outlined.Memory,
        testTag = "nav_diagnostics_tab"
    ),
    NavDestinationItem(
        route = ROUTE_GUIDE,
        label = "Panduan",
        selectedIcon = Icons.Rounded.MenuBook,
        unselectedIcon = Icons.Outlined.MenuBook,
        testTag = "nav_guide_tab"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun B860HFlasherApp(
    viewModel: FlasherViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = state.isDarkTheme ?: true.takeIf { systemDark } ?: true

    B860HFlasherTheme(darkTheme = state.isDarkTheme ?: true) {
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_FLASHER
        val statusColors = LocalHardwareStatusColors.current

        val navigateToTab: (String) -> Unit = { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        val isSuccess = state.operationStatus is OperationStatus.Success
        val indicatorDotColor = when {
            isSuccess -> statusColors.success
            state.linkStatus == HardwareLinkStatus.HARDWARE_FAULT -> statusColors.fault
            state.linkStatus == HardwareLinkStatus.CONNECTED ||
                state.linkStatus == HardwareLinkStatus.TRANSFERRING -> statusColors.connected
            state.linkStatus == HardwareLinkStatus.PERMISSION_REQUIRED -> statusColors.warning
            else -> statusColors.mutedText
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 840.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
                topBar = {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "B860H Flasher",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = indicatorDotColor.copy(alpha = 0.16f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = indicatorDotColor,
                                            modifier = Modifier.size(7.dp)
                                        ) {}
                                        Text(
                                            text = "v5 S905X2",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = indicatorDotColor
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { viewModel.toggleTheme(state.isDarkTheme ?: true) },
                                modifier = Modifier.testTag("toggle_theme_button")
                            ) {
                                val currentlyDark = state.isDarkTheme ?: true
                                Icon(
                                    imageVector = if (currentlyDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = if (currentlyDark) "Ganti ke tema terang" else "Ganti ke tema gelap"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar {
                            NAV_ITEMS.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label) },
                                    modifier = Modifier.testTag(item.testTag)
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
                    if (useNavigationRail) {
                        NavigationRail {
                            NAV_ITEMS.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_FLASHER
                        ) {
                            composable(ROUTE_FLASHER) {
                                FlasherDashboardScreen(
                                    state = state,
                                    onScanUsb = viewModel::scanHardwareBus,
                                    onRequestUsbPermission = viewModel::requestUsbPermission,
                                    onBootloaderFilePicked = viewModel::onBootloaderFilePicked,
                                    onRomFilePicked = viewModel::onRomFilePicked,
                                    onSelectPartition = viewModel::selectPartition,
                                    onRunPing = viewModel::runHardwarePing,
                                    onRunUbl = viewModel::runUnlockBootloader,
                                    onRunFlashRom = viewModel::runFlashRom,
                                    onRunReboot = viewModel::runRebootStb,
                                    onDismissOperation = viewModel::dismissOperationStatus,
                                    onClearLogs = viewModel::clearLogs,
                                    onOpenGuide = { navigateToTab(ROUTE_GUIDE) }
                                )
                            }
                            composable(ROUTE_DIAGNOSTICS) {
                                DiagnosticsScreen(
                                    state = state,
                                    onScanUsb = viewModel::scanHardwareBus,
                                    onRequestPermission = viewModel::requestUsbPermission,
                                    onRunPing = viewModel::runHardwarePing,
                                    onDismissOperation = viewModel::dismissOperationStatus,
                                    onOpenGuide = { navigateToTab(ROUTE_GUIDE) }
                                )
                            }
                            composable(ROUTE_GUIDE) {
                                GuideAndSafetyScreen(
                                    state = state,
                                    onToggleChecklist = viewModel::toggleChecklistItem,
                                    onResetChecklist = viewModel::resetChecklist
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
