package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.control.AutomationStatus
import com.example.data.AssistantPreferences
import com.example.data.CommandSource
import com.example.data.CommandStatus
import com.example.ui.VoiceUiState
import com.example.ui.components.FrostedGlassCard
import com.example.ui.components.OrbVisualMode
import com.example.ui.components.StatusPill
import com.example.ui.components.VelaVoiceOrb
import com.example.ui.theme.GlassBorderEdge
import com.example.ui.theme.GlassFillStrong
import com.example.ui.theme.GlassFillSubtle
import com.example.ui.theme.MutedCaption
import com.example.ui.theme.SlateInk
import com.example.ui.theme.SteelSecondary
import com.example.ui.theme.VelaAmber
import com.example.ui.theme.VelaAmberSoft
import com.example.ui.theme.VelaAzure
import com.example.ui.theme.VelaAzureSoft
import com.example.ui.theme.VelaIris
import com.example.ui.theme.VelaIrisSoft
import com.example.ui.theme.VelaRose
import com.example.ui.theme.VelaRoseSoft
import com.example.ui.theme.VelaTeal
import com.example.ui.theme.VelaTealSoft

@Composable
fun ListenScreen(
    voiceState: VoiceUiState,
    preferences: AssistantPreferences,
    isOnline: Boolean,
    isSpeaking: Boolean,
    hasMicPermission: Boolean,
    isAccessibilityConnected: Boolean,
    isWakeServiceRunning: Boolean,
    automationStatus: AutomationStatus,
    activeWakePhrase: String,
    onOrbClick: () -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onToggleMode: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestMic: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onCancelAutomation: () -> Unit,
    onDismissBanner: () -> Unit,
    onSpeakReply: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var typedCommand by remember { mutableStateOf("") }

    val orbMode = when {
        voiceState is VoiceUiState.Listening -> OrbVisualMode.LISTENING
        voiceState is VoiceUiState.Processing || voiceState is VoiceUiState.StreamingAi -> OrbVisualMode.PROCESSING
        isSpeaking -> OrbVisualMode.SPEAKING
        voiceState is VoiceUiState.Executed -> OrbVisualMode.SUCCESS
        voiceState is VoiceUiState.Error -> OrbVisualMode.ERROR
        isWakeServiceRunning || voiceState is VoiceUiState.WakeStandby -> OrbVisualMode.WAKE_STANDBY
        else -> OrbVisualMode.IDLE
    }

    val liveRms = (voiceState as? VoiceUiState.Listening)?.rmsDb ?: 0f

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Vela",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SlateInk
                    )
                    Text(
                        text = if (isWakeServiceRunning) "Listening for \"$activeWakePhrase\""
                        else "Wake phrase: \"$activeWakePhrase\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedCaption
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val isHybridActive = isOnline && preferences.onlineAiEnabled
                    StatusPill(
                        label = if (isHybridActive) "Hybrid AI" else "Offline",
                        accentColor = if (isHybridActive) VelaIris else VelaTeal,
                        backgroundColor = if (isHybridActive) VelaIrisSoft else VelaTealSoft,
                        icon = if (isHybridActive) Icons.Rounded.AutoAwesome else Icons.Rounded.CloudOff,
                        onClick = onToggleMode,
                        modifier = Modifier.testTag("mode_status_pill")
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("open_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Assistant settings",
                            tint = SteelSecondary
                        )
                    }
                }
            }

            // Friendly setup readiness card (dismissible)
            AnimatedVisibility(
                visible = !preferences.setupBannerDismissed && (!hasMicPermission || !isAccessibilityConnected),
                enter = fadeIn() + slideInVertically(),
                exit = fadeOut()
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                FrostedGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    fillColor = VelaAmberSoft.copy(alpha = 0.72f),
                    contentPadding = PaddingValues(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (!hasMicPermission) Icons.Rounded.Mic else Icons.Rounded.AccessibilityNew,
                            contentDescription = null,
                            tint = VelaAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (!hasMicPermission) "Allow Microphone Access"
                                else "Enable Hands-Free Navigation",
                                style = MaterialTheme.typography.titleSmall,
                                color = SlateInk
                            )
                            Text(
                                text = if (!hasMicPermission) "Required for live voice and wake word capture."
                                else "Unlock Back, Home, Recents, and voice scrolling.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SteelSecondary
                            )
                        }
                        TextButton(
                            onClick = { if (!hasMicPermission) onRequestMic() else onOpenAccessibility() },
                            modifier = Modifier.testTag("setup_banner_action")
                        ) {
                            Text(
                                text = if (!hasMicPermission) "Allow" else "Enable",
                                color = VelaAmber,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(
                            onClick = onDismissBanner,
                            modifier = Modifier.testTag("dismiss_setup_banner")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss setup tip",
                                tint = MutedCaption,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Live background multi-step automation banner
            AnimatedVisibility(
                visible = automationStatus.summary.isNotBlank(),
                enter = fadeIn() + slideInVertically(),
                exit = fadeOut()
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                FrostedGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("automation_status_banner"),
                    cornerRadius = 18.dp,
                    fillColor = if (automationStatus.isActive) VelaIrisSoft.copy(alpha = 0.88f)
                    else VelaTealSoft.copy(alpha = 0.88f),
                    contentPadding = PaddingValues(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (automationStatus.isActive) Icons.Rounded.AutoAwesome else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (automationStatus.isActive) VelaIris else VelaTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = automationStatus.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateInk,
                            modifier = Modifier.weight(1f)
                        )
                        if (automationStatus.isActive) {
                            TextButton(onClick = onCancelAutomation) {
                                Text("Stop", color = VelaRose)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Sculptural Interactive Voice Orb
            VelaVoiceOrb(
                mode = orbMode,
                rmsLevel = liveRms,
                onClick = onOrbClick,
                size = 216.dp,
                modifier = Modifier.testTag("voice_orb_button")
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Dynamic Status & Live Partial Transcript
            AnimatedContent(
                targetState = voiceState,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "voice_state_caption"
            ) { state ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val (headline, subline, accent) = when (state) {
                        is VoiceUiState.Idle -> Triple(
                            "Tap to speak",
                            "Control your phone offline or ask anything online",
                            SlateInk
                        )
                        is VoiceUiState.WakeStandby -> Triple(
                            "Standby for \"${state.activePhrase}\"",
                            "Say your wake phrase anytime or tap the orb",
                            VelaAzure
                        )
                        is VoiceUiState.Listening -> Triple(
                            if (state.partialTranscript.isNotBlank()) "\"${state.partialTranscript}\"" else "Listening…",
                            if (preferences.preferOfflineSpeech || !isOnline) "Offline speech recognition" else "Real-time speech recognition",
                            VelaAzure
                        )
                        is VoiceUiState.Processing -> Triple(
                            state.statusText,
                            "\"${state.transcript}\"",
                            VelaIris
                        )
                        is VoiceUiState.StreamingAi -> Triple(
                            "Vela AI",
                            "\"${state.transcript}\"",
                            VelaIris
                        )
                        is VoiceUiState.Executed -> Triple(
                            state.title,
                            "\"${state.transcript}\"",
                            when (state.source) {
                                CommandSource.ONLINE_AI -> VelaIris
                                CommandSource.ROUTINE -> VelaAzure
                                else -> VelaTeal
                            }
                        )
                        is VoiceUiState.Error -> Triple(
                            "Couldn't complete that",
                            state.message,
                            VelaRose
                        )
                    }

                    Text(
                        text = headline,
                        style = MaterialTheme.typography.headlineSmall,
                        color = accent,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = subline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedCaption,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Frosted Response Card (Streaming AI / Executed / Error)
            AnimatedVisibility(
                visible = voiceState is VoiceUiState.StreamingAi ||
                    voiceState is VoiceUiState.Executed ||
                    voiceState is VoiceUiState.Error,
                enter = fadeIn() + slideInVertically { it / 4 },
                exit = fadeOut()
            ) {
                when (voiceState) {
                    is VoiceUiState.StreamingAi -> {
                        FrostedGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_response_card"),
                            contentPadding = PaddingValues(18.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = VelaIris,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Streaming answer…",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = VelaIris
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = voiceState.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = SlateInk
                                )
                            }
                        }
                    }

                    is VoiceUiState.Executed -> {
                        FrostedGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("executed_response_card"),
                            contentPadding = PaddingValues(18.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val badgeColor = when (voiceState.source) {
                                        CommandSource.ONLINE_AI -> VelaIris
                                        CommandSource.ROUTINE -> VelaAzure
                                        CommandSource.WAKE_TRIGGER -> VelaAzure
                                        else -> VelaTeal
                                    }
                                    val badgeBg = when (voiceState.source) {
                                        CommandSource.ONLINE_AI -> VelaIrisSoft
                                        CommandSource.ROUTINE -> VelaAzureSoft
                                        CommandSource.WAKE_TRIGGER -> VelaAzureSoft
                                        else -> VelaTealSoft
                                    }
                                    StatusPill(
                                        label = voiceState.source.label,
                                        accentColor = badgeColor,
                                        backgroundColor = badgeBg,
                                        icon = when (voiceState.source) {
                                            CommandSource.ONLINE_AI -> Icons.Rounded.AutoAwesome
                                            CommandSource.WAKE_TRIGGER -> Icons.Rounded.GraphicEq
                                            else -> Icons.Rounded.PlayArrow
                                        }
                                    )

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                if (isSpeaking) onStopSpeaking()
                                                else onSpeakReply(voiceState.detail)
                                            },
                                            modifier = Modifier.testTag("tts_replay_button")
                                        ) {
                                            Icon(
                                                imageVector = if (isSpeaking) Icons.Rounded.Stop
                                                else Icons.AutoMirrored.Rounded.VolumeUp,
                                                contentDescription = if (isSpeaking) "Stop speaking" else "Read reply aloud",
                                                tint = VelaAzure,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val cm = context.getSystemService(ClipboardManager::class.java)
                                                cm?.setPrimaryClip(ClipData.newPlainText("Vela reply", voiceState.detail))
                                                onCopied()
                                            },
                                            modifier = Modifier.testTag("copy_reply_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy reply",
                                                tint = MutedCaption,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = voiceState.detail,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = SlateInk
                                )
                                if (voiceState.steps.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("executed_steps_list"),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        voiceState.steps.forEach { step ->
                                            val (stepIcon, stepTint, stepBg) = when (step.status) {
                                                CommandStatus.SUCCESS -> Triple(
                                                    Icons.Rounded.CheckCircle,
                                                    VelaTeal,
                                                    VelaTealSoft
                                                )
                                                CommandStatus.NEEDS_SETUP -> Triple(
                                                    Icons.Rounded.AccessibilityNew,
                                                    VelaAmber,
                                                    VelaAmberSoft
                                                )
                                                CommandStatus.ERROR -> Triple(
                                                    Icons.Rounded.ErrorOutline,
                                                    VelaRose,
                                                    VelaRoseSoft
                                                )
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(stepBg.copy(alpha = 0.85f))
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = stepIcon,
                                                    contentDescription = null,
                                                    tint = stepTint,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = step.title,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = SlateInk
                                                )
                                            }
                                        }
                                    }
                                }
                                if (voiceState.needsAccessibility) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(
                                        onClick = onOpenAccessibility,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = VelaAzure),
                                        modifier = Modifier.testTag("enable_accessibility_cta")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AccessibilityNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Open Accessibility Settings")
                                    }
                                }
                            }
                        }
                    }

                    is VoiceUiState.Error -> {
                        FrostedGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("error_response_card"),
                            fillColor = VelaRoseSoft.copy(alpha = 0.85f),
                            contentPadding = PaddingValues(18.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = voiceState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SlateInk
                                )
                                if (voiceState.needsMicPermission) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = onRequestMic,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = VelaRose)
                                    ) {
                                        Text("Grant Microphone Access")
                                    }
                                }
                            }
                        }
                    }

                    else -> Unit
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Type-a-command frosted bar (hands-free alternative & instant testing)
            OutlinedTextField(
                value = typedCommand,
                onValueChange = { typedCommand = it },
                placeholder = {
                    Text(
                        text = "Type a command or ask Vela…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedCaption
                    )
                },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GlassFillStrong,
                    unfocusedContainerColor = GlassFillSubtle,
                    focusedBorderColor = VelaAzure.copy(alpha = 0.55f),
                    unfocusedBorderColor = GlassBorderEdge,
                    focusedTextColor = SlateInk,
                    unfocusedTextColor = SlateInk
                ),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            if (typedCommand.isNotBlank()) {
                                val cmd = typedCommand
                                typedCommand = ""
                                onSubmitTextCommand(cmd)
                            }
                        },
                        enabled = typedCommand.isNotBlank(),
                        modifier = Modifier.testTag("send_command_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Run command",
                            tint = if (typedCommand.isNotBlank()) VelaAzure else MutedCaption
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (typedCommand.isNotBlank()) {
                            val cmd = typedCommand
                            typedCommand = ""
                            onSubmitTextCommand(cmd)
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("command_text_input")
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Quick Try Suggestions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickPromptChip(
                    label = "Message sister",
                    icon = Icons.Rounded.PlayArrow,
                    onClick = { onSubmitTextCommand("open messenger and message my sister hii didi") }
                )
                QuickPromptChip(
                    label = "Smart combo",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = { onSubmitTextCommand("turn on flashlight and set volume to 30 percent and set a 10 minute timer") }
                )
                QuickPromptChip(
                    label = "Flashlight on",
                    icon = Icons.Rounded.FlashlightOn,
                    onClick = { onSubmitTextCommand("turn on flashlight") }
                )
                QuickPromptChip(
                    label = "Timer 5m",
                    icon = Icons.Rounded.Timer,
                    onClick = { onSubmitTextCommand("set a timer for 5 minutes") }
                )
                QuickPromptChip(
                    label = "Wi-Fi panel",
                    icon = Icons.Rounded.Wifi,
                    onClick = { onSubmitTextCommand("open wifi settings") }
                )
                QuickPromptChip(
                    label = "Volume 50%",
                    icon = Icons.Rounded.Tune,
                    onClick = { onSubmitTextCommand("set volume to 50 percent") }
                )
                QuickPromptChip(
                    label = "Ask AI",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = { onSubmitTextCommand("Explain in two sentences how rainbows form") }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun QuickPromptChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.9f), CircleShape)
            .clickable(onClick = onClick)
            .testTag("quick_chip_${label.lowercase().replace(" ", "_")}"),
        shape = CircleShape,
        color = GlassFillSubtle
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = VelaAzure,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = SlateInk
            )
        }
    }
}
