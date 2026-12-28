package com.example.ui

import android.app.Application
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.VelaAiService
import com.example.control.ActionOutcome
import com.example.control.AutomationStatus
import com.example.control.CommandRouter
import com.example.control.DeviceActionExecutor
import com.example.control.NavAction
import com.example.control.RouteResult
import com.example.control.UiAutomationRunner
import com.example.control.VelaAccessibilityService
import com.example.data.AssistantPreferences
import com.example.data.AssistantPreferencesStore
import com.example.data.CommandHistoryEntity
import com.example.data.CommandSource
import com.example.data.CommandStatus
import com.example.data.ContactAliasEntity
import com.example.data.RoutineAction
import com.example.data.RoutineActionsCodec
import com.example.data.RoutineEntity
import com.example.data.VelaDatabase
import com.example.data.VelaRepository
import com.example.data.WakeWordEntity
import com.example.voice.NetworkMonitor
import com.example.voice.SpeechCallbacks
import com.example.voice.SpeechRecognitionManager
import com.example.voice.TtsSpeaker
import com.example.voice.WakeEventBus
import com.example.voice.WakeMatch
import com.example.voice.WakeWordDetector
import com.example.voice.WakeWordForegroundService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "AssistantViewModel"

data class ExecutedStep(
    val title: String,
    val status: CommandStatus
)

sealed interface VoiceUiState {
    data object Idle : VoiceUiState
    data class WakeStandby(val activePhrase: String) : VoiceUiState
    data class Listening(val partialTranscript: String, val rmsDb: Float) : VoiceUiState
    data class Processing(val transcript: String, val isAi: Boolean, val statusText: String = "Thinking…") : VoiceUiState
    data class StreamingAi(val transcript: String, val text: String) : VoiceUiState
    data class Executed(
        val transcript: String,
        val title: String,
        val detail: String,
        val source: CommandSource,
        val needsAccessibility: Boolean = false,
        val steps: List<ExecutedStep> = emptyList()
    ) : VoiceUiState
    data class Error(
        val message: String,
        val needsMicPermission: Boolean = false
    ) : VoiceUiState
}

enum class HistoryFilter(val label: String) {
    ALL("All"),
    OFFLINE("Offline"),
    ROUTINES("Routines"),
    AI("AI")
}

sealed interface UiEvent {
    data class Snackbar(val message: String) : UiEvent
    data object RequestMicPermission : UiEvent
    data object RequestNotificationPermission : UiEvent
    data class SwitchTab(val tab: VelaTab) : UiEvent
    data object OpenSettings : UiEvent
}

class AssistantViewModel(application: Application) : AndroidViewModel(application) {

    private val database = VelaDatabase.getInstance(application)
    private val preferencesStore = AssistantPreferencesStore(application)
    val repository = VelaRepository(database, preferencesStore)

    private val speechManager = SpeechRecognitionManager(application)
    private val ttsSpeaker = TtsSpeaker(application)
    private val networkMonitor = NetworkMonitor(application)
    private val actionExecutor = DeviceActionExecutor(application)
    private val commandRouter = CommandRouter(actionExecutor)
    private val aiService = VelaAiService()

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
    val isSpeaking: StateFlow<Boolean> = ttsSpeaker.isSpeaking
    val isTorchOn: StateFlow<Boolean> = actionExecutor.isTorchOn
    val mediaVolumePercent: StateFlow<Int> = actionExecutor.mediaVolumePercent
    val isAccessibilityConnected: StateFlow<Boolean> = VelaAccessibilityService.isConnected
    val isWakeServiceRunning: StateFlow<Boolean> = WakeEventBus.isServiceRunning
    val automationStatus: StateFlow<AutomationStatus> = UiAutomationRunner.status

    val preferences: StateFlow<AssistantPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, AssistantPreferences())

    val wakeWords: StateFlow<List<WakeWordEntity>> = repository.wakeWords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val routines: StateFlow<List<RoutineEntity>> = repository.routines
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val contactAliases: StateFlow<List<ContactAliasEntity>> = repository.contactAliases
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<CommandHistoryEntity>> = repository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _voiceState = MutableStateFlow<VoiceUiState>(VoiceUiState.Idle)
    val voiceState: StateFlow<VoiceUiState> = _voiceState.asStateFlow()

    private val _wakeTestResult = MutableStateFlow<String?>(null)
    val wakeTestResult: StateFlow<String?> = _wakeTestResult.asStateFlow()

    private val _hasMicPermission = MutableStateFlow(false)
    val hasMicPermission: StateFlow<Boolean> = _hasMicPermission.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var activeAiJob: Job? = null
    private var inAppWakeLoop = false
    private var lastWakeTimestamp = 0L

    init {
        viewModelScope.launch {
            WakeEventBus.wakeEvents.collect { match ->
                onWakeDetected(match)
            }
        }
    }

    fun updateMicPermission(granted: Boolean) {
        _hasMicPermission.value = granted
    }

    fun refreshDeviceState() {
        actionExecutor.refreshVolume()
    }

    fun handleIncomingWakeIntent(phrase: String?, trailingCommand: String?) {
        if (phrase.isNullOrBlank()) return
        pulseHaptic()
        if (!trailingCommand.isNullOrBlank()) {
            submitCommand(trailingCommand)
        } else {
            startSingleCommandListening()
        }
    }

    fun onOrbTapped() {
        when (_voiceState.value) {
            is VoiceUiState.Listening -> {
                speechManager.stop()
                _voiceState.value = VoiceUiState.Idle
            }
            is VoiceUiState.Processing, is VoiceUiState.StreamingAi -> {
                activeAiJob?.cancel()
                ttsSpeaker.stop()
                _voiceState.value = VoiceUiState.Idle
            }
            else -> {
                if (isSpeaking.value) {
                    ttsSpeaker.stop()
                    return
                }
                if (!_hasMicPermission.value) {
                    _events.tryEmit(UiEvent.RequestMicPermission)
                    return
                }
                startSingleCommandListening()
            }
        }
    }

    fun startSingleCommandListening() {
        if (!_hasMicPermission.value) {
            _voiceState.value = VoiceUiState.Error(
                message = "Allow microphone access so Vela can hear your commands.",
                needsMicPermission = true
            )
            _events.tryEmit(UiEvent.RequestMicPermission)
            return
        }
        activeAiJob?.cancel()
        ttsSpeaker.stop()
        inAppWakeLoop = false
        pulseHaptic()

        val prefs = preferences.value
        val preferOffline = prefs.preferOfflineSpeech || !isOnline.value

        _voiceState.value = VoiceUiState.Listening(partialTranscript = "", rmsDb = 0f)

        speechManager.start(
            preferOffline = preferOffline,
            callbacks = object : SpeechCallbacks {
                override fun onReady() {
                    _voiceState.value = VoiceUiState.Listening(partialTranscript = "", rmsDb = 0f)
                }

                override fun onRmsChanged(rmsDb: Float) {
                    val current = _voiceState.value
                    if (current is VoiceUiState.Listening) {
                        _voiceState.value = current.copy(rmsDb = rmsDb)
                    }
                }

                override fun onPartialTranscript(text: String) {
                    val current = _voiceState.value
                    if (current is VoiceUiState.Listening) {
                        _voiceState.value = current.copy(partialTranscript = text)
                    }
                }

                override fun onFinalTranscript(text: String) {
                    // Strip leading wake phrase if the user spoke "Hey Vela ..." directly
                    val match = WakeWordDetector.detect(
                        transcript = text,
                        wakeWords = wakeWords.value,
                        sensitivity = preferences.value.wakeSensitivity
                    )
                    if (match != null && match.trailingCommand.isNotBlank()) {
                        viewModelScope.launch { repository.incrementWakeMatchCount(match.wakeWord.id) }
                        submitCommand(match.trailingCommand)
                    } else if (match != null && match.trailingCommand.isBlank()) {
                        viewModelScope.launch { repository.incrementWakeMatchCount(match.wakeWord.id) }
                        _voiceState.value = VoiceUiState.Executed(
                            transcript = text,
                            title = "Heard \"${match.wakeWord.phrase}\"",
                            detail = "Tap the orb or say your command next.",
                            source = CommandSource.WAKE_TRIGGER
                        )
                    } else {
                        submitCommand(text)
                    }
                }

                override fun onError(code: Int, message: String, recoverable: Boolean) {
                    val needsMic = code == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                    _voiceState.value = VoiceUiState.Error(
                        message = message,
                        needsMicPermission = needsMic
                    )
                }
            }
        )
    }

    fun submitCommand(rawInput: String) {
        val text = rawInput.trim()
        if (text.isBlank()) return
        activeAiJob?.cancel()
        ttsSpeaker.stop()

        viewModelScope.launch {
            val enabledRoutines = repository.getEnabledRoutines()
            val aliases = repository.getContactAliasesOnce()
            val prefs = preferences.value
            val aiReady = prefs.onlineAiEnabled && isOnline.value

            when (val result = commandRouter.route(text, enabledRoutines, aiReady, aliases)) {
                is RouteResult.RunRoutine -> executeRoutine(text, result.routine)
                is RouteResult.AutoMessage -> executeAutoMessage(text, result)
                is RouteResult.ExecuteAppCommand -> executeAppCommand(text, result.commandCode, result.label)
                is RouteResult.ExecuteLocalBatch -> handleLocalBatch(text, result.actions)
                is RouteResult.SendToSmartAgent -> runSmartCommandAgent(text, result.prompt, aliases)
                is RouteResult.OfflineFallback -> {
                    val reason = if (!prefs.onlineAiEnabled) {
                        "Online AI is turned off in Settings. Turn it on for natural multi-step control, or try offline commands like 'open messenger and message sister hii didi'."
                    } else {
                        "You're offline right now. Single and chained phone commands, auto-messaging, routines, and wake words still work instantly."
                    }
                    _voiceState.value = VoiceUiState.Executed(
                        transcript = text,
                        title = if (!prefs.onlineAiEnabled) "Online AI paused" else "Offline mode",
                        detail = reason,
                        source = CommandSource.OFFLINE_NOTICE
                    )
                    speakIfEnabled(reason)
                    repository.recordCommand(text, CommandSource.OFFLINE_NOTICE, reason, CommandStatus.SUCCESS)
                }
            }
        }
    }

    private suspend fun executeAutoMessage(transcript: String, request: RouteResult.AutoMessage) {
        pulseHaptic()
        val outcome = actionExecutor.autoMessageApp(
            rawApp = request.app,
            contactName = request.contactName,
            phoneNumber = request.phoneNumber,
            message = request.message,
            autoSend = preferences.value.autoSendMessages
        )
        val steps = buildList {
            add(ExecutedStep("Open ${request.app.replaceFirstChar { it.uppercase() }}", outcome.status))
            if (request.contactName.isNotBlank()) {
                add(ExecutedStep("Find ${request.contactName}", outcome.status))
            }
            if (request.message.isNotBlank()) {
                val verb = if (preferences.value.autoSendMessages && !outcome.needsAccessibility) "Type & Send" else "Type"
                add(ExecutedStep("$verb \"${request.message}\"", outcome.status))
            }
        }
        _voiceState.value = VoiceUiState.Executed(
            transcript = transcript,
            title = outcome.title,
            detail = outcome.detail,
            source = CommandSource.LOCAL_COMMAND,
            needsAccessibility = outcome.needsAccessibility,
            steps = steps
        )
        speakIfEnabled(outcome.spokenReply)
        repository.recordCommand(transcript, CommandSource.LOCAL_COMMAND, outcome.title, outcome.status)
    }

    private suspend fun executeAppCommand(transcript: String, code: String, label: String) {
        pulseHaptic()
        when (code) {
            "APP_TAB_LISTEN" -> _events.tryEmit(UiEvent.SwitchTab(VelaTab.LISTEN))
            "APP_TAB_CONTROLS" -> _events.tryEmit(UiEvent.SwitchTab(VelaTab.CONTROLS))
            "APP_TAB_WAKE" -> _events.tryEmit(UiEvent.SwitchTab(VelaTab.WAKE))
            "APP_TAB_HISTORY" -> _events.tryEmit(UiEvent.SwitchTab(VelaTab.HISTORY))
            "APP_OPEN_SETTINGS" -> _events.tryEmit(UiEvent.OpenSettings)
            "APP_TOGGLE_WAKE_ON" -> toggleContinuousWake(true)
            "APP_TOGGLE_WAKE_OFF" -> toggleContinuousWake(false)
        }
        _voiceState.value = VoiceUiState.Executed(
            transcript = transcript,
            title = label,
            detail = "Executed inside Vela.",
            source = CommandSource.LOCAL_COMMAND,
            steps = listOf(ExecutedStep(label, CommandStatus.SUCCESS))
        )
        speakIfEnabled(label)
        repository.recordCommand(transcript, CommandSource.LOCAL_COMMAND, label, CommandStatus.SUCCESS)
    }

    private fun runSmartCommandAgent(
        transcript: String,
        prompt: String,
        aliases: List<ContactAliasEntity>
    ) {
        activeAiJob?.cancel()
        _voiceState.value = VoiceUiState.Processing(
            transcript = transcript,
            isAi = true,
            statusText = "Understanding command…"
        )

        activeAiJob = viewModelScope.launch {
            try {
                val aliasesHint = aliases.joinToString("; ") {
                    "${it.alias} -> ${it.contactName} (app: ${it.preferredApp})"
                }
                val plan = aiService.planCommand(prompt, contactAliasesHint = aliasesHint) { stage ->
                    _voiceState.value = VoiceUiState.Processing(
                        transcript = transcript,
                        isAi = true,
                        statusText = stage
                    )
                }

                val steps = mutableListOf<ExecutedStep>()
                var anyNeedsAccessibility = false

                for (planned in plan.actions) {
                    val outcome = if (planned.action == "AUTO_MESSAGE_APP") {
                        val parts = planned.param.split('|', limit = 3)
                        val app = parts.getOrNull(0)?.trim().orEmpty().ifBlank { "messenger" }
                        val rawContact = parts.getOrNull(1)?.trim().orEmpty()
                        val msg = parts.getOrNull(2)?.trim().orEmpty()
                        val matchedAlias = aliases.firstOrNull {
                            it.alias.equals(rawContact, ignoreCase = true) ||
                                it.contactName.equals(rawContact, ignoreCase = true)
                        }
                        actionExecutor.autoMessageApp(
                            rawApp = app,
                            contactName = matchedAlias?.contactName ?: rawContact,
                            phoneNumber = matchedAlias?.phoneNumber.orEmpty(),
                            message = msg,
                            autoSend = preferences.value.autoSendMessages
                        )
                    } else if (planned.action.startsWith("APP_")) {
                        when (planned.action) {
                            "APP_TAB_LISTEN" -> {
                                _events.tryEmit(UiEvent.SwitchTab(VelaTab.LISTEN))
                                ActionOutcome("Opened Listen", "Switched tab.", "")
                            }
                            "APP_TAB_CONTROLS" -> {
                                _events.tryEmit(UiEvent.SwitchTab(VelaTab.CONTROLS))
                                ActionOutcome("Opened Controls", "Switched tab.", "")
                            }
                            "APP_TAB_WAKE" -> {
                                _events.tryEmit(UiEvent.SwitchTab(VelaTab.WAKE))
                                ActionOutcome("Opened Wake & Routines", "Switched tab.", "")
                            }
                            "APP_TAB_HISTORY" -> {
                                _events.tryEmit(UiEvent.SwitchTab(VelaTab.HISTORY))
                                ActionOutcome("Opened History", "Switched tab.", "")
                            }
                            "APP_OPEN_SETTINGS" -> {
                                _events.tryEmit(UiEvent.OpenSettings)
                                ActionOutcome("Opened Settings", "Presented assistant settings.", "")
                            }
                            "APP_TOGGLE_WAKE_ON" -> {
                                toggleContinuousWake(true)
                                ActionOutcome("Background wake on", "Started listening service.", "")
                            }
                            "APP_TOGGLE_WAKE_OFF" -> {
                                toggleContinuousWake(false)
                                ActionOutcome("Background wake paused", "Stopped listening service.", "")
                            }
                            else -> ActionOutcome("Done", "", "")
                        }
                    } else {
                        actionExecutor.executePlannedAction(planned.action, planned.param)
                    }

                    steps.add(ExecutedStep(outcome.title, outcome.status))
                    if (outcome.needsAccessibility) anyNeedsAccessibility = true
                    if (plan.actions.size > 1) delay(220L)
                }

                pulseHaptic()
                val title = if (steps.isNotEmpty()) {
                    "Executed ${steps.size} action${if (steps.size == 1) "" else "s"}"
                } else {
                    "Vela AI"
                }
                val historySummary = if (steps.isNotEmpty()) {
                    "${steps.joinToString(" • ") { it.title }} — ${plan.reply}"
                } else {
                    plan.reply
                }
                val overallStatus = if (anyNeedsAccessibility) CommandStatus.NEEDS_SETUP else CommandStatus.SUCCESS

                _voiceState.value = VoiceUiState.Executed(
                    transcript = transcript,
                    title = title,
                    detail = plan.reply,
                    source = CommandSource.ONLINE_AI,
                    needsAccessibility = anyNeedsAccessibility,
                    steps = steps
                )
                speakIfEnabled(plan.reply)
                repository.recordCommand(
                    transcript = transcript,
                    source = CommandSource.ONLINE_AI,
                    responseSummary = historySummary,
                    status = overallStatus
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Smart command planner timed out", e)
                val msg = "Command planning timed out. Check connection and try again."
                _voiceState.value = VoiceUiState.Error(msg)
                repository.recordCommand(transcript, CommandSource.ONLINE_AI, msg, CommandStatus.ERROR)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart command planner failed", e)
                val msg = e.localizedMessage ?: "Couldn't reach AI command planner right now."
                _voiceState.value = VoiceUiState.Error(msg)
                repository.recordCommand(transcript, CommandSource.ONLINE_AI, msg, CommandStatus.ERROR)
            }
        }
    }

    private suspend fun executeRoutine(transcript: String, routine: RoutineEntity) {
        val actions = RoutineActionsCodec.decode(routine.actionsJson)
        if (actions.isEmpty()) {
            _voiceState.value = VoiceUiState.Error("Routine '${routine.name}' has no actions yet.")
            return
        }
        var anyNeedsAccessibility = false
        var lastError: String? = null
        val executedSteps = mutableListOf<ExecutedStep>()

        for (action in actions) {
            val outcome = actionExecutor.executeRoutineAction(action)
            executedSteps.add(ExecutedStep(outcome.title, outcome.status))
            if (outcome.needsAccessibility) anyNeedsAccessibility = true
            if (outcome.status == CommandStatus.ERROR) lastError = outcome.detail
            delay(180L)
        }

        repository.markRoutineRun(routine.id)
        pulseHaptic()

        val summaryText = executedSteps.joinToString(" • ") { it.title }
        val status = when {
            anyNeedsAccessibility -> CommandStatus.NEEDS_SETUP
            lastError != null -> CommandStatus.ERROR
            else -> CommandStatus.SUCCESS
        }
        _voiceState.value = VoiceUiState.Executed(
            transcript = transcript,
            title = "Routine: ${routine.name}",
            detail = routine.spokenConfirmation.ifBlank { summaryText },
            source = CommandSource.ROUTINE,
            needsAccessibility = anyNeedsAccessibility,
            steps = executedSteps
        )
        speakIfEnabled(routine.spokenConfirmation.ifBlank { summaryText })
        repository.recordCommand(transcript, CommandSource.ROUTINE, summaryText, status)
        _events.tryEmit(UiEvent.Snackbar("Ran ${routine.name}"))
    }

    private suspend fun handleLocalBatch(
        transcript: String,
        batch: List<Pair<String, ActionOutcome>>
    ) {
        pulseHaptic()
        val steps = batch.map { (_, outcome) -> ExecutedStep(outcome.title, outcome.status) }
        val anyNeedsAccessibility = batch.any { it.second.needsAccessibility }
        val first = batch.first().second
        val isSingle = batch.size == 1

        val title = if (isSingle) first.title else "Executed ${batch.size} offline actions"
        val detail = if (isSingle) first.detail else steps.joinToString(" • ") { it.title }
        val spoken = if (isSingle) first.spokenReply else steps.joinToString(", then ") { it.title }
        val status = when {
            anyNeedsAccessibility -> CommandStatus.NEEDS_SETUP
            batch.any { it.second.status == CommandStatus.ERROR } -> CommandStatus.ERROR
            else -> CommandStatus.SUCCESS
        }

        _voiceState.value = VoiceUiState.Executed(
            transcript = transcript,
            title = title,
            detail = detail,
            source = CommandSource.LOCAL_COMMAND,
            needsAccessibility = anyNeedsAccessibility,
            steps = steps
        )
        speakIfEnabled(spoken)
        repository.recordCommand(transcript, CommandSource.LOCAL_COMMAND, detail, status)
    }

    // --- Direct Control Tap Handlers ---

    fun toggleFlashlight() = runDirectControl("Toggle flashlight") {
        actionExecutor.setFlashlight(!isTorchOn.value)
    }

    fun setVolumePercent(percent: Int) = runDirectControl("Volume $percent%") {
        actionExecutor.setVolumePercent(percent)
    }

    fun adjustVolume(up: Boolean) = runDirectControl(if (up) "Volume up" else "Volume down") {
        actionExecutor.adjustVolume(up)
    }

    fun mediaControl(keyCode: Int, label: String) = runDirectControl(label) {
        actionExecutor.sendMediaKey(keyCode, label)
    }

    fun runNavAction(action: NavAction, label: String) = runDirectControl(label) {
        actionExecutor.performNav(action, label)
    }

    fun openAppShortcut(appName: String) = runDirectControl("Open $appName") {
        actionExecutor.openApp(appName)
    }

    fun openDialer(number: String? = null) = runDirectControl(
        if (number.isNullOrBlank()) "Open dialer" else "Call $number"
    ) { actionExecutor.openDialer(number) }

    fun openMessageDraft(recipient: String? = null, body: String? = null) = runDirectControl("Message draft") {
        actionExecutor.openMessageDraft(recipient, body)
    }

    fun quickAlarm(hour: Int, minute: Int, label: String = "Vela Alarm") =
        runDirectControl("Alarm ${String.format("%02d:%02d", hour, minute)}") {
            actionExecutor.setAlarm(hour, minute, label)
        }

    fun quickTimer(seconds: Int, label: String = "Vela Timer") =
        runDirectControl("Timer ${seconds / 60}m") {
            actionExecutor.setTimer(seconds, label)
        }

    fun openSettingsPanel(kind: String) = runDirectControl("Open $kind settings") {
        actionExecutor.openSettingsPanel(kind)
    }

    fun openAccessibilitySettings() {
        actionExecutor.openAccessibilitySettings()
    }

    private fun runDirectControl(label: String, block: () -> ActionOutcome) {
        viewModelScope.launch {
            val outcome = block()
            pulseHaptic()
            repository.recordCommand(label, CommandSource.LOCAL_COMMAND, outcome.title, outcome.status)
            _events.tryEmit(UiEvent.Snackbar(outcome.title))
            if (outcome.needsAccessibility) {
                _voiceState.value = VoiceUiState.Executed(
                    transcript = label,
                    title = outcome.title,
                    detail = outcome.detail,
                    source = CommandSource.LOCAL_COMMAND,
                    needsAccessibility = true
                )
            }
        }
    }

    // --- Wake Words & Background Listening ---

    fun addWakeWord(phrase: String) {
        val cleaned = phrase.trim()
        if (cleaned.length < 2) {
            _events.tryEmit(UiEvent.Snackbar("Enter at least 2 characters for a wake phrase."))
            return
        }
        viewModelScope.launch {
            repository.addWakeWord(cleaned)
            _events.tryEmit(UiEvent.Snackbar("Added wake word \"$cleaned\""))
        }
    }

    fun toggleWakeWord(id: Long, enabled: Boolean) {
        viewModelScope.launch { repository.setWakeWordEnabled(id, enabled) }
    }

    fun deleteWakeWord(id: Long) {
        viewModelScope.launch {
            repository.deleteWakeWord(id)
            _events.tryEmit(UiEvent.Snackbar("Wake word removed"))
        }
    }

    fun testWakePhrase(sampleTranscript: String) {
        val match = WakeWordDetector.detect(
            transcript = sampleTranscript,
            wakeWords = wakeWords.value,
            sensitivity = preferences.value.wakeSensitivity
        )
        _wakeTestResult.value = if (match != null) {
            val trailing = if (match.trailingCommand.isNotBlank()) " → command: \"${match.trailingCommand}\"" else ""
            "Matched \"${match.wakeWord.phrase}\" (${(match.score * 100).toInt()}% confidence)$trailing"
        } else {
            "No enabled wake word matched \"$sampleTranscript\" at current sensitivity."
        }
    }

    fun clearWakeTestResult() {
        _wakeTestResult.value = null
    }

    fun toggleContinuousWake(enabled: Boolean) {
        if (enabled && !_hasMicPermission.value) {
            _events.tryEmit(UiEvent.RequestMicPermission)
            return
        }
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            _events.tryEmit(UiEvent.RequestNotificationPermission)
        }
        viewModelScope.launch {
            repository.setContinuousWakeEnabled(enabled)
            val ctx = getApplication<Application>()
            if (enabled) {
                runCatching { WakeWordForegroundService.start(ctx) }
                    .onSuccess {
                        val phrase = wakeWords.value.firstOrNull { it.isEnabled }?.phrase ?: "Hey Vela"
                        _voiceState.value = VoiceUiState.WakeStandby(phrase)
                        _events.tryEmit(UiEvent.Snackbar("Background wake-word listening enabled"))
                    }
                    .onFailure {
                        Log.e(TAG, "Unable to start foreground service", it)
                        repository.setContinuousWakeEnabled(false)
                        _events.tryEmit(UiEvent.Snackbar("Could not start background mic service on this device."))
                    }
            } else {
                WakeWordForegroundService.stop(ctx)
                if (_voiceState.value is VoiceUiState.WakeStandby) {
                    _voiceState.value = VoiceUiState.Idle
                }
                _events.tryEmit(UiEvent.Snackbar("Background listening paused"))
            }
        }
    }

    private fun onWakeDetected(match: WakeMatch) {
        val now = System.currentTimeMillis()
        if (now - lastWakeTimestamp < 1500L) return
        lastWakeTimestamp = now
        pulseHaptic()
        viewModelScope.launch {
            repository.incrementWakeMatchCount(match.wakeWord.id)
            repository.recordCommand(
                transcript = match.matchedSpan,
                source = CommandSource.WAKE_TRIGGER,
                responseSummary = "Triggered wake word \"${match.wakeWord.phrase}\"",
                status = CommandStatus.SUCCESS
            )
        }
        if (match.trailingCommand.isNotBlank()) {
            submitCommand(match.trailingCommand)
        } else {
            _voiceState.value = VoiceUiState.WakeStandby(match.wakeWord.phrase)
        }
    }

    // --- Routines ---

    fun saveRoutine(
        id: Long,
        name: String,
        triggerPhrase: String,
        actions: List<RoutineAction>,
        spokenConfirmation: String
    ) {
        if (name.isBlank() || triggerPhrase.isBlank() || actions.isEmpty()) {
            _events.tryEmit(UiEvent.Snackbar("Add a name, trigger phrase, and at least one action."))
            return
        }
        viewModelScope.launch {
            repository.saveRoutine(
                RoutineEntity(
                    id = id,
                    name = name.trim(),
                    triggerPhrase = triggerPhrase.trim(),
                    isEnabled = true,
                    actionsJson = RoutineActionsCodec.encode(actions),
                    spokenConfirmation = spokenConfirmation.trim().ifBlank { "${name.trim()} complete." }
                )
            )
            _events.tryEmit(UiEvent.Snackbar("Saved routine \"${name.trim()}\""))
        }
    }

    fun toggleRoutine(id: Long, enabled: Boolean) {
        viewModelScope.launch { repository.setRoutineEnabled(id, enabled) }
    }

    fun runRoutineNow(routine: RoutineEntity) {
        viewModelScope.launch { executeRoutine(routine.triggerPhrase, routine) }
    }

    fun deleteRoutine(id: Long) {
        viewModelScope.launch {
            repository.deleteRoutine(id)
            _events.tryEmit(UiEvent.Snackbar("Routine deleted"))
        }
    }

    // --- History ---

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteHistoryItem(id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _events.tryEmit(UiEvent.Snackbar("History cleared"))
        }
    }

    // --- Speech & Preferences ---

    fun speakText(text: String) {
        ttsSpeaker.speak(text, preferences.value.speechRate)
    }

    fun stopSpeaking() {
        ttsSpeaker.stop()
    }

    private fun speakIfEnabled(text: String) {
        if (preferences.value.ttsEnabled) {
            ttsSpeaker.speak(text, preferences.value.speechRate)
        }
    }

    fun setOnlineAiEnabled(enabled: Boolean) = viewModelScope.launch { repository.setOnlineAiEnabled(enabled) }
    fun setPreferOfflineSpeech(prefer: Boolean) = viewModelScope.launch { repository.setPreferOfflineSpeech(prefer) }
    fun setTtsEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.setTtsEnabled(enabled)
        if (!enabled) ttsSpeaker.stop()
    }
    fun setSpeechRate(rate: Float) = viewModelScope.launch { repository.setSpeechRate(rate) }
    fun setWakeSensitivity(sensitivity: Float) = viewModelScope.launch { repository.setWakeSensitivity(sensitivity) }
    // --- Contact Aliases ---

    fun saveContactAlias(alias: String, contactName: String, phoneNumber: String, preferredApp: String) {
        val cleanAlias = alias.trim().lowercase()
        val cleanName = contactName.trim()
        if (cleanAlias.isBlank() || cleanName.isBlank()) {
            _events.tryEmit(UiEvent.Snackbar("Enter both an alias (e.g. sister) and contact name."))
            return
        }
        viewModelScope.launch {
            repository.saveContactAlias(
                ContactAliasEntity(
                    alias = cleanAlias,
                    contactName = cleanName,
                    phoneNumber = phoneNumber.trim(),
                    preferredApp = preferredApp.trim().lowercase().ifBlank { "messenger" }
                )
            )
            _events.tryEmit(UiEvent.Snackbar("Saved \"$cleanAlias\" → $cleanName"))
        }
    }

    fun deleteContactAlias(id: Long) {
        viewModelScope.launch {
            repository.deleteContactAlias(id)
            _events.tryEmit(UiEvent.Snackbar("Contact alias removed"))
        }
    }

    fun setAutoSendMessages(enabled: Boolean) = viewModelScope.launch { repository.setAutoSendMessages(enabled) }
    fun setRunInBackground(enabled: Boolean) = viewModelScope.launch { repository.setRunInBackground(enabled) }
    fun cancelAutomation() = UiAutomationRunner.cancelTask()

    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch { repository.setHapticsEnabled(enabled) }
    fun dismissSetupBanner() = viewModelScope.launch { repository.setSetupBannerDismissed(true) }

    fun submitCopiedFeedback() {
        _events.tryEmit(UiEvent.Snackbar("Copied reply to clipboard"))
    }

    private fun pulseHaptic() {
        if (!preferences.value.hapticsEnabled) return
        val ctx = getApplication<Application>()
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Vibrator::class.java)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(24L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    override fun onCleared() {
        activeAiJob?.cancel()
        speechManager.destroy()
        ttsSpeaker.shutdown()
        networkMonitor.release()
        actionExecutor.release()
        super.onCleared()
    }
}
