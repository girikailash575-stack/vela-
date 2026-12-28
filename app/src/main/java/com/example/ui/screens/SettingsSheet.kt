package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SendAndArchive
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AssistantPreferences
import com.example.ui.theme.MutedCaption
import com.example.ui.theme.PearlElevated
import com.example.ui.theme.SlateInk
import com.example.ui.theme.SteelSecondary
import com.example.ui.theme.SubtleDivider
import com.example.ui.theme.VelaAzure
import com.example.ui.theme.VelaAzureSoft
import com.example.ui.theme.VelaIris
import com.example.ui.theme.VelaTeal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    preferences: AssistantPreferences,
    isOnline: Boolean,
    hasMicPermission: Boolean,
    isAccessibilityConnected: Boolean,
    onOnlineAiChange: (Boolean) -> Unit,
    onPreferOfflineSpeechChange: (Boolean) -> Unit,
    onTtsEnabledChange: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onAutoSendChange: (Boolean) -> Unit,
    onRunInBackgroundChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onRequestMic: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var localRate by remember(preferences.speechRate) { mutableFloatStateOf(preferences.speechRate) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PearlElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Assistant Settings",
                style = MaterialTheme.typography.headlineSmall,
                color = SlateInk
            )
            Text(
                text = if (isOnline) "Connected • Hybrid Online AI + Offline Controls"
                else "Offline • Instant Device Control & Local Routines",
                style = MaterialTheme.typography.bodySmall,
                color = if (isOnline) VelaIris else VelaTeal
            )

            Spacer(modifier = Modifier.height(4.dp))

            SettingToggleRow(
                icon = Icons.Rounded.AutoAwesome,
                iconTint = VelaIris,
                title = "Online AI Answers",
                subtitle = "Stream replies for questions when connected (no sign-in needed)",
                checked = preferences.onlineAiEnabled,
                onCheckedChange = onOnlineAiChange,
                testTag = "settings_online_ai_switch"
            )
            SettingToggleRow(
                icon = Icons.Rounded.CloudOff,
                iconTint = VelaTeal,
                title = "Prefer Offline Speech",
                subtitle = "Keep voice-to-text on-device whenever a language pack is installed",
                checked = preferences.preferOfflineSpeech,
                onCheckedChange = onPreferOfflineSpeechChange,
                testTag = "settings_offline_speech_switch"
            )
            SettingToggleRow(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                iconTint = VelaAzure,
                title = "Spoken Replies (TTS)",
                subtitle = "Read confirmations and AI responses aloud automatically",
                checked = preferences.ttsEnabled,
                onCheckedChange = onTtsEnabledChange,
                testTag = "settings_tts_switch"
            )

            Column(modifier = Modifier.padding(start = 38.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Voice Reply Speed",
                        style = MaterialTheme.typography.labelMedium,
                        color = SteelSecondary
                    )
                    Text(
                        text = String.format("%.1fx", localRate),
                        style = MaterialTheme.typography.labelMedium,
                        color = VelaAzure
                    )
                }
                Slider(
                    value = localRate,
                    onValueChange = { localRate = it },
                    onValueChangeFinished = { onSpeechRateChange(localRate) },
                    valueRange = 0.6f..1.6f,
                    enabled = preferences.ttsEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = VelaAzure,
                        activeTrackColor = VelaAzure,
                        inactiveTrackColor = VelaAzureSoft
                    ),
                    modifier = Modifier.testTag("settings_speech_rate_slider")
                )
            }

            SettingToggleRow(
                icon = Icons.Rounded.Sync,
                iconTint = VelaAzure,
                title = "Run Commands in Background",
                subtitle = "Execute wake-word commands over other apps with notification progress",
                checked = preferences.runInBackground,
                onCheckedChange = onRunInBackgroundChange,
                testTag = "settings_run_background_switch"
            )
            SettingToggleRow(
                icon = Icons.Rounded.SendAndArchive,
                iconTint = VelaIris,
                title = "Auto-Send Messages",
                subtitle = "Tap Send automatically after typing in Messenger, WhatsApp, or SMS (requires Accessibility)",
                checked = preferences.autoSendMessages,
                onCheckedChange = onAutoSendChange,
                testTag = "settings_auto_send_switch"
            )
            SettingToggleRow(
                icon = Icons.Rounded.Vibration,
                iconTint = SteelSecondary,
                title = "Haptic Feedback",
                subtitle = "Gentle pulse on wake detection and completed actions",
                checked = preferences.hapticsEnabled,
                onCheckedChange = onHapticsChange,
                testTag = "settings_haptics_switch"
            )

            HorizontalDivider(color = SubtleDivider)

            Text(
                text = "Permissions & System Access",
                style = MaterialTheme.typography.titleSmall,
                color = SlateInk
            )

            PermissionStatusRow(
                icon = Icons.Rounded.Mic,
                title = "Microphone",
                status = if (hasMicPermission) "Allowed" else "Needed",
                granted = hasMicPermission,
                actionLabel = "Allow",
                onAction = onRequestMic
            )
            PermissionStatusRow(
                icon = Icons.Rounded.AccessibilityNew,
                title = "Hands-Free Navigation",
                status = if (isAccessibilityConnected) "Active" else "Off",
                granted = isAccessibilityConnected,
                actionLabel = "Open",
                onAction = onOpenAccessibility
            )

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SettingToggleRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = SlateInk)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MutedCaption)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = VelaAzure),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    title: String,
    status: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) VelaTeal else SteelSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = SlateInk)
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) VelaTeal else MutedCaption
            )
        }
        if (!granted) {
            OutlinedButton(
                onClick = onAction,
                shape = CircleShape
            ) {
                Text(actionLabel)
            }
        }
    }
}
