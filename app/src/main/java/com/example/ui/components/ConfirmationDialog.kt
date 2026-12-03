package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.PendingConfirmation
import com.example.ui.theme.AmberGate
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg

@Composable
fun ActionConfirmationDialog(
    pending: PendingConfirmation,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val (title, icon, summaryRows) = when (pending) {
        is PendingConfirmation.CallContact -> Triple(
            "Confirm Phone Call",
            Icons.Default.Call,
            listOf(
                "Contact" to pending.displayName,
                "Number" to pending.phoneNumber,
                "Action" to "Places phone call or opens dialer"
            )
        )
        is PendingConfirmation.SendWhatsApp -> Triple(
            "Confirm WhatsApp Message",
            Icons.Default.Chat,
            listOf(
                "Recipient" to pending.recipientLabel,
                "Target" to pending.phoneNumber.ifBlank { "Choose in WhatsApp" },
                "Channel" to if (pending.useCloudApi) "Meta WhatsApp Cloud API (HTTPS)" else "Official WhatsApp Intent",
                "Message" to pending.message
            )
        )
        is PendingConfirmation.ShareInstagram -> Triple(
            "Confirm Instagram Post / Share",
            Icons.Default.PhotoLibrary,
            listOf(
                "Channel" to if (pending.useGraphApi) "Instagram Graph API (HTTPS)" else "Official Instagram App Composer",
                "Media" to (pending.imageUri?.lastPathSegment ?: pending.publicImageUrl.ifBlank { "No photo selected" }),
                "Caption" to pending.caption.ifBlank { "(No caption)" }
            )
        )
        is PendingConfirmation.UploadAndAnalyzePhoto -> Triple(
            "Confirm Photo Upload to Gemini AI",
            Icons.Default.CameraAlt,
            listOf(
                "Destination" to "Firebase AI Logic (Gemini Vision)",
                "Prompt" to pending.prompt
            )
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonCard,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = AmberGate,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = AmberGate.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AmberGate.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = AmberGate,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "User confirmation gate active. Nothing executes without your approval.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmberGate
                        )
                    }
                }

                val previewUri = when (pending) {
                    is PendingConfirmation.ShareInstagram -> pending.imageUri
                    is PendingConfirmation.UploadAndAnalyzePhoto -> pending.imageUri
                    else -> null
                }
                if (previewUri != null) {
                    AsyncImage(
                        model = previewUri,
                        contentDescription = "Selected photo preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                Surface(
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, HairlineBorder),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        summaryRows.forEach { (label, value) ->
                            Text(
                                text = label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberGate,
                    contentColor = ObsidianBg
                ),
                modifier = Modifier.testTag("confirm_action_button")
            ) {
                Text("Confirm & Execute")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_action_button")
            ) {
                Text("Cancel")
            }
        }
    )
}
