package com.example.device

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.data.remote.PermissionSummaryPayload
import com.example.service.AgentAccessibilityService

enum class AgentPermissionType {
    MICROPHONE,
    CAMERA,
    CONTACTS,
    CALL_PHONE,
    POST_NOTIFICATIONS,
    PHOTO_PICKER,
    NOTIFICATION_LISTENER,
    ACCESSIBILITY_SERVICE,
    BATTERY_OPTIMIZATION
}

data class PermissionStatusItem(
    val type: AgentPermissionType,
    val title: String,
    val subtitle: String,
    val isGranted: Boolean,
    val runtimePermission: String? = null,
    val requiresSystemSettings: Boolean = false,
    val onGuidance: String,
    val offGuidance: String
)

object PermissionInspector {

    fun isRuntimeGranted(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
        return enabledPackages.contains(context.packageName)
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expectedComponent = ComponentName(context, AgentAccessibilityService::class.java)
            .flattenToString()
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        val accessibilityEnabled = Settings.Secure.getInt(
            context.contentResolver,
            Settings.Secure.ACCESSIBILITY_ENABLED,
            0
        ) == 1
        return accessibilityEnabled && enabledServices.split(':')
            .any { it.equals(expectedComponent, ignoreCase = true) }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun inspectAll(context: Context): List<PermissionStatusItem> {
        val postNotifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isRuntimeGranted(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

        return listOf(
            PermissionStatusItem(
                type = AgentPermissionType.MICROPHONE,
                title = "Microphone (Hindi + English Voice)",
                subtitle = "Captures spoken commands for SpeechRecognizer",
                isGranted = isRuntimeGranted(context, Manifest.permission.RECORD_AUDIO),
                runtimePermission = Manifest.permission.RECORD_AUDIO,
                onGuidance = "ON: Voice commands active. Tap mic in Assistant tab to speak Hindi or English.",
                offGuidance = "OFF: Tap Enable to grant RECORD_AUDIO, or open App Info > Permissions > Microphone."
            ),
            PermissionStatusItem(
                type = AgentPermissionType.CAMERA,
                title = "Camera (CameraX Vision)",
                subtitle = "Captures live photos for Gemini Vision & sharing",
                isGranted = isRuntimeGranted(context, Manifest.permission.CAMERA),
                runtimePermission = Manifest.permission.CAMERA,
                onGuidance = "ON: CameraX preview & snap-to-analyze are ready.",
                offGuidance = "OFF: Grant Camera permission to capture photos inside the Vision & Media tab."
            ),
            PermissionStatusItem(
                type = AgentPermissionType.PHOTO_PICKER,
                title = "Android Photo Picker",
                subtitle = "Zero-permission media selection (Play compliant)",
                isGranted = true,
                runtimePermission = null,
                onGuidance = "ON: System Photo Picker requires zero broad storage permissions.",
                offGuidance = "Zero-permission system picker is always available."
            ),
            PermissionStatusItem(
                type = AgentPermissionType.CONTACTS,
                title = "Contacts Lookup",
                subtitle = "Finds contact numbers before confirmed calls or WhatsApp",
                isGranted = isRuntimeGranted(context, Manifest.permission.READ_CONTACTS),
                runtimePermission = Manifest.permission.READ_CONTACTS,
                onGuidance = "ON: Voice & search contact resolution is active.",
                offGuidance = "OFF: Grant READ_CONTACTS to resolve spoken contact names automatically."
            ),
            PermissionStatusItem(
                type = AgentPermissionType.CALL_PHONE,
                title = "Phone Calls (Confirmation Required)",
                subtitle = "Places confirmed voice calls via dialer/telephony",
                isGranted = isRuntimeGranted(context, Manifest.permission.CALL_PHONE),
                runtimePermission = Manifest.permission.CALL_PHONE,
                onGuidance = "ON: Calls launch directly after your confirmation tap.",
                offGuidance = "OFF: Falls back to Dialer pad. Grant CALL_PHONE for direct confirmed calls."
            ),
            PermissionStatusItem(
                type = AgentPermissionType.POST_NOTIFICATIONS,
                title = "Agent Status Notifications",
                subtitle = "Displays foreground bridge sync & task completion alerts",
                isGranted = postNotifGranted,
                runtimePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Manifest.permission.POST_NOTIFICATIONS
                } else null,
                requiresSystemSettings = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU,
                onGuidance = "ON: Foreground bridge & task alerts are visible.",
                offGuidance = "OFF: Grant notification permission so background bridge status stays visible."
            ),
            PermissionStatusItem(
                type = AgentPermissionType.NOTIFICATION_LISTENER,
                title = "Notification Access Bridge",
                subtitle = "Reads incoming alerts with explicit user authorization",
                isGranted = isNotificationListenerEnabled(context),
                requiresSystemSettings = true,
                onGuidance = "ON: Incoming notifications stream to your local log & Netlify bridge (to disable, toggle OFF in Notification Access settings).",
                offGuidance = "OFF: Open Settings > Notification Access > Enable 'AI Mobile Agent 2.0' > Allow."
            ),
            PermissionStatusItem(
                type = AgentPermissionType.ACCESSIBILITY_SERVICE,
                title = "Accessibility UI Automation",
                subtitle = "User-approved window context & Back/Home/Recents gestures",
                isGranted = isAccessibilityServiceEnabled(context),
                requiresSystemSettings = true,
                onGuidance = "ON: Permitted UI navigation actions active (turn OFF anytime in Accessibility Settings).",
                offGuidance = "OFF: Open Settings > Accessibility > Installed Apps > 'AI Mobile Agent UI Automation' > Turn ON."
            ),
            PermissionStatusItem(
                type = AgentPermissionType.BATTERY_OPTIMIZATION,
                title = "Background Execution & Battery",
                subtitle = "Respects Android Doze & JobScheduler power limits",
                isGranted = isIgnoringBatteryOptimizations(context),
                requiresSystemSettings = true,
                onGuidance = "Unrestricted: Background sync jobs run reliably (revert anytime in App Battery Usage).",
                offGuidance = "Standard Optimized (Android default): JobScheduler respects Doze. Tap to view Battery settings if needed."
            )
        )
    }

    fun buildPayload(context: Context): PermissionSummaryPayload {
        val postNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isRuntimeGranted(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
        return PermissionSummaryPayload(
            microphone = isRuntimeGranted(context, Manifest.permission.RECORD_AUDIO),
            camera = isRuntimeGranted(context, Manifest.permission.CAMERA),
            contacts = isRuntimeGranted(context, Manifest.permission.READ_CONTACTS),
            callPhone = isRuntimeGranted(context, Manifest.permission.CALL_PHONE),
            postNotifications = postNotif,
            notificationListener = isNotificationListenerEnabled(context),
            accessibilityService = isAccessibilityServiceEnabled(context),
            batteryUnrestricted = isIgnoringBatteryOptimizations(context)
        )
    }

    fun openSystemSettingsFor(context: Context, type: AgentPermissionType) {
        val intent = when (type) {
            AgentPermissionType.NOTIFICATION_LISTENER ->
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            AgentPermissionType.ACCESSIBILITY_SERVICE ->
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            AgentPermissionType.BATTERY_OPTIMIZATION ->
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            AgentPermissionType.POST_NOTIFICATIONS ->
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            else ->
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
