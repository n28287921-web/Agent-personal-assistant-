package com.example.ui.screens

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
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.AgentActivityLogEntity
import com.example.data.local.BridgeSettings
import com.example.data.remote.RemoteCommandDto
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import java.text.DateFormat
import java.util.Date

@Composable
fun NetlifyBridgeScreen(
    settings: BridgeSettings,
    remoteCommands: List<RemoteCommandDto>,
    logs: List<AgentActivityLogEntity>,
    onSaveNetlifyConfig: (String, String) -> Unit,
    onSaveSocialCredentials: (String, String, String, String) -> Unit,
    onSyncNow: () -> Unit,
    onExecuteRemoteCommand: (RemoteCommandDto) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var netlifyUrl by remember { mutableStateOf(settings.netlifyEndpointUrl) }
    var netlifyToken by remember { mutableStateOf(settings.netlifyBridgeToken) }

    var waPhoneId by remember { mutableStateOf(settings.whatsappPhoneNumberId) }
    var waToken by remember { mutableStateOf(settings.whatsappAccessToken) }
    var igUserId by remember { mutableStateOf(settings.instagramAccountId) }
    var igToken by remember { mutableStateOf(settings.instagramAccessToken) }

    LaunchedEffect(settings.netlifyEndpointUrl, settings.netlifyBridgeToken) {
        if (netlifyUrl.isBlank()) netlifyUrl = settings.netlifyEndpointUrl
        if (netlifyToken.isBlank()) netlifyToken = settings.netlifyBridgeToken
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
            item {
                SectionCard(
                    title = "Netlify HTTPS Web Dashboard Bridge",
                    subtitle = "Status: ${settings.lastSyncStatus}",
                    icon = Icons.Default.CloudSync
                ) {
                    OutlinedTextField(
                        value = netlifyUrl,
                        onValueChange = { netlifyUrl = it },
                        label = { Text("Netlify Function HTTPS URL") },
                        placeholder = { Text("https://your-site.netlify.app/.netlify/functions/agent-bridge") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("netlify_url_input")
                    )

                    OutlinedTextField(
                        value = netlifyToken,
                        onValueChange = { netlifyToken = it },
                        label = { Text("Bridge Bearer Token (optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("netlify_token_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onSaveNetlifyConfig(netlifyUrl, netlifyToken) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("save_netlify_config_button")
                        ) {
                            Text("Save Bridge")
                        }
                        Button(
                            onClick = {
                                onSaveNetlifyConfig(netlifyUrl, netlifyToken)
                                onSyncNow()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("sync_netlify_now_button")
                        ) {
                            Text("Sync HTTPS Now")
                        }
                    }

                    if (remoteCommands.isNotEmpty()) {
                        Text(
                            text = "PENDING REMOTE COMMANDS FROM NETLIFY",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSignal
                        )
                        remoteCommands.forEach { cmd ->
                            Surface(
                                color = SlateSurface,
                                border = BorderStroke(1.dp, EmeraldSignal.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = cmd.commandText,
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = { onExecuteRemoteCommand(cmd) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = EmeraldSignal,
                                            contentColor = ObsidianBg
                                        ),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = "Run command", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Run")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(
                    title = "Official Meta Graph API Credentials (Optional)",
                    subtitle = "Needed only for direct headless Cloud API sends; Android Intents work with zero keys",
                    icon = Icons.Default.Key
                ) {
                    OutlinedTextField(
                        value = waPhoneId,
                        onValueChange = { waPhoneId = it },
                        label = { Text("WhatsApp Phone Number ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = waToken,
                        onValueChange = { waToken = it },
                        label = { Text("WhatsApp Cloud Bearer Token") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = igUserId,
                        onValueChange = { igUserId = it },
                        label = { Text("Instagram Business Account ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = igToken,
                        onValueChange = { igToken = it },
                        label = { Text("Instagram Graph Access Token") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { onSaveSocialCredentials(waPhoneId, waToken, igUserId, igToken) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("save_meta_credentials_button")
                    ) {
                        Text("Save Official API Credentials")
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, tint = ElectricCyan)
                        Text("Activity & Sync Telemetry", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedButton(
                        onClick = onClearLogs,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Clear")
                    }
                }
            }

            items(logs.take(30), key = { it.id }) { log ->
                Surface(
                    color = CarbonCard,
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
                            Text(log.source, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                            Text(
                                DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(log.timestamp)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(log.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            log.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
