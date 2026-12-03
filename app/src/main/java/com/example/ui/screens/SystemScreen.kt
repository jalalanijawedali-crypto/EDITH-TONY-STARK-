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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Launch
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.actions.InstalledAppInfo
import com.example.ui.PermissionStatusSnapshot
import com.example.ui.theme.EdithBorderCyan
import com.example.ui.theme.EdithBorderSubtle
import com.example.ui.theme.EdithDarkNavy
import com.example.ui.theme.EdithEmerald
import com.example.ui.theme.EdithHoloCyan
import com.example.ui.theme.EdithPanelElevated
import com.example.ui.theme.EdithPanelSurface
import com.example.ui.theme.EdithTextPrimary
import com.example.ui.theme.EdithTextSecondary
import com.example.ui.theme.EdithVoidBlack
import com.example.ui.theme.EdithWarningAmber
import com.example.voice.AssistantListeningState
import com.example.voice.VoiceTelemetry

@Composable
fun SystemScreen(
    permissions: PermissionStatusSnapshot,
    telemetry: VoiceTelemetry,
    isFlashlightOn: Boolean,
    installedApps: List<InstalledAppInfo>,
    onRequestPermission: (String) -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onToggleFlashlight: () -> Unit,
    onStartWakeEnrollment: () -> Unit,
    onClearWakeEnrollment: () -> Unit,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    var appFilter by rememberSaveable { mutableStateOf("") }
    val filteredApps = remember(installedApps, appFilter) {
        if (appFilter.isBlank()) installedApps
        else installedApps.filter { it.label.contains(appFilter, ignoreCase = true) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(EdithVoidBlack, EdithDarkNavy, EdithVoidBlack))),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = "SYSTEM & PERMISSIONS",
                    style = MaterialTheme.typography.headlineSmall,
                    color = EdithEmerald
                )
                Text(
                    text = "Android 13 Infinix Smart 7 HD Hardware & Permission Matrix",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EdithTextSecondary
                )
            }

            // Permissions Checklist
            item {
                PermissionTile(
                    title = "Microphone (Hands-Free Wake Word)",
                    subtitle = "Required for local \"Hey EDITH\" detection",
                    granted = permissions.hasMic,
                    actionLabel = "Grant",
                    onAction = { onRequestPermission(android.Manifest.permission.RECORD_AUDIO) }
                )
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                item {
                    PermissionTile(
                        title = "Notifications (Android 13 Sentinel)",
                        subtitle = "Shows active background microphone indicator & reminders",
                        granted = permissions.hasNotifications,
                        actionLabel = "Grant",
                        onAction = { onRequestPermission(android.Manifest.permission.POST_NOTIFICATIONS) }
                    )
                }
            }
            item {
                PermissionTile(
                    title = "Contacts Lookup",
                    subtitle = "Resolves names like \"Ali\" for calls, SMS & WhatsApp",
                    granted = permissions.hasContacts,
                    actionLabel = "Grant",
                    onAction = { onRequestPermission(android.Manifest.permission.READ_CONTACTS) }
                )
            }
            item {
                PermissionTile(
                    title = "Direct Phone Calls",
                    subtitle = "Places calls after your spoken or tapped confirmation",
                    granted = permissions.hasCallPhone,
                    actionLabel = "Grant",
                    onAction = { onRequestPermission(android.Manifest.permission.CALL_PHONE) }
                )
            }
            item {
                PermissionTile(
                    title = "SMS Messaging",
                    subtitle = "Sends verified SMS after reading back and confirming",
                    granted = permissions.hasSendSms,
                    actionLabel = "Grant",
                    onAction = { onRequestPermission(android.Manifest.permission.SEND_SMS) }
                )
            }
            item {
                PermissionTile(
                    title = "Notification Reader Access",
                    subtitle = "Explicit opt-in so EDITH can read unread notifications aloud",
                    granted = permissions.hasNotificationListener,
                    actionLabel = "Settings",
                    onAction = onOpenNotificationListenerSettings
                )
            }

            // Infinix Smart 7 HD Battery Survival Card
            item {
                Surface(
                    color = EdithPanelElevated,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(
                        1.dp,
                        if (permissions.isIgnoringBatteryOptimizations) EdithEmerald.copy(alpha = 0.5f) else EdithWarningAmber.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.BatteryChargingFull,
                            contentDescription = "Battery optimization status",
                            tint = if (permissions.isIgnoringBatteryOptimizations) EdithEmerald else EdithWarningAmber
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (permissions.isIgnoringBatteryOptimizations) {
                                    "Unrestricted Background Battery Active"
                                } else {
                                    "Infinix Smart 7 HD Battery Optimization"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = EdithTextPrimary
                            )
                            Text(
                                text = "Allow Unrestricted battery usage in Android Settings so \"Hey EDITH\" stays active in the background.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EdithTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onOpenBatterySettings,
                            border = BorderStroke(1.dp, EdithHoloCyan),
                            modifier = Modifier.testTag("open_battery_settings_button")
                        ) {
                            Text("Configure", color = EdithHoloCyan)
                        }
                    }
                }
            }

            // Offline Acoustic Wake-Word Enrollment + Flashlight Test
            item {
                Surface(
                    color = EdithPanelSurface,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, EdithBorderCyan),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = EdithHoloCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Offline Acoustic Wake Model (MFCC-DTW)",
                                style = MaterialTheme.typography.titleSmall,
                                color = EdithTextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (telemetry.listeningState == AssistantListeningState.ENROLLING_WAKE_WORD) {
                                telemetry.statusDetail
                            } else {
                                "Enrolled voice templates: ${telemetry.enrolledTemplatesCount}/3. Enroll 3 samples of \"Hey EDITH\" for ultra-low-battery acoustic wake detection."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = EdithTextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onStartWakeEnrollment,
                                enabled = permissions.hasMic,
                                colors = ButtonDefaults.buttonColors(containerColor = EdithEmerald, contentColor = EdithVoidBlack),
                                modifier = Modifier.testTag("enroll_wake_word_button")
                            ) {
                                Text("Train \"Hey EDITH\"")
                            }
                            if (telemetry.enrolledTemplatesCount > 0) {
                                OutlinedButton(onClick = onClearWakeEnrollment) {
                                    Text("Reset", color = EdithTextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    color = EdithPanelSurface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, EdithBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isFlashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                            contentDescription = "Flashlight hardware",
                            tint = if (isFlashlightOn) EdithEmerald else EdithTextSecondary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hardware Flashlight", style = MaterialTheme.typography.titleSmall, color = EdithTextPrimary)
                            Text(
                                text = if (isFlashlightOn) "Torch is ON" else "Torch is OFF",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EdithTextSecondary
                            )
                        }
                        Button(
                            onClick = onToggleFlashlight,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isFlashlightOn) EdithEmerald else EdithPanelElevated,
                                contentColor = if (isFlashlightOn) EdithVoidBlack else EdithTextPrimary
                            ),
                            modifier = Modifier.testTag("system_flashlight_button")
                        ) {
                            Text(if (isFlashlightOn) "Turn Off" else "Turn On")
                        }
                    }
                }
            }

            // Installed Launchable Apps Index
            item {
                Text(
                    text = "DISCOVERED LAUNCHABLE APPS (${filteredApps.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = EdithEmerald,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = appFilter,
                    onValueChange = { appFilter = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = EdithHoloCyan) },
                    placeholder = { Text("Filter installed apps...", color = EdithTextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EdithEmerald,
                        unfocusedBorderColor = EdithBorderCyan,
                        focusedTextColor = EdithTextPrimary,
                        unfocusedTextColor = EdithTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            items(filteredApps, key = { it.packageName }) { app ->
                Surface(
                    onClick = { onLaunchApp(app) },
                    color = EdithPanelSurface,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, EdithBorderCyan.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.bodyLarge, color = EdithTextPrimary)
                            Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = EdithTextSecondary)
                        }
                        Icon(
                            imageVector = Icons.Default.Launch,
                            contentDescription = "Launch ${app.label}",
                            tint = EdithEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionTile(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        color = EdithPanelSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, if (granted) EdithBorderSubtle else EdithWarningAmber.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = if (granted) "Granted" else "Not granted",
                tint = if (granted) EdithEmerald else EdithWarningAmber
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = EdithTextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = EdithTextSecondary)
            }
            if (!granted) {
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(containerColor = EdithEmerald, contentColor = EdithVoidBlack),
                    modifier = Modifier.height(40.dp)
                ) {
                    Text(actionLabel)
                }
            } else {
                Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = EdithEmerald)
            }
        }
    }
}
