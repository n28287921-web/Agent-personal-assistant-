package com.example.ui.screens

import android.Manifest
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.local.BridgeSettings
import com.example.device.ContactEntry
import com.example.device.LaunchableAppInfo
import com.example.device.PermissionInspector
import com.example.ui.theme.AmberGate
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import java.io.File

@Composable
fun ActionsHubScreen(
    installedApps: List<LaunchableAppInfo>,
    contacts: List<ContactEntry>,
    selectedMediaUri: Uri?,
    settings: BridgeSettings,
    onRefreshApps: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onSearchContacts: (String) -> Unit,
    onRequestCall: (String, String) -> Unit,
    onRequestWhatsApp: (String, String, String, Boolean) -> Unit,
    onRequestInstagram: (Uri?, String, String, Boolean) -> Unit,
    onSelectedMediaChanged: (Uri?) -> Unit,
    onAnalyzePhotoWithGemini: (Uri, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var appQuery by remember { mutableStateOf("") }
    var contactQuery by remember { mutableStateOf("") }
    var contactsGranted by remember {
        mutableStateOf(PermissionInspector.isRuntimeGranted(context, Manifest.permission.READ_CONTACTS))
    }
    var cameraGranted by remember {
        mutableStateOf(PermissionInspector.isRuntimeGranted(context, Manifest.permission.CAMERA))
    }
    var showCameraPreview by remember { mutableStateOf(false) }

    var waPhone by remember { mutableStateOf("") }
    var waMessage by remember { mutableStateOf("") }
    var waUseCloud by remember { mutableStateOf(false) }

    var igCaption by remember { mutableStateOf("") }
    var igPublicUrl by remember { mutableStateOf("") }
    var igUseGraphApi by remember { mutableStateOf(false) }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        contactsGranted = granted
        if (granted) onSearchContacts(contactQuery)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraGranted = granted
        if (granted) showCameraPreview = true
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onSelectedMediaChanged(uri)
    }

    LaunchedEffect(contactsGranted) {
        if (contactsGranted) onSearchContacts(contactQuery)
    }

    val filteredApps = remember(installedApps, appQuery) {
        if (appQuery.isBlank()) installedApps.take(24)
        else installedApps.filter {
            it.label.contains(appQuery, ignoreCase = true) ||
                it.packageName.contains(appQuery, ignoreCase = true)
        }.take(24)
    }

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
            // 1. App Launcher Section
            item {
                SectionCard(title = "App Launcher", subtitle = "PackageManager launchable apps", icon = Icons.Default.Apps) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = appQuery,
                            onValueChange = { appQuery = it },
                            placeholder = { Text("Search apps (WhatsApp, Camera, Chrome...)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("app_search_input")
                        )
                        OutlinedButton(
                            onClick = onRefreshApps,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Refresh")
                        }
                    }

                    if (filteredApps.isEmpty()) {
                        Text(
                            text = "No matching apps found on device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filteredApps, key = { it.packageName }) { app ->
                                Surface(
                                    onClick = { onLaunchApp(app.packageName) },
                                    color = SlateSurface,
                                    border = BorderStroke(1.dp, HairlineBorder),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("launch_app_${app.packageName}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ElectricCyan
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Contacts & Confirmed Phone Call
            item {
                SectionCard(
                    title = "Contacts & Confirmed Calling",
                    subtitle = "Confirmation dialog always shown before dialing",
                    icon = Icons.Default.Contacts
                ) {
                    if (!contactsGranted) {
                        Button(
                            onClick = { contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("grant_contacts_button")
                        ) {
                            Text("Grant Contacts Permission")
                        }
                    } else {
                        OutlinedTextField(
                            value = contactQuery,
                            onValueChange = {
                                contactQuery = it
                                onSearchContacts(it)
                            },
                            placeholder = { Text("Search contact name or number...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("contact_search_input")
                        )
                        if (contacts.isEmpty()) {
                            Text(
                                text = "No contacts matched or device address book is empty.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                contacts.take(6).forEach { contact ->
                                    Surface(
                                        color = SlateSurface,
                                        border = BorderStroke(1.dp, HairlineBorder),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(contact.name, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    contact.phoneNumber,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                OutlinedButton(
                                                    onClick = {
                                                        waPhone = contact.phoneNumber
                                                    },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Text("WA")
                                                }
                                                Button(
                                                    onClick = {
                                                        onRequestCall(contact.name, contact.phoneNumber)
                                                    },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = AmberGate,
                                                        contentColor = ObsidianBg
                                                    ),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("call_contact_${contact.id}")
                                                ) {
                                                    Icon(
                                                        Icons.Default.Call,
                                                        contentDescription = "Call ${contact.name}",
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Call")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Official WhatsApp Integration
            item {
                SectionCard(
                    title = "WhatsApp Official Integration",
                    subtitle = "Official wa.me/Intent or Meta Cloud API v21.0 (Confirmation Required)",
                    icon = Icons.Default.Chat
                ) {
                    OutlinedTextField(
                        value = waPhone,
                        onValueChange = { waPhone = it },
                        label = { Text("Phone number (optional for Intent, E.164 for Cloud API)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("whatsapp_phone_input")
                    )
                    OutlinedTextField(
                        value = waMessage,
                        onValueChange = { waMessage = it },
                        label = { Text("Message body") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("whatsapp_message_input")
                    )

                    val cloudConfigured = settings.whatsappPhoneNumberId.isNotBlank() &&
                        settings.whatsappAccessToken.isNotBlank()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Use Meta WhatsApp Cloud API", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (cloudConfigured) "Credentials configured in Bridge tab"
                                else "Not configured (Official WhatsApp Intent active)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = waUseCloud && cloudConfigured,
                            onCheckedChange = { waUseCloud = it },
                            enabled = cloudConfigured
                        )
                    }

                    Button(
                        onClick = {
                            onRequestWhatsApp(
                                waPhone.ifBlank { "WhatsApp Contact" },
                                waPhone,
                                waMessage.ifBlank { "Namaste from AI Mobile Agent 2.0" },
                                waUseCloud && cloudConfigured
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSignal, contentColor = ObsidianBg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("whatsapp_send_confirm_button")
                    ) {
                        Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Review & Send WhatsApp")
                    }
                }
            }

            // 4. CameraX, Photo Picker & Instagram Integration
            item {
                SectionCard(
                    title = "CameraX, Photo Picker & Instagram",
                    subtitle = "Zero-permission Photo Picker + CameraX + Official Instagram Share / Graph API",
                    icon = Icons.Default.PhotoCamera
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("actions_photo_picker_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Photo Picker")
                        }

                        Button(
                            onClick = {
                                if (cameraGranted) {
                                    showCameraPreview = !showCameraPreview
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("actions_camerax_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (showCameraPreview) "Hide Camera" else "CameraX")
                        }
                    }

                    if (showCameraPreview && cameraGranted) {
                        CameraXCaptureBox(
                            onCaptured = { uri ->
                                onSelectedMediaChanged(uri)
                                showCameraPreview = false
                            }
                        )
                    }

                    if (selectedMediaUri != null) {
                        AsyncImage(
                            model = selectedMediaUri,
                            contentDescription = "Selected or captured media",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        OutlinedButton(
                            onClick = {
                                onAnalyzePhotoWithGemini(
                                    selectedMediaUri,
                                    "Analyze this image and provide a bilingual summary."
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("analyze_captured_photo_button")
                        ) {
                            Text("Review & Analyze with Gemini Vision")
                        }
                    }

                    OutlinedTextField(
                        value = igCaption,
                        onValueChange = { igCaption = it },
                        label = { Text("Instagram Caption") },
                        singleLine = false,
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("instagram_caption_input")
                    )

                    val igConfigured = settings.instagramAccountId.isNotBlank() &&
                        settings.instagramAccessToken.isNotBlank()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Publish via Instagram Graph API", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (igConfigured) "Requires public HTTPS image URL below"
                                else "Not configured (Official Instagram App Share active)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = igUseGraphApi && igConfigured,
                            onCheckedChange = { igUseGraphApi = it },
                            enabled = igConfigured
                        )
                    }

                    if (igUseGraphApi && igConfigured) {
                        OutlinedTextField(
                            value = igPublicUrl,
                            onValueChange = { igPublicUrl = it },
                            label = { Text("Public HTTPS Image URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Button(
                        onClick = {
                            onRequestInstagram(
                                selectedMediaUri,
                                igPublicUrl,
                                igCaption,
                                igUseGraphApi && igConfigured
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGate, contentColor = ObsidianBg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("instagram_share_confirm_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Review & Post to Instagram")
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraXCaptureBox(onCaptured: (Uri) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val imageCapture = remember { ImageCapture.Builder().build() }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        cameraProviderFuture.addListener({
            runCatching {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
            }.onFailure {
                Log.e("CameraXCaptureBox", "Failed to bind CameraX", it)
            }
        }, executor)

        onDispose {
            runCatching {
                cameraProviderFuture.get().unbindAll()
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(14.dp))
        )
        Button(
            onClick = {
                val dir = File(context.cacheDir, "captured").apply { mkdirs() }
                val file = File(dir, "agent_capture_${System.currentTimeMillis()}.jpg")
                val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()
                imageCapture.takePicture(
                    outputOptions,
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file
                            )
                            onCaptured(uri)
                        }

                        override fun onError(exception: ImageCaptureException) {
                            Log.e("CameraXCaptureBox", "Photo capture failed", exception)
                        }
                    }
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("capture_camerax_photo_button")
        ) {
            Text("Snap Photo")
        }
    }
}

@Composable
fun SectionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        color = CarbonCard,
        border = BorderStroke(1.dp, HairlineBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = ElectricCyan,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}
