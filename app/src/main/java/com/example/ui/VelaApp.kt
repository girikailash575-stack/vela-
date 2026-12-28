package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.FrostedAtmosphere
import com.example.ui.screens.ControlsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ListenScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.screens.WakeRoutinesScreen
import com.example.ui.theme.GlassFillStrong
import com.example.ui.theme.MutedCaption
import com.example.ui.theme.SlateInk
import com.example.ui.theme.VelaAzure
import com.example.ui.theme.VelaAzureSoft

enum class VelaTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    LISTEN("Listen", Icons.Rounded.Mic, Icons.Outlined.Mic, "nav_listen"),
    CONTROLS("Controls", Icons.Rounded.GridView, Icons.Outlined.GridView, "nav_controls"),
    WAKE("Wake", Icons.Rounded.RecordVoiceOver, Icons.Outlined.RecordVoiceOver, "nav_wake"),
    HISTORY("History", Icons.Rounded.History, Icons.Outlined.History, "nav_history")
}

@Composable
fun VelaApp(viewModel: AssistantViewModel) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(VelaTab.LISTEN) }
    var showSettings by remember { mutableStateOf(false) }

    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isTorchOn by viewModel.isTorchOn.collectAsStateWithLifecycle()
    val volumePercent by viewModel.mediaVolumePercent.collectAsStateWithLifecycle()
    val isAccessibilityConnected by viewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
    val isWakeServiceRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val automationStatus by viewModel.automationStatus.collectAsStateWithLifecycle()
    val hasMicPermission by viewModel.hasMicPermission.collectAsStateWithLifecycle()
    val wakeWords by viewModel.wakeWords.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val contactAliases by viewModel.contactAliases.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val wakeTestResult by viewModel.wakeTestResult.collectAsStateWithLifecycle()

    val activeWakePhrase = remember(wakeWords) {
        wakeWords.firstOrNull { it.isEnabled }?.phrase ?: "Hey Vela"
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.updateMicPermission(granted)
        if (granted) {
            viewModel.startSingleCommandListening()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Service works regardless; notification shows if granted */ }

    fun syncPermissions() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.updateMicPermission(granted)
        viewModel.refreshDeviceState()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        syncPermissions()
    }

    LaunchedEffect(Unit) {
        syncPermissions()
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Snackbar -> snackbarHostState.showSnackbar(event.message)
                UiEvent.RequestMicPermission -> micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                UiEvent.RequestNotificationPermission -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                is UiEvent.SwitchTab -> currentTab = event.tab
                UiEvent.OpenSettings -> showSettings = true
            }
        }
    }

    // Return to Listen tab on system back from any secondary tab
    BackHandler(enabled = currentTab != VelaTab.LISTEN) {
        currentTab = VelaTab.LISTEN
    }

    FrostedAtmosphere {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.statusBars,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = GlassFillStrong,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            VelaTab.entries.forEach { tab ->
                                val selected = tab == currentTab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = VelaAzure,
                                        selectedTextColor = SlateInk,
                                        indicatorColor = VelaAzureSoft,
                                        unselectedIconColor = MutedCaption,
                                        unselectedTextColor = MutedCaption
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = GlassFillStrong,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            VelaTab.entries.forEach { tab ->
                                val selected = tab == currentTab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = VelaAzure,
                                        selectedTextColor = SlateInk,
                                        indicatorColor = VelaAzureSoft,
                                        unselectedIconColor = MutedCaption,
                                        unselectedTextColor = MutedCaption
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "tab_transition"
                        ) { tab ->
                            when (tab) {
                                VelaTab.LISTEN -> ListenScreen(
                                    voiceState = voiceState,
                                    preferences = preferences,
                                    isOnline = isOnline,
                                    isSpeaking = isSpeaking,
                                    hasMicPermission = hasMicPermission,
                                    isAccessibilityConnected = isAccessibilityConnected,
                                    isWakeServiceRunning = isWakeServiceRunning,
                                    automationStatus = automationStatus,
                                    activeWakePhrase = activeWakePhrase,
                                    onOrbClick = viewModel::onOrbTapped,
                                    onSubmitTextCommand = viewModel::submitCommand,
                                    onToggleMode = {
                                        viewModel.setOnlineAiEnabled(!preferences.onlineAiEnabled)
                                    },
                                    onOpenSettings = { showSettings = true },
                                    onRequestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                    onOpenAccessibility = viewModel::openAccessibilitySettings,
                                    onCancelAutomation = viewModel::cancelAutomation,
                                    onDismissBanner = viewModel::dismissSetupBanner,
                                    onSpeakReply = viewModel::speakText,
                                    onStopSpeaking = viewModel::stopSpeaking,
                                    onCopied = {
                                        // Slight confirmation via snackbar
                                        viewModel.submitCopiedFeedback()
                                    }
                                )

                                VelaTab.CONTROLS -> ControlsScreen(
                                    isTorchOn = isTorchOn,
                                    volumePercent = volumePercent,
                                    isAccessibilityConnected = isAccessibilityConnected,
                                    onToggleFlashlight = viewModel::toggleFlashlight,
                                    onSetVolume = viewModel::setVolumePercent,
                                    onAdjustVolume = viewModel::adjustVolume,
                                    onMediaControl = viewModel::mediaControl,
                                    onNavAction = viewModel::runNavAction,
                                    onOpenAccessibility = viewModel::openAccessibilitySettings,
                                    onOpenApp = viewModel::openAppShortcut,
                                    onOpenDialer = { viewModel.openDialer(null) },
                                    onOpenMessage = { viewModel.openMessageDraft(null, null) },
                                    onQuickAlarm = { viewModel.quickAlarm(7, 0, "Morning Alarm") },
                                    onQuickTimer = { secs -> viewModel.quickTimer(secs, "Quick Timer") },
                                    onOpenPanel = viewModel::openSettingsPanel
                                )

                                VelaTab.WAKE -> WakeRoutinesScreen(
                                    wakeWords = wakeWords,
                                    routines = routines,
                                    contactAliases = contactAliases,
                                    preferences = preferences,
                                    isWakeServiceRunning = isWakeServiceRunning,
                                    wakeTestResult = wakeTestResult,
                                    onAddWakeWord = viewModel::addWakeWord,
                                    onToggleWakeWord = viewModel::toggleWakeWord,
                                    onDeleteWakeWord = viewModel::deleteWakeWord,
                                    onSensitivityChange = viewModel::setWakeSensitivity,
                                    onToggleContinuousWake = viewModel::toggleContinuousWake,
                                    onTestWakePhrase = viewModel::testWakePhrase,
                                    onSaveContactAlias = viewModel::saveContactAlias,
                                    onDeleteContactAlias = viewModel::deleteContactAlias,
                                    onSaveRoutine = viewModel::saveRoutine,
                                    onToggleRoutine = viewModel::toggleRoutine,
                                    onRunRoutineNow = viewModel::runRoutineNow,
                                    onDeleteRoutine = viewModel::deleteRoutine
                                )

                                VelaTab.HISTORY -> HistoryScreen(
                                    history = history,
                                    onRerunCommand = { transcript ->
                                        currentTab = VelaTab.LISTEN
                                        viewModel.submitCommand(transcript)
                                    },
                                    onDeleteItem = viewModel::deleteHistoryItem,
                                    onClearAll = viewModel::clearHistory
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            preferences = preferences,
            isOnline = isOnline,
            hasMicPermission = hasMicPermission,
            isAccessibilityConnected = isAccessibilityConnected,
            onOnlineAiChange = viewModel::setOnlineAiEnabled,
            onPreferOfflineSpeechChange = viewModel::setPreferOfflineSpeech,
            onTtsEnabledChange = viewModel::setTtsEnabled,
            onSpeechRateChange = viewModel::setSpeechRate,
            onAutoSendChange = viewModel::setAutoSendMessages,
            onRunInBackgroundChange = viewModel::setRunInBackground,
            onHapticsChange = viewModel::setHapticsEnabled,
            onRequestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
            onOpenAccessibility = viewModel::openAccessibilitySettings,
            onDismiss = { showSettings = false }
        )
    }
}
