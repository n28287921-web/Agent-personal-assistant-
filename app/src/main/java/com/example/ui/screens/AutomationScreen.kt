package com.example.ui.screens

import android.accessibilityservice.AccessibilityService
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AutomationTaskEntity
import com.example.data.local.CapturedNotificationEntity
import com.example.device.AgentPermissionType
import com.example.device.PermissionInspector
import com.example.service.AccessibilityContextSnapshot
import com.example.ui.theme.AmberGate
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import java.text.DateFormat
import java.util.Date

@Composable
fun AutomationScreen(
    tasks: List<AutomationTaskEntity>,
    notifications: List<CapturedNotificationEntity>,
    accessibilitySnapshot: AccessibilityContextSnapshot,
    notificationServiceConnected: Boolean,
    foregroundBridgeRunning: Boolean,
    onAddTask: (String, String, String, Int) -> Unit,
    onToggleTask: (AutomationTaskEntity) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onPerformAccessibilityAction: (Int, String) -> Unit,
    onToggleForegroundBridge: (Boolean) -> Unit,
    onClearNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var newTaskTitle by remember { mutableStateOf("") }
    var intervalMins by remember { mutableIntStateOf(30) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Accessibility UI Automation Card
            item {
                SectionCard(
                    title = "Accessibility Service (User-Approved)",
                    subtitle = "Permitted global navigation & foreground window awareness",
                    icon = Icons.Default.AccessibilityNew
                ) {
                    val isEnabled = accessibilitySnapshot.serviceConnected ||
                        PermissionInspector.isAccessibilityServiceEnabled(context)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEnabled) "Service Active" else "Service Disabled",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isEnabled) EmeraldSignal else AmberGate
                            )
                            Text(
                                text = "Last active package: ${accessibilitySnapshot.activePackage}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                PermissionInspector.openSystemSettingsFor(
                                    context,
                                    AgentPermissionType.ACCESSIBILITY_SERVICE
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_a11y_settings_button")
                        ) {
                            Text(if (isEnabled) "Settings" else "Enable")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onPerformAccessibilityAction(
                                    AccessibilityService.GLOBAL_ACTION_BACK,
                                    "Back"
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("a11y_back_button")
                        ) { Text("Back") }

                        OutlinedButton(
                            onClick = {
                                onPerformAccessibilityAction(
                                    AccessibilityService.GLOBAL_ACTION_HOME,
                                    "Home"
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("a11y_home_button")
                        ) { Text("Home") }

                        OutlinedButton(
                            onClick = {
                                onPerformAccessibilityAction(
                                    AccessibilityService.GLOBAL_ACTION_RECENTS,
                                    "Recents"
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("a11y_recents_button")
                        ) { Text("Recents") }
                    }
                }
            }

            // 2. Background Task Manager (JobScheduler + dataSync Foreground Service)
            item {
                SectionCard(
                    title = "Background Automation Manager",
                    subtitle = "JobScheduler (Doze-respecting) & Android 14+ dataSync Foreground Bridge",
                    icon = Icons.Default.Schedule
                ) {
                    Surface(
                        color = SlateSurface,
                        border = BorderStroke(1.dp, HairlineBorder),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Live dataSync Foreground Service", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Persistent notification required by Android 10+ for active bridge sessions.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = foregroundBridgeRunning,
                                onCheckedChange = onToggleForegroundBridge,
                                modifier = Modifier.testTag("foreground_bridge_switch")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newTaskTitle,
                            onValueChange = { newTaskTitle = it },
                            label = { Text("New scheduled task title") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("new_task_title_input")
                        )
                        Button(
                            onClick = {
                                if (newTaskTitle.isNotBlank()) {
                                    onAddTask(newTaskTitle, "PERIODIC_SYNC", "SYNC_NETLIFY", intervalMins)
                                    newTaskTitle = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_task_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add automation task")
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Interval:", style = MaterialTheme.typography.labelSmall)
                        listOf(15, 30, 60).forEach { mins ->
                            OutlinedButton(
                                onClick = { intervalMins = mins },
                                border = BorderStroke(
                                    1.dp,
                                    if (intervalMins == mins) ElectricCyan else HairlineBorder
                                ),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    "${mins}m",
                                    color = if (intervalMins == mins) ElectricCyan else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            items(tasks, key = { it.id }) { task ->
                Surface(
                    color = CarbonCard,
                    border = BorderStroke(1.dp, HairlineBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(task.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${task.triggerType} • Every ${task.intervalMinutes}m • ${task.lastStatus}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(
                                checked = task.isEnabled,
                                onCheckedChange = { onToggleTask(task) }
                            )
                            IconButton(
                                onClick = { onDeleteTask(task.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete task",
                                    tint = CoralAlert
                                )
                            }
                        }
                    }
                }
            }

            // 3. Notification Access Feed
            item {
                SectionCard(
                    title = "Notification Listener Feed",
                    subtitle = if (notificationServiceConnected || PermissionInspector.isNotificationListenerEnabled(context)) {
                        "Connected • Streaming authorized alerts"
                    } else {
                        "Authorization required in Settings"
                    },
                    icon = Icons.Default.NotificationsActive
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                PermissionInspector.openSystemSettingsFor(
                                    context,
                                    AgentPermissionType.NOTIFICATION_LISTENER
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("open_notif_listener_settings_button")
                        ) {
                            Text("Notification Access")
                        }
                        OutlinedButton(
                            onClick = onClearNotifications,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_notifications_button")
                        ) {
                            Text("Clear Feed")
                        }
                    }

                    if (notifications.isEmpty()) {
                        Text(
                            text = "No captured notifications yet. Once Notification Access is ON, incoming alerts appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(notifications.take(15), key = { it.id }) { notif ->
                Surface(
                    color = SlateSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = notif.appLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                            Text(
                                text = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(notif.timestamp)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(notif.title, style = MaterialTheme.typography.titleMedium)
                        if (notif.text.isNotBlank()) {
                            Text(
                                notif.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
