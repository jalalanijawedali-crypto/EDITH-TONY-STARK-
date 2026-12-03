package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.local.ConversationEntity
import com.example.data.local.UserProfileEntity
import com.example.ui.PermissionStatusSnapshot
import com.example.ui.components.HolographicOrb
import com.example.ui.components.HudStatusStrip
import com.example.ui.theme.EdithBorderCyan
import com.example.ui.theme.EdithBorderSubtle
import com.example.ui.theme.EdithDarkNavy
import com.example.ui.theme.EdithEmerald
import com.example.ui.theme.EdithErrorCoral
import com.example.ui.theme.EdithHoloCyan
import com.example.ui.theme.EdithPanelElevated
import com.example.ui.theme.EdithPanelSurface
import com.example.ui.theme.EdithTextPrimary
import com.example.ui.theme.EdithTextSecondary
import com.example.ui.theme.EdithTheme
import com.example.ui.theme.EdithVoidBlack
import com.example.ui.theme.EdithWarningAmber
import com.example.voice.AssistantListeningState
import com.example.voice.ContactMatch
import com.example.voice.PendingConfirmation
import com.example.voice.VoiceTelemetry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HudScreen(
    telemetry: VoiceTelemetry,
    profile: UserProfileEntity,
    isOnline: Boolean,
    isFlashlightOn: Boolean,
    permissions: PermissionStatusSnapshot,
    conversations: List<ConversationEntity>,
    pendingConfirmation: PendingConfirmation?,
    lastErrorMessage: String?,
    onToggleMonitoring: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onConfirmPending: () -> Unit,
    onCancelPending: () -> Unit,
    onSelectAlternativeContact: (ContactMatch) -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onToggleFlashlight: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSilentInput by rememberSaveable { mutableStateOf(false) }
    var typedCommand by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(conversations.size) {
        if (conversations.isNotEmpty()) {
            listState.animateScrollToItem(conversations.size - 1)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(EdithVoidBlack, EdithDarkNavy, EdithVoidBlack)
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Top Tactical HUD Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "EDITH",
                            style = MaterialTheme.typography.headlineSmall,
                            color = EdithEmerald
                        )
                        Surface(
                            color = if (isOnline) EdithEmerald.copy(alpha = 0.14f) else EdithWarningAmber.copy(alpha = 0.15f),
                            shape = CircleShape,
                            border = BorderStroke(
                                1.dp,
                                if (isOnline) EdithEmerald.copy(alpha = 0.5f) else EdithWarningAmber.copy(alpha = 0.5f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                    contentDescription = if (isOnline) "Online Gemini mode" else "Offline local mode",
                                    tint = if (isOnline) EdithEmerald else EdithWarningAmber,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (isOnline) "ONLINE • GEMINI" else "OFFLINE CORE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOnline) EdithEmerald else EdithWarningAmber
                                )
                            }
                        }
                    }
                    Text(
                        text = "Ready for ${profile.preferredName} ${profile.preferredAddress} • ${telemetry.wakeWordMode.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = EdithTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onToggleFlashlight,
                        modifier = Modifier.testTag("hud_flashlight_button")
                    ) {
                        Icon(
                            imageVector = if (isFlashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                            contentDescription = "Toggle flashlight",
                            tint = if (isFlashlightOn) EdithEmerald else EdithTextSecondary
                        )
                    }
                    IconButton(
                        onClick = { showSilentInput = !showSilentInput },
                        modifier = Modifier.testTag("toggle_text_command_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Keyboard,
                            contentDescription = "Toggle silent text command bar",
                            tint = if (showSilentInput) EdithHoloCyan else EdithTextSecondary
                        )
                    }
                    val isPaused = telemetry.listeningState == AssistantListeningState.PAUSED
                    Surface(
                        onClick = {
                            if (permissions.hasMic) onToggleMonitoring() else onRequestMicPermission()
                        },
                        shape = CircleShape,
                        color = if (isPaused) EdithPanelSurface else EdithEmerald.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, if (isPaused) EdithTextSecondary.copy(alpha = 0.4f) else EdithEmerald),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("hud_pause_resume_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (!permissions.hasMic) Icons.Default.MicOff else if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = if (isPaused) "Resume wake word monitoring" else "Pause wake word monitoring",
                                tint = if (isPaused) EdithTextPrimary else EdithEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (!permissions.hasMic) "ENABLE MIC" else if (isPaused) "RESUME" else "PAUSE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPaused) EdithTextPrimary else EdithEmerald
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Permission Banner if Microphone is not granted yet
            AnimatedVisibility(visible = !permissions.hasMic) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = EdithPanelElevated),
                    border = BorderStroke(1.dp, EdithWarningAmber.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Microphone required",
                            tint = EdithWarningAmber
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hands-Free Wake Word Requires Mic Access",
                                style = MaterialTheme.typography.titleSmall,
                                color = EdithTextPrimary
                            )
                            Text(
                                text = "EDITH processes wake-word audio locally on your device for \"Hey EDITH\".",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EdithTextSecondary
                            )
                        }
                        Button(
                            onClick = onRequestMicPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = EdithEmerald, contentColor = EdithVoidBlack),
                            modifier = Modifier.testTag("grant_mic_button")
                        ) {
                            Text("Grant")
                        }
                    }
                }
            }

            // Central Holographic Core & Sound Waves (No giant push-to-talk button)
            HolographicOrb(
                telemetry = telemetry,
                onToggleMonitoring = {
                    if (permissions.hasMic) onToggleMonitoring() else onRequestMicPermission()
                }
            )

            Spacer(modifier = Modifier.height(4.dp))

            HudStatusStrip(
                statusDetail = telemetry.statusDetail,
                partialTranscript = telemetry.partialTranscript
            )

            // Local Audio Privacy Indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = "Local audio privacy",
                    tint = EdithEmerald.copy(alpha = 0.7f),
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Local wake-word processing • Say \"Hey EDITH\" anytime",
                    style = MaterialTheme.typography.labelSmall,
                    color = EdithTextSecondary
                )
            }

            // Real Error Surface Banner
            AnimatedVisibility(visible = !lastErrorMessage.isNullOrBlank()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = EdithErrorCoral.copy(alpha = 0.14f)),
                    border = BorderStroke(1.dp, EdithErrorCoral.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Error notice",
                            tint = EdithErrorCoral,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = lastErrorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = EdithTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissError) {
                            Text("Dismiss", color = EdithErrorCoral)
                        }
                    }
                }
            }

            // Sensitive Action Confirmation Panel (Calls, WhatsApp, SMS)
            AnimatedVisibility(visible = pendingConfirmation != null) {
                pendingConfirmation?.let { pending ->
                    PendingConfirmationCard(
                        pending = pending,
                        onConfirm = onConfirmPending,
                        onCancel = onCancelPending,
                        onSelectAlternative = onSelectAlternativeContact
                    )
                }
            }

            // Conversation Feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (conversations.isEmpty()) {
                    item {
                        EmptyHudWelcomeCard(preferredName = profile.preferredName, address = profile.preferredAddress)
                    }
                } else {
                    val userBadge = "${profile.preferredName} ${profile.preferredAddress}".trim().uppercase()
                    items(conversations, key = { it.id }) { msg ->
                        ConversationGlassBubble(message = msg, userLabel = userBadge)
                    }
                }
            }

            // Optional Discreet Keyboard Input (secondary to hands-free voice)
            AnimatedVisibility(visible = showSilentInput) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = typedCommand,
                        onValueChange = { typedCommand = it },
                        placeholder = {
                            Text(
                                "Type command (EN / Urdu / Roman Urdu)...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EdithTextSecondary
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (typedCommand.isNotBlank()) {
                                    onSubmitTextCommand(typedCommand)
                                    typedCommand = ""
                                }
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EdithEmerald,
                            unfocusedBorderColor = EdithBorderCyan,
                            focusedTextColor = EdithTextPrimary,
                            unfocusedTextColor = EdithTextPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("silent_command_input")
                    )
                    IconButton(
                        onClick = {
                            if (typedCommand.isNotBlank()) {
                                onSubmitTextCommand(typedCommand)
                                typedCommand = ""
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .background(EdithEmerald.copy(alpha = 0.16f), CircleShape)
                            .testTag("silent_command_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send command",
                            tint = EdithEmerald
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PendingConfirmationCard(
    pending: PendingConfirmation,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onSelectAlternative: (ContactMatch) -> Unit
) {
    val alternatives = when (pending) {
        is PendingConfirmation.PhoneCall -> pending.alternatives
        is PendingConfirmation.WhatsAppMessage -> pending.alternatives
        is PendingConfirmation.SmsMessage -> pending.alternatives
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = EdithPanelElevated),
        border = BorderStroke(1.2.dp, EdithWarningAmber.copy(alpha = 0.75f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("pending_confirmation_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "CONFIRMATION REQUIRED • SAY \"YES / HAAN\" OR \"NO\"",
                style = MaterialTheme.typography.labelSmall,
                color = EdithWarningAmber
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = pending.summary,
                style = MaterialTheme.typography.bodyLarge,
                color = EdithTextPrimary
            )

            if (alternatives.size > 1) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Matching contacts:",
                    style = MaterialTheme.typography.labelSmall,
                    color = EdithTextSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    alternatives.take(4).forEach { match ->
                        AssistChip(
                            onClick = { onSelectAlternative(match) },
                            label = {
                                Text(
                                    "${match.displayName} (${match.phoneNumber})",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = EdithPanelSurface,
                                labelColor = EdithHoloCyan
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    border = BorderStroke(1.dp, EdithErrorCoral.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("cancel_pending_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = EdithErrorCoral, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel", color = EdithErrorCoral)
                }
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(containerColor = EdithEmerald, contentColor = EdithVoidBlack),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("confirm_pending_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Confirm")
                }
            }
        }
    }
}

@Composable
private fun ConversationGlassBubble(
    message: ConversationEntity,
    userLabel: String
) {
    val isUser = message.role == "USER"
    val timeText = remember(message.timestamp) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(message.timestamp))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isUser) Color(0xCC0D2E29) else EdithPanelSurface,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            border = BorderStroke(
                1.dp,
                if (isUser) EdithBorderSubtle else EdithBorderCyan
            ),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isUser) userLabel else "EDITH",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) EdithEmerald else EdithHoloCyan
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${message.processingMode} • $timeText",
                        style = MaterialTheme.typography.labelSmall,
                        color = EdithTextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = EdithTextPrimary
                )
                if (!message.actionSummary.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "[${message.actionSummary}]",
                        style = MaterialTheme.typography.labelSmall,
                        color = EdithEmerald
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHudWelcomeCard(preferredName: String, address: String) {
    Surface(
        color = EdithPanelSurface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, EdithBorderCyan),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "AT YOUR SERVICE, $preferredName $address",
                style = MaterialTheme.typography.titleSmall,
                color = EdithEmerald
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Try saying \"Hey EDITH\" hands-free in English, Roman Urdu, or Urdu:",
                style = MaterialTheme.typography.bodyMedium,
                color = EdithTextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            val examples = listOf(
                "\"Hey EDITH, WhatsApp kholo aur Ali ko message bhejo ke main ghar aa raha hoon\"",
                "\"Hey EDITH, Ali ko call karo\"",
                "\"Hey EDITH, flashlight on karo\"",
                "\"Hey EDITH, time kya hua hai?\""
            )
            examples.forEach { ex ->
                Text(
                    text = "• $ex",
                    style = MaterialTheme.typography.labelMedium,
                    color = EdithHoloCyan,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF04080F)
@Composable
private fun HudScreenListeningPreview() {
    EdithTheme {
        HudScreen(
            telemetry = VoiceTelemetry(
                listeningState = AssistantListeningState.COMMAND_LISTENING,
                rmsNormalized = 0.65f,
                spectrumBands = listOf(0.2f, 0.45f, 0.7f, 0.9f, 0.6f, 0.35f, 0.8f, 0.5f, 0.3f, 0.65f, 0.85f, 0.4f, 0.25f, 0.55f, 0.75f, 0.35f),
                partialTranscript = "WhatsApp kholo aur Ali ko message bhejo...",
                statusDetail = "Listening to your command, Abid Sir..."
            ),
            profile = UserProfileEntity(),
            isOnline = true,
            isFlashlightOn = false,
            permissions = PermissionStatusSnapshot(hasMic = true),
            conversations = emptyList(),
            pendingConfirmation = null,
            lastErrorMessage = null,
            onToggleMonitoring = {},
            onRequestMicPermission = {},
            onConfirmPending = {},
            onCancelPending = {},
            onSelectAlternativeContact = {},
            onSubmitTextCommand = {},
            onToggleFlashlight = {},
            onDismissError = {}
        )
    }
}

