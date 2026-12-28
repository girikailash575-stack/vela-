package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AssistantPreferences
import com.example.data.ContactAliasEntity
import com.example.data.RoutineAction
import com.example.data.RoutineActionType
import com.example.data.RoutineActionsCodec
import com.example.data.RoutineEntity
import com.example.data.WakeWordEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FrostedGlassCard
import com.example.ui.theme.GlassBorderEdge
import com.example.ui.theme.GlassFillStrong
import com.example.ui.theme.MutedCaption
import com.example.ui.theme.PearlElevated
import com.example.ui.theme.SlateInk
import com.example.ui.theme.SteelSecondary
import com.example.ui.theme.VelaAzure
import com.example.ui.theme.VelaAzureSoft
import com.example.ui.theme.VelaIris
import com.example.ui.theme.VelaIrisSoft
import com.example.ui.theme.VelaRose
import com.example.ui.theme.VelaTeal
import com.example.ui.theme.VelaTealSoft
import kotlin.math.roundToInt

@Composable
fun WakeRoutinesScreen(
    wakeWords: List<WakeWordEntity>,
    routines: List<RoutineEntity>,
    contactAliases: List<ContactAliasEntity>,
    preferences: AssistantPreferences,
    isWakeServiceRunning: Boolean,
    wakeTestResult: String?,
    onAddWakeWord: (String) -> Unit,
    onToggleWakeWord: (Long, Boolean) -> Unit,
    onDeleteWakeWord: (Long) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onToggleContinuousWake: (Boolean) -> Unit,
    onTestWakePhrase: (String) -> Unit,
    onSaveContactAlias: (String, String, String, String) -> Unit,
    onDeleteContactAlias: (Long) -> Unit,
    onSaveRoutine: (Long, String, String, List<RoutineAction>, String) -> Unit,
    onToggleRoutine: (Long, Boolean) -> Unit,
    onRunRoutineNow: (RoutineEntity) -> Unit,
    onDeleteRoutine: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var newWakePhrase by remember { mutableStateOf("") }
    var testInput by remember { mutableStateOf("") }
    var localSensitivity by remember(preferences.wakeSensitivity) {
        mutableFloatStateOf(preferences.wakeSensitivity)
    }
    var showRoutineSheet by remember { mutableStateOf(false) }
    var showAliasSheet by remember { mutableStateOf(false) }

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
                    text = "Wake & Routines",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SlateInk
                )
                Text(
                    text = "Custom wake phrases and chained offline macros",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedCaption
                )
            }

            // Background Continuous Listening Toggle Card
            FrostedGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isWakeServiceRunning) VelaTealSoft else VelaAzureSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hearing,
                                contentDescription = null,
                                tint = if (isWakeServiceRunning) VelaTeal else VelaAzure,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Background Wake Word",
                                style = MaterialTheme.typography.titleSmall,
                                color = SlateInk
                            )
                            Text(
                                text = if (isWakeServiceRunning) "Active • persistent notification shown"
                                else "Keep listening outside the app (Android mic service)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedCaption
                            )
                        }
                        Switch(
                            checked = preferences.continuousWakeEnabled,
                            onCheckedChange = onToggleContinuousWake,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = VelaTeal,
                                checkedThumbColor = Color.White
                            ),
                            modifier = Modifier.testTag("continuous_wake_switch")
                        )
                    }

                    // Sensitivity Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Detection Sensitivity",
                                style = MaterialTheme.typography.labelMedium,
                                color = SteelSecondary
                            )
                            Text(
                                text = "${(localSensitivity * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = VelaAzure
                            )
                        }
                        Slider(
                            value = localSensitivity,
                            onValueChange = { localSensitivity = it },
                            onValueChangeFinished = { onSensitivityChange(localSensitivity) },
                            valueRange = 0.2f..1.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = VelaAzure,
                                activeTrackColor = VelaAzure,
                                inactiveTrackColor = VelaAzureSoft
                            ),
                            modifier = Modifier.testTag("wake_sensitivity_slider")
                        )
                    }
                }
            }

            // Custom Wake Words List
            SectionHeader(title = "Custom Wake Phrases")
            FrostedGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newWakePhrase,
                            onValueChange = { newWakePhrase = it },
                            placeholder = { Text("Add phrase (e.g. Hey Focus)") },
                            singleLine = true,
                            shape = CircleShape,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = GlassFillStrong,
                                unfocusedContainerColor = Color.White.copy(alpha = 0.6f),
                                focusedBorderColor = VelaAzure,
                                unfocusedBorderColor = GlassBorderEdge
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("new_wake_word_input")
                        )
                        Button(
                            onClick = {
                                if (newWakePhrase.isNotBlank()) {
                                    onAddWakeWord(newWakePhrase)
                                    newWakePhrase = ""
                                }
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = VelaAzure),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier.testTag("add_wake_word_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add")
                        }
                    }

                    if (wakeWords.isEmpty()) {
                        Text(
                            text = "Add a custom phrase above to activate Vela hands-free.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedCaption
                        )
                    } else {
                        wakeWords.forEach { wake ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.58f))
                                    .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = if (wake.isEnabled) VelaAzure else MutedCaption,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "\"${wake.phrase}\"",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = SlateInk
                                    )
                                    Text(
                                        text = "${wake.matchCount} triggers" + if (wake.isDefault) " • default" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedCaption
                                    )
                                }
                                Switch(
                                    checked = wake.isEnabled,
                                    onCheckedChange = { onToggleWakeWord(wake.id, it) },
                                    colors = SwitchDefaults.colors(checkedTrackColor = VelaAzure)
                                )
                                IconButton(
                                    onClick = { onDeleteWakeWord(wake.id) },
                                    modifier = Modifier.testTag("delete_wake_${wake.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete wake phrase",
                                        tint = MutedCaption,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Wake phrase matcher test bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = testInput,
                            onValueChange = { testInput = it },
                            placeholder = { Text("Test: \"Hey Vela flashlight on\"") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Science,
                                    contentDescription = null,
                                    tint = VelaIris,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = GlassFillStrong,
                                unfocusedContainerColor = Color.White.copy(alpha = 0.55f),
                                focusedBorderColor = VelaIris,
                                unfocusedBorderColor = GlassBorderEdge
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wake_test_input")
                        )
                        OutlinedButton(
                            onClick = {
                                if (testInput.isNotBlank()) onTestWakePhrase(testInput)
                            },
                            shape = CircleShape,
                            modifier = Modifier.testTag("wake_test_button")
                        ) {
                            Text("Test")
                        }
                    }

                    AnimatedVisibility(visible = !wakeTestResult.isNullOrBlank()) {
                        Text(
                            text = wakeTestResult.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = VelaIris,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VelaIrisSoft)
                                .padding(10.dp)
                        )
                    }
                }
            }

            // Quick Contacts & Aliases for Auto-Messaging
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(title = "Quick Contacts")
                TextButton(
                    onClick = { showAliasSheet = true },
                    modifier = Modifier.testTag("add_contact_alias_button")
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Contact", fontWeight = FontWeight.SemiBold)
                }
            }
            FrostedGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Map words like \"sister\" or \"mom\" so one voice command opens Messenger, WhatsApp, or SMS and types automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedCaption
                    )
                    if (contactAliases.isEmpty()) {
                        Text(
                            text = "No quick contacts saved yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SteelSecondary
                        )
                    } else {
                        contactAliases.forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.62f))
                                    .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "\"${entry.alias}\"  →  ${entry.contactName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = SlateInk
                                    )
                                    val meta = buildString {
                                        append(entry.preferredApp.replaceFirstChar { it.uppercase() })
                                        if (entry.phoneNumber.isNotBlank()) append(" • ${entry.phoneNumber}")
                                    }
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VelaAzure
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteContactAlias(entry.id) },
                                    modifier = Modifier.testTag("delete_alias_${entry.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete contact alias",
                                        tint = MutedCaption,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Voice Routines
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(title = "Voice Routines")
                TextButton(
                    onClick = { showRoutineSheet = true },
                    modifier = Modifier.testTag("new_routine_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Routine", fontWeight = FontWeight.SemiBold)
                }
            }

            if (routines.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.AutoFixHigh,
                    title = "No voice routines yet",
                    subtitle = "Chain actions like Flashlight Off + Volume 20% to a single custom voice phrase."
                )
            } else {
                routines.forEach { routine ->
                    val decoded = remember(routine.actionsJson) {
                        RoutineActionsCodec.decode(routine.actionsJson)
                    }
                    FrostedGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("routine_card_${routine.id}"),
                        cornerRadius = 20.dp,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(VelaIrisSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoFixHigh,
                                        contentDescription = null,
                                        tint = VelaIris,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = routine.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SlateInk
                                    )
                                    Text(
                                        text = "Say \"${routine.triggerPhrase}\"",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VelaAzure
                                    )
                                }
                                Switch(
                                    checked = routine.isEnabled,
                                    onCheckedChange = { onToggleRoutine(routine.id, it) },
                                    colors = SwitchDefaults.colors(checkedTrackColor = VelaIris)
                                )
                            }

                            Text(
                                text = decoded.joinToString("  →  ") { it.summary() },
                                style = MaterialTheme.typography.bodySmall,
                                color = SteelSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { onRunRoutineNow(routine) },
                                    modifier = Modifier.testTag("run_routine_${routine.id}")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Run Now")
                                }
                                IconButton(
                                    onClick = { onDeleteRoutine(routine.id) },
                                    modifier = Modifier.testTag("delete_routine_${routine.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete routine",
                                        tint = VelaRose.copy(alpha = 0.78f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showRoutineSheet) {
        RoutineBuilderSheet(
            onDismiss = { showRoutineSheet = false },
            onSave = { name, phrase, actions, confirmation ->
                onSaveRoutine(0L, name, phrase, actions, confirmation)
                showRoutineSheet = false
            }
        )
    }

    if (showAliasSheet) {
        ContactAliasSheet(
            onDismiss = { showAliasSheet = false },
            onSave = { alias, name, phone, app ->
                onSaveContactAlias(alias, name, phone, app)
                showAliasSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContactAliasSheet(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var alias by remember { mutableStateOf("") }
    var contactName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var app by remember { mutableStateOf("messenger") }
    val appOptions = listOf("messenger", "whatsapp", "telegram", "instagram", "messages")
    var appMenuExpanded by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PearlElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Add Quick Contact",
                style = MaterialTheme.typography.headlineSmall,
                color = SlateInk
            )
            OutlinedTextField(
                value = alias,
                onValueChange = { alias = it },
                label = { Text("Voice Alias (e.g. sister, mom, boss)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("alias_word_input")
            )
            OutlinedTextField(
                value = contactName,
                onValueChange = { contactName = it },
                label = { Text("Contact Name in App (e.g. Didi)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("alias_contact_name_input")
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Phone Number (optional, for WhatsApp/SMS)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { appMenuExpanded = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Default app: ${app.replaceFirstChar { it.uppercase() }}")
                }
                DropdownMenu(
                    expanded = appMenuExpanded,
                    onDismissRequest = { appMenuExpanded = false }
                ) {
                    appOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.replaceFirstChar { it.uppercase() }) },
                            onClick = {
                                app = option
                                appMenuExpanded = false
                            }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onSave(alias, contactName, phone, app) },
                    enabled = alias.isNotBlank() && contactName.isNotBlank(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = VelaAzure),
                    modifier = Modifier.testTag("save_contact_alias_button")
                ) {
                    Text("Save Contact")
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoutineBuilderSheet(
    onDismiss: () -> Unit,
    onSave: (String, String, List<RoutineAction>, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var triggerPhrase by remember { mutableStateOf("") }
    var spokenConfirmation by remember { mutableStateOf("") }
    val selectedActions = remember { mutableStateListOf(RoutineAction(RoutineActionType.FLASHLIGHT_ON)) }

    var actionMenuExpanded by remember { mutableStateOf(false) }
    var chosenType by remember { mutableStateOf(RoutineActionType.VOLUME_SET) }
    var paramText by remember { mutableStateOf("50") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PearlElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Create Voice Routine",
                style = MaterialTheme.typography.headlineSmall,
                color = SlateInk
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Routine Name") },
                placeholder = { Text("e.g. Movie Night") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("routine_name_input")
            )
            OutlinedTextField(
                value = triggerPhrase,
                onValueChange = { triggerPhrase = it },
                label = { Text("Trigger Voice Phrase") },
                placeholder = { Text("e.g. movie night") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("routine_phrase_input")
            )
            OutlinedTextField(
                value = spokenConfirmation,
                onValueChange = { spokenConfirmation = it },
                label = { Text("Spoken Confirmation (optional)") },
                placeholder = { Text("e.g. Enjoy your movie.") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Actions (${selectedActions.size})",
                style = MaterialTheme.typography.titleSmall,
                color = SlateInk
            )
            selectedActions.forEachIndexed { index, action ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VelaAzureSoft.copy(alpha = 0.65f))
                        .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${index + 1}. ${action.summary()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateInk,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { selectedActions.removeAt(index) }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove action",
                            tint = MutedCaption,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Add Action Picker
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { actionMenuExpanded = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = chosenType.displayName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(
                        expanded = actionMenuExpanded,
                        onDismissRequest = { actionMenuExpanded = false }
                    ) {
                        RoutineActionType.entries.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type.displayName) },
                                onClick = {
                                    chosenType = type
                                    paramText = when (type) {
                                        RoutineActionType.VOLUME_SET -> "50"
                                        RoutineActionType.OPEN_APP -> "maps"
                                        RoutineActionType.SET_TIMER -> "5"
                                        else -> ""
                                    }
                                    actionMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                Button(
                    onClick = {
                        selectedActions.add(RoutineAction(chosenType, paramText.trim()))
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = VelaIris)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Add")
                }
            }

            if (chosenType.needsParam) {
                OutlinedTextField(
                    value = paramText,
                    onValueChange = { paramText = it },
                    label = { Text(chosenType.paramHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onSave(name, triggerPhrase, selectedActions.toList(), spokenConfirmation) },
                    enabled = name.isNotBlank() && triggerPhrase.isNotBlank() && selectedActions.isNotEmpty(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = VelaAzure),
                    modifier = Modifier.testTag("save_routine_button")
                ) {
                    Text("Save Routine")
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
