package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.UserProfileEntity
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
import com.example.ui.theme.EdithVoidBlack
import com.example.voice.WakeWordMode
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    profile: UserProfileEntity,
    selectedVoiceLabel: String,
    isServiceRunning: Boolean,
    onUpdateProfile: (
        wakeMode: WakeWordMode,
        followUpSec: Int,
        voiceEnabled: Boolean,
        earconEnabled: Boolean,
        lowRamMode: Boolean
    ) -> Unit,
    onTestFemaleVoice: () -> Unit,
    onStopService: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeWakeMode = WakeWordMode.fromStorage(profile.wakeWordMode)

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "EDITH CORE CONFIG",
                    style = MaterialTheme.typography.headlineSmall,
                    color = EdithEmerald
                )
            }

            // EDITH Identity Crest + Privacy Commitment
            item {
                Surface(
                    color = EdithPanelElevated,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, EdithBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_edith_emblem_1796195954183),
                            contentDescription = "EDITH Tactical Crest",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = EdithEmerald, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Local Audio Privacy", style = MaterialTheme.typography.titleSmall, color = EdithEmerald)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Wake-word detection runs locally on-device. Audio is never secretly recorded or uploaded. Online Gemini AI receives only recognized command text when connected.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EdithTextSecondary
                            )
                        }
                    }
                }
            }

            // Wake Word Engine Selector
            item {
                Surface(
                    color = EdithPanelSurface,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, EdithBorderCyan),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "WAKE-WORD ENGINE (\"HEY EDITH\")",
                            style = MaterialTheme.typography.labelMedium,
                            color = EdithHoloCyan
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        WakeWordMode.entries.forEach { mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = activeWakeMode == mode,
                                    onClick = {
                                        onUpdateProfile(
                                            mode,
                                            profile.followUpTimeoutSec,
                                            profile.voiceResponseEnabled,
                                            profile.earconEnabled,
                                            profile.lowRamMode
                                        )
                                    },
                                    colors = RadioButtonDefaults.colors(selectedColor = EdithEmerald)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(mode.label, style = MaterialTheme.typography.titleSmall, color = EdithTextPrimary)
                                    Text(mode.description, style = MaterialTheme.typography.bodyMedium, color = EdithTextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // Natural Female Voice & Follow-up Window
            item {
                Surface(
                    color = EdithPanelSurface,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, EdithBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = EdithEmerald)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Natural Female Voice Output", style = MaterialTheme.typography.titleSmall, color = EdithTextPrimary)
                                Text(selectedVoiceLabel, style = MaterialTheme.typography.labelSmall, color = EdithHoloCyan)
                            }
                            Switch(
                                checked = profile.voiceResponseEnabled,
                                onCheckedChange = { enabled ->
                                    onUpdateProfile(
                                        activeWakeMode,
                                        profile.followUpTimeoutSec,
                                        enabled,
                                        profile.earconEnabled,
                                        profile.lowRamMode
                                    )
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = EdithVoidBlack, checkedTrackColor = EdithEmerald)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onTestFemaleVoice,
                            border = BorderStroke(1.dp, EdithEmerald),
                            modifier = Modifier.testTag("test_female_voice_button")
                        ) {
                            Text("Test EDITH Voice", color = EdithEmerald)
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Hands-Free Follow-Up Window: ${profile.followUpTimeoutSec}s",
                            style = MaterialTheme.typography.titleSmall,
                            color = EdithTextPrimary
                        )
                        Slider(
                            value = profile.followUpTimeoutSec.toFloat(),
                            onValueChange = { value ->
                                onUpdateProfile(
                                    activeWakeMode,
                                    value.roundToInt(),
                                    profile.voiceResponseEnabled,
                                    profile.earconEnabled,
                                    profile.lowRamMode
                                )
                            },
                            valueRange = 5f..20f,
                            colors = SliderDefaults.colors(thumbColor = EdithEmerald, activeTrackColor = EdithEmerald)
                        )

                        SettingToggleRow(
                            title = "Wake Earcon Chime",
                            subtitle = "Subtle audio cue when \"Hey EDITH\" triggers",
                            checked = profile.earconEnabled,
                            onCheckedChange = { earcon ->
                                onUpdateProfile(
                                    activeWakeMode,
                                    profile.followUpTimeoutSec,
                                    profile.voiceResponseEnabled,
                                    earcon,
                                    profile.lowRamMode
                                )
                            }
                        )

                        SettingToggleRow(
                            title = "Infinix Smart 7 HD Low-RAM Mode",
                            subtitle = "Caps visual animation overhead & keeps context lightweight",
                            checked = profile.lowRamMode,
                            onCheckedChange = { lowRam ->
                                onUpdateProfile(
                                    activeWakeMode,
                                    profile.followUpTimeoutSec,
                                    profile.voiceResponseEnabled,
                                    profile.earconEnabled,
                                    lowRam
                                )
                            }
                        )
                    }
                }
            }

            // Service & Data Controls
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isServiceRunning) {
                        Button(
                            onClick = onStopService,
                            colors = ButtonDefaults.buttonColors(containerColor = EdithErrorCoral.copy(alpha = 0.2f), contentColor = EdithErrorCoral),
                            border = BorderStroke(1.dp, EdithErrorCoral),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("stop_service_button")
                        ) {
                            Icon(Icons.Default.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Stop Sentinel")
                        }
                    }
                    OutlinedButton(
                        onClick = onClearHistory,
                        border = BorderStroke(1.dp, EdithTextSecondary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("clear_history_button")
                    ) {
                        Text("Clear Chat Log", color = EdithTextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = EdithTextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = EdithTextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = EdithVoidBlack, checkedTrackColor = EdithEmerald)
        )
    }
}
