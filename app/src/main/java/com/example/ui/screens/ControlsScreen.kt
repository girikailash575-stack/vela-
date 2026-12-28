package com.example.ui.screens

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.control.NavAction
import com.example.ui.components.FrostedGlassCard
import com.example.ui.components.StatusPill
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
import com.example.ui.theme.VelaTeal
import com.example.ui.theme.VelaTealSoft
import kotlin.math.roundToInt

@Composable
fun ControlsScreen(
    isTorchOn: Boolean,
    volumePercent: Int,
    isAccessibilityConnected: Boolean,
    onToggleFlashlight: () -> Unit,
    onSetVolume: (Int) -> Unit,
    onAdjustVolume: (Boolean) -> Unit,
    onMediaControl: (Int, String) -> Unit,
    onNavAction: (NavAction, String) -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenApp: (String) -> Unit,
    onOpenDialer: () -> Unit,
    onOpenMessage: () -> Unit,
    onQuickAlarm: () -> Unit,
    onQuickTimer: (Int) -> Unit,
    onOpenPanel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var sliderVol by remember(volumePercent) { mutableFloatStateOf(volumePercent.toFloat()) }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))
            Column {
                Text(
                    text = "Mobile Controls",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SlateInk
                )
                Text(
                    text = "Tap any tile or speak its command offline",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedCaption
                )
            }

            // Device & Media Card
            SectionHeader(title = "Device & Media")
            FrostedGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ControlActionTile(
                            label = if (isTorchOn) "Light On" else "Flashlight",
                            subtitle = if (isTorchOn) "Active" else "Off",
                            icon = if (isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            accent = if (isTorchOn) VelaAmber else VelaAzure,
                            accentBg = if (isTorchOn) VelaAmberSoft else VelaAzureSoft,
                            onClick = onToggleFlashlight,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_flashlight_tile")
                        )
                        ControlActionTile(
                            label = "Volume Panel",
                            subtitle = "$volumePercent% media",
                            icon = Icons.Rounded.Tune,
                            accent = VelaIris,
                            accentBg = VelaIrisSoft,
                            onClick = { onOpenPanel("volume") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_volume_panel_tile")
                        )
                    }

                    // Live Volume Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Media Volume",
                                style = MaterialTheme.typography.labelLarge,
                                color = SlateInk
                            )
                            Text(
                                text = "${sliderVol.roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = VelaAzure
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { onAdjustVolume(false) },
                                modifier = Modifier.testTag("volume_down_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeDown,
                                    contentDescription = "Volume down",
                                    tint = SteelSecondary
                                )
                            }
                            Slider(
                                value = sliderVol,
                                onValueChange = { sliderVol = it },
                                onValueChangeFinished = { onSetVolume(sliderVol.roundToInt()) },
                                valueRange = 0f..100f,
                                colors = SliderDefaults.colors(
                                    thumbColor = VelaAzure,
                                    activeTrackColor = VelaAzure,
                                    inactiveTrackColor = VelaAzureSoft
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("volume_slider")
                            )
                            IconButton(
                                onClick = { onAdjustVolume(true) },
                                modifier = Modifier.testTag("volume_up_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Volume up",
                                    tint = SteelSecondary
                                )
                            }
                            IconButton(
                                onClick = { onSetVolume(0) },
                                modifier = Modifier.testTag("volume_mute_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                                    contentDescription = "Mute volume",
                                    tint = SteelSecondary
                                )
                            }
                        }
                    }

                    // Media Playback Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MediaChipButton(
                            icon = Icons.Rounded.SkipPrevious,
                            label = "Previous",
                            onClick = { onMediaControl(KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Previous track") }
                        )
                        MediaChipButton(
                            icon = Icons.Rounded.PlayArrow,
                            label = "Play / Pause",
                            highlighted = true,
                            onClick = { onMediaControl(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Play / Pause") }
                        )
                        MediaChipButton(
                            icon = Icons.Rounded.SkipNext,
                            label = "Next",
                            onClick = { onMediaControl(KeyEvent.KEYCODE_MEDIA_NEXT, "Next track") }
                        )
                    }
                }
            }

            // Hands-Free Navigation (AccessibilityService)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(title = "Hands-Free Navigation")
                StatusPill(
                    label = if (isAccessibilityConnected) "Active" else "Setup needed",
                    accentColor = if (isAccessibilityConnected) VelaTeal else VelaAmber,
                    backgroundColor = if (isAccessibilityConnected) VelaTealSoft else VelaAmberSoft,
                    icon = if (isAccessibilityConnected) Icons.Rounded.CheckCircle else Icons.Rounded.AccessibilityNew,
                    onClick = onOpenAccessibility
                )
            }

            if (!isAccessibilityConnected) {
                FrostedGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    fillColor = VelaAmberSoft.copy(alpha = 0.65f),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessibilityNew,
                            contentDescription = null,
                            tint = VelaAmber
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "One-time setup required",
                                style = MaterialTheme.typography.titleSmall,
                                color = SlateInk
                            )
                            Text(
                                text = "Enable Vela Accessibility for global Back, Home, Recents, and scrolling.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SteelSecondary
                            )
                        }
                        Button(
                            onClick = onOpenAccessibility,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = VelaAmber),
                            modifier = Modifier.testTag("controls_enable_accessibility_button")
                        ) {
                            Text("Enable")
                        }
                    }
                }
            }

            ControlGrid(
                items = listOf(
                    GridAction("Back", Icons.AutoMirrored.Rounded.ArrowBack, VelaAzure) {
                        onNavAction(NavAction.BACK, "Back")
                    },
                    GridAction("Home", Icons.Rounded.Home, VelaAzure) {
                        onNavAction(NavAction.HOME, "Home")
                    },
                    GridAction("Recents", Icons.Rounded.ViewCarousel, VelaIris) {
                        onNavAction(NavAction.RECENTS, "Recents")
                    },
                    GridAction("Notifications", Icons.Rounded.Notifications, VelaIris) {
                        onNavAction(NavAction.NOTIFICATIONS, "Notifications")
                    },
                    GridAction("Scroll Up", Icons.Rounded.KeyboardArrowUp, VelaTeal) {
                        onNavAction(NavAction.SCROLL_UP, "Scroll up")
                    },
                    GridAction("Scroll Down", Icons.Rounded.KeyboardArrowDown, VelaTeal) {
                        onNavAction(NavAction.SCROLL_DOWN, "Scroll down")
                    },
                    GridAction("Quick Settings", Icons.Rounded.Settings, VelaAzure) {
                        onNavAction(NavAction.QUICK_SETTINGS, "Quick Settings")
                    },
                    GridAction("Lock Screen", Icons.Rounded.Lock, SteelSecondary) {
                        onNavAction(NavAction.LOCK_SCREEN, "Lock screen")
                    }
                )
            )

            // Calls, Alarms, Timers & Messages
            SectionHeader(title = "Calls, Time & Messages")
            ControlGrid(
                items = listOf(
                    GridAction("Dialer", Icons.Rounded.Call, VelaTeal) { onOpenDialer() },
                    GridAction("New SMS", Icons.Rounded.Message, VelaAzure) { onOpenMessage() },
                    GridAction("7:00 Alarm", Icons.Rounded.Alarm, VelaIris) { onQuickAlarm() },
                    GridAction("5m Timer", Icons.Rounded.Timer, VelaAmber) { onQuickTimer(300) }
                )
            )

            // Connectivity & System Panels
            SectionHeader(title = "Connectivity & System Panels")
            ControlGrid(
                items = listOf(
                    GridAction("Wi-Fi Panel", Icons.Rounded.Wifi, VelaAzure) { onOpenPanel("wifi") },
                    GridAction("Internet", Icons.Rounded.Public, VelaIris) { onOpenPanel("internet") },
                    GridAction("Bluetooth", Icons.Rounded.Bluetooth, VelaAzure) { onOpenPanel("bluetooth") },
                    GridAction("Display", Icons.Rounded.Brightness6, VelaAmber) { onOpenPanel("display") },
                    GridAction("Sound", Icons.AutoMirrored.Rounded.VolumeUp, VelaTeal) { onOpenPanel("sound") },
                    GridAction("Settings", Icons.Rounded.Settings, SteelSecondary) { onOpenPanel("settings") }
                )
            )

            // Quick App Launchers
            SectionHeader(title = "Launch Apps")
            ControlGrid(
                items = listOf(
                    GridAction("Camera", Icons.Rounded.CameraAlt, VelaAzure) { onOpenApp("camera") },
                    GridAction("Maps", Icons.Rounded.Map, VelaTeal) { onOpenApp("maps") },
                    GridAction("Music", Icons.Rounded.MusicNote, VelaIris) { onOpenApp("music") },
                    GridAction("Calendar", Icons.Rounded.CalendarToday, VelaAmber) { onOpenApp("calendar") },
                    GridAction("Calculator", Icons.Rounded.Calculate, SteelSecondary) { onOpenApp("calculator") },
                    GridAction("Browser", Icons.Rounded.Apps, VelaAzure) { onOpenApp("browser") }
                )
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

private data class GridAction(
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val onClick: () -> Unit
)

@Composable
private fun ControlGrid(items: List<GridAction>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { item ->
                    FrostedGlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("control_${item.label.lowercase().replace(" ", "_")}"),
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        onClick = item.onClick
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(item.color.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = item.color,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = SlateInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ControlActionTile(
    label: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    accentBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = accentBg
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(24.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = SlateInk,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SteelSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MediaChipButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .border(
                1.dp,
                if (highlighted) VelaAzure.copy(alpha = 0.3f) else Color.White,
                CircleShape
            )
            .clickable(onClick = onClick)
            .testTag("media_${label.lowercase().replace(" ", "_")}"),
        shape = CircleShape,
        color = if (highlighted) VelaAzure else GlassFillSubtle
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (highlighted) 20.dp else 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) Color.White else SlateInk,
                modifier = Modifier.size(20.dp)
            )
            if (highlighted) {
                Text(
                    text = "Play",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = SlateInk,
        modifier = modifier.padding(top = 4.dp)
    )
}
