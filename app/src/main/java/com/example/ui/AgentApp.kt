package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.ActionConfirmationDialog
import com.example.ui.screens.ActionsHubScreen
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.AutomationScreen
import com.example.ui.screens.NetlifyBridgeScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface

enum class AgentRoute(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    ASSISTANT("assistant", "Aria AI", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    ACTIONS("actions", "Actions", Icons.Filled.Apps, Icons.Outlined.Apps),
    PERMISSIONS("permissions", "Perms", Icons.Filled.Security, Icons.Outlined.Security),
    AUTOMATION("automation", "Auto", Icons.Filled.Bolt, Icons.Outlined.Bolt),
    BRIDGE("bridge", "Netlify", Icons.Filled.CloudSync, Icons.Outlined.CloudSync)
}

@Composable
fun AgentApp(
    viewModel: AgentViewModel = viewModel()
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val permissionSummary by viewModel.permissionGrantedCount.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val selectedMediaUri by viewModel.selectedMediaUri.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val a11ySnapshot by viewModel.accessibilitySnapshot.collectAsStateWithLifecycle()
    val notifConnected by viewModel.notificationServiceConnected.collectAsStateWithLifecycle()
    val fgRunning by viewModel.foregroundBridgeRunning.collectAsStateWithLifecycle()
    val remoteCommands by viewModel.remoteCommands.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val bannerStatus by viewModel.bannerStatus.collectAsStateWithLifecycle()
    val cameraNavSignal by viewModel.navigateToCameraSignal.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerStatus) {
        val msg = bannerStatus
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    LaunchedEffect(cameraNavSignal) {
        if (cameraNavSignal > 0) {
            navController.navigate(AgentRoute.ACTIONS.route) {
                launchSingleTop = true
            }
        }
    }

    val navigateToTab: (AgentRoute) -> Unit = { target ->
        navController.navigate(target.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    pendingConfirmation?.let { pending ->
        ActionConfirmationDialog(
            pending = pending,
            onConfirm = { viewModel.confirmAndExecutePendingAction() },
            onDismiss = { viewModel.dismissConfirmation() }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = SlateSurface) {
                        AgentRoute.entries.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = CarbonCard
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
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
                if (useNavRail) {
                    NavigationRail(containerColor = SlateSurface) {
                        AgentRoute.entries.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = CarbonCard
                                ),
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AgentRoute.ASSISTANT.route,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable(AgentRoute.ASSISTANT.route) {
                        AssistantScreen(
                            messages = messages,
                            aiState = aiState,
                            voiceState = voiceState,
                            settings = settings,
                            permissionSummary = permissionSummary,
                            onSendCommand = { viewModel.submitCommand(it) },
                            onToggleVoiceListening = {
                                if (voiceState.isListening) {
                                    viewModel.voiceManager.stopListening()
                                } else {
                                    viewModel.voiceManager.startListening(settings.assistantLanguage)
                                }
                            },
                            onStopSpeaking = { viewModel.voiceManager.stopSpeaking() },
                            onLanguageSelected = { viewModel.setLanguage(it) },
                            onAutoSpeakChanged = { viewModel.setAutoSpeak(it) },
                            onPhotoSelectedForVision = { uri, prompt ->
                                viewModel.requestPhotoAnalysisConfirmation(uri, prompt)
                            },
                            onOpenPermissionsTab = { navigateToTab(AgentRoute.PERMISSIONS) }
                        )
                    }

                    composable(AgentRoute.ACTIONS.route) {
                        ActionsHubScreen(
                            installedApps = installedApps,
                            contacts = contacts,
                            selectedMediaUri = selectedMediaUri,
                            settings = settings,
                            onRefreshApps = { viewModel.loadInstalledApps() },
                            onLaunchApp = { viewModel.launchApp(it) },
                            onSearchContacts = { viewModel.searchContacts(it) },
                            onRequestCall = { name, phone -> viewModel.requestCallConfirmation(name, phone) },
                            onRequestWhatsApp = { label, phone, msg, useCloud ->
                                viewModel.requestWhatsAppConfirmation(label, phone, msg, useCloud)
                            },
                            onRequestInstagram = { uri, url, caption, useGraph ->
                                viewModel.requestInstagramConfirmation(uri, url, caption, useGraph)
                            },
                            onSelectedMediaChanged = { viewModel.setSelectedMedia(it) },
                            onAnalyzePhotoWithGemini = { uri, prompt ->
                                viewModel.requestPhotoAnalysisConfirmation(uri, prompt)
                            }
                        )
                    }

                    composable(AgentRoute.PERMISSIONS.route) {
                        PermissionsScreen(
                            permissions = permissions,
                            permissionSummary = permissionSummary,
                            onRefreshPermissions = { viewModel.refreshPermissions() }
                        )
                    }

                    composable(AgentRoute.AUTOMATION.route) {
                        AutomationScreen(
                            tasks = tasks,
                            notifications = notifications,
                            accessibilitySnapshot = a11ySnapshot,
                            notificationServiceConnected = notifConnected,
                            foregroundBridgeRunning = fgRunning,
                            onAddTask = { title, trigger, action, interval ->
                                viewModel.addAutomationTask(title, trigger, action, interval)
                            },
                            onToggleTask = { viewModel.toggleTask(it) },
                            onDeleteTask = { viewModel.deleteTask(it) },
                            onPerformAccessibilityAction = { action, label ->
                                viewModel.performAccessibilityAction(action, label)
                            },
                            onToggleForegroundBridge = { viewModel.toggleForegroundBridge(it) },
                            onClearNotifications = { viewModel.clearNotifications() }
                        )
                    }

                    composable(AgentRoute.BRIDGE.route) {
                        NetlifyBridgeScreen(
                            settings = settings,
                            remoteCommands = remoteCommands,
                            logs = logs,
                            onSaveNetlifyConfig = { url, token -> viewModel.saveNetlifyConfig(url, token) },
                            onSaveSocialCredentials = { waId, waTok, igId, igTok ->
                                viewModel.saveSocialCredentials(waId, waTok, igId, igTok)
                            },
                            onSyncNow = { viewModel.syncWithNetlify() },
                            onExecuteRemoteCommand = { viewModel.executeRemoteCommand(it) },
                            onClearLogs = { viewModel.clearLogs() }
                        )
                    }
                }
            }
        }
    }
}
