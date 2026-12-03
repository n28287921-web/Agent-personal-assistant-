package com.example.ui.screens

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.AssistantLanguage
import com.example.data.local.BridgeSettings
import com.example.device.PermissionInspector
import com.example.ui.AiTurnState
import com.example.ui.ChatEntry
import com.example.ui.theme.AmberGate
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.voice.VoiceUiState

@Composable
fun AssistantScreen(
    messages: List<ChatEntry>,
    aiState: AiTurnState,
    voiceState: VoiceUiState,
    settings: BridgeSettings,
    permissionSummary: Pair<Int, Int>,
    onSendCommand: (String) -> Unit,
    onToggleVoiceListening: () -> Unit,
    onStopSpeaking: () -> Unit,
    onLanguageSelected: (AssistantLanguage) -> Unit,
    onAutoSpeakChanged: (Boolean) -> Unit,
    onPhotoSelectedForVision: (Uri, String) -> Unit,
    onOpenPermissionsTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var commandText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleVoiceListening()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val prompt = commandText.trim().ifBlank { "इस फोटो में क्या है? Describe this photo." }
            onPhotoSelectedForVision(uri, prompt)
            commandText = ""
        }
    }

    LaunchedEffect(messages.size, aiState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
        ) {
            // Hero Command Core Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(CarbonCard)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_agent_banner_1796306103765),
                    contentDescription = "AI Mobile Agent neural telemetry backdrop",
                    contentScale = ContentScale.Crop,
                    alpha = 0.38f,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ObsidianBg.copy(alpha = 0.25f),
                                    ObsidianBg.copy(alpha = 0.85f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ARIA VOICE CORE 2.0",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (voiceState.isListening) "Listening (${settings.assistantLanguage.label})..."
                                else if (voiceState.isSpeaking) "Speaking Female Voice..."
                                else "Hindi + English AI Companion",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Voice: ${voiceState.activeVoiceName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Animated Voice Core Orb
                        VoiceCoreOrb(
                            isListening = voiceState.isListening,
                            isSpeaking = voiceState.isSpeaking,
                            rmsLevel = voiceState.rmsLevel,
                            onClick = {
                                if (PermissionInspector.isRuntimeGranted(context, Manifest.permission.RECORD_AUDIO)) {
                                    onToggleVoiceListening()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        )
                    }

                    // Language & TTS controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AssistantLanguage.entries.forEach { lang ->
                            val selected = settings.assistantLanguage == lang
                            FilterChip(
                                selected = selected,
                                onClick = { onLanguageSelected(lang) },
                                label = { Text(lang.label, style = MaterialTheme.typography.labelLarge) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCyan.copy(alpha = 0.18f),
                                    selectedLabelColor = ElectricCyan
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("lang_chip_${lang.name.lowercase()}")
                            )
                        }

                        FilterChip(
                            selected = settings.autoSpeakReplies,
                            onClick = {
                                if (voiceState.isSpeaking) onStopSpeaking()
                                onAutoSpeakChanged(!settings.autoSpeakReplies)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (settings.autoSpeakReplies) {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeOff
                                    },
                                    contentDescription = "Toggle voice reply",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(if (settings.autoSpeakReplies) "TTS On" else "Muted") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tts_toggle_chip")
                        )

                        Surface(
                            color = EmeraldSignal.copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, EmeraldSignal.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onOpenPermissionsTab() }
                                .testTag("permission_badge_chip")
                        ) {
                            Text(
                                text = "Perms ${permissionSummary.first}/${permissionSummary.second}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSignal,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    if (voiceState.partialTranscript.isNotBlank() && voiceState.isListening) {
                        Surface(
                            color = CyanGlow.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "\"${voiceState.partialTranscript}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ElectricCyan,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = voiceState.voiceError != null) {
                        Text(
                            text = voiceState.voiceError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmberGate
                        )
                    }
                }
            }

            // Quick Bilingual Voice Prompts
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val quickPrompts = listOf(
                    "Open WhatsApp",
                    "कैमरा खोलो",
                    "Sync Netlify dashboard",
                    "Aaj ka automation status batao",
                    "Go Home"
                )
                quickPrompts.forEachIndexed { idx, prompt ->
                    AssistChip(
                        onClick = { onSendCommand(prompt) },
                        label = { Text(prompt) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = SlateSurface,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quick_prompt_$idx")
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Conversation Feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { item ->
                    ChatBubble(entry = item)
                }

                if (aiState is AiTurnState.Loading || aiState is AiTurnState.Streaming) {
                    item(key = "ai_streaming_row") {
                        Surface(
                            color = CarbonCard,
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = ElectricCyan,
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = if (aiState is AiTurnState.Streaming) aiState.text else "Aria is thinking with Gemini...",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if (aiState is AiTurnState.Error) {
                    item(key = "ai_error_row") {
                        Surface(
                            color = CoralAlert.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, CoralAlert.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "Gemini AI Error: ${aiState.message}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoralAlert,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }

            // Bottom Command Composer
            Surface(
                color = SlateSurface,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = CarbonCard,
                            contentColor = ElectricCyan
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pick_photo_vision_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "Select photo for Gemini Vision"
                        )
                    }

                    OutlinedTextField(
                        value = commandText,
                        onValueChange = { commandText = it },
                        placeholder = {
                            Text("Ask in Hindi or English...", style = MaterialTheme.typography.bodyMedium)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            if (commandText.isNotBlank()) {
                                onSendCommand(commandText)
                                commandText = ""
                            }
                        }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = HairlineBorder,
                            focusedContainerColor = ObsidianBg,
                            unfocusedContainerColor = ObsidianBg
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("command_input_field")
                    )

                    IconButton(
                        onClick = {
                            if (commandText.isNotBlank()) {
                                onSendCommand(commandText)
                                commandText = ""
                            }
                        },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = ElectricCyan,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("send_command_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send command"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceCoreOrb(
    isListening: Boolean,
    isSpeaking: Boolean,
    rmsLevel: Float,
    onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orbPulse")
    val idlePulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening || isSpeaking) 1.14f else 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening) 450 else 1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbScale"
    )
    val scale = idlePulse + (rmsLevel * 0.16f)

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isListening) CoralAlert else ElectricCyan,
        shadowElevation = 10.dp,
        modifier = Modifier
            .size(62.dp)
            .scale(scale)
            .testTag("voice_orb_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = when {
                    isListening -> Icons.Default.Stop
                    isSpeaking -> Icons.Default.GraphicEq
                    else -> Icons.Default.Mic
                },
                contentDescription = if (isListening) "Stop listening" else "Start Hindi or English voice command",
                tint = ObsidianBg,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun ChatBubble(entry: ChatEntry) {
    val alignment = if (entry.isUser) Alignment.CenterEnd else Alignment.CenterStart
    val containerColor = if (entry.isUser) CyanGlow.copy(alpha = 0.35f) else CarbonCard
    val borderColor = if (entry.isUser) ElectricCyan.copy(alpha = 0.55f) else HairlineBorder

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
        Surface(
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(max = 560.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (entry.isUser) "YOU" else "ARIA • GEMINI AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (entry.isUser) ElectricCyan else EmeraldSignal
                    )
                    if (!entry.badge.isNullOrBlank()) {
                        Surface(
                            color = ElectricCyan.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = entry.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (entry.imageUri != null) {
                    AsyncImage(
                        model = entry.imageUri,
                        contentDescription = "Attached photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                Text(
                    text = entry.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
