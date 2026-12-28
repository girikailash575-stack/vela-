package com.example.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.VelaAiService
import com.example.control.CommandRouter
import com.example.control.DeviceActionExecutor
import com.example.control.RouteResult
import com.example.control.UiAutomationRunner
import com.example.data.AssistantPreferencesStore
import com.example.data.CommandSource
import com.example.data.CommandStatus
import com.example.data.RoutineActionsCodec
import com.example.data.VelaDatabase
import com.example.data.VelaRepository
import com.example.data.WakeWordEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "WakeWordFgs"
private const val CHANNEL_ID = "vela_wake_listener"
private const val NOTIFICATION_ID = 4108
const val ACTION_STOP_WAKE_SERVICE = "com.example.action.STOP_WAKE_SERVICE"

object WakeEventBus {
    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _wakeEvents = MutableSharedFlow<WakeMatch>(extraBufferCapacity = 8)
    val wakeEvents: SharedFlow<WakeMatch> = _wakeEvents.asSharedFlow()

    internal fun setRunning(running: Boolean) {
        _isServiceRunning.value = running
    }

    internal fun emitWake(match: WakeMatch) {
        _wakeEvents.tryEmit(match)
    }
}

/**
 * Compliant Android 14+ microphone foreground service that keeps custom wake-word
 * listening active in the background AND executes multi-step voice commands directly
 * in the background (with live notification progress) without stealing screen focus.
 */
class WakeWordForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var speechManager: SpeechRecognitionManager
    private lateinit var actionExecutor: DeviceActionExecutor
    private lateinit var commandRouter: CommandRouter
    private lateinit var repository: VelaRepository
    private lateinit var networkMonitor: NetworkMonitor
    private lateinit var ttsSpeaker: TtsSpeaker
    private val aiService = VelaAiService()

    @Volatile
    private var enabledWakeWords: List<WakeWordEntity> = emptyList()

    @Volatile
    private var sensitivity: Float = 0.65f

    @Volatile
    private var preferOffline: Boolean = true

    @Volatile
    private var runInBackground: Boolean = true

    @Volatile
    private var autoSendMessages: Boolean = true

    @Volatile
    private var onlineAiEnabled: Boolean = true

    @Volatile
    private var ttsEnabled: Boolean = true

    @Volatile
    private var speechRate: Float = 1.0f

    @Volatile
    private var activeLoop = false

    private var lastTriggerAt = 0L
    private var currentNotificationText: String = ""

    override fun onCreate() {
        super.onCreate()
        speechManager = SpeechRecognitionManager(this)
        actionExecutor = DeviceActionExecutor(this)
        commandRouter = CommandRouter(actionExecutor)
        repository = VelaRepository(
            VelaDatabase.getInstance(applicationContext),
            AssistantPreferencesStore(applicationContext)
        )
        networkMonitor = NetworkMonitor(this)
        ttsSpeaker = TtsSpeaker(this)
        currentNotificationText = getString(R.string.wake_service_notification_text)
        createNotificationChannel()
        observeConfig()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_WAKE_SERVICE) {
            serviceScope.launch {
                AssistantPreferencesStore(applicationContext).setContinuousWakeEnabled(false)
                stopSelf()
            }
            return START_NOT_STICKY
        }

        val notification = buildNotification(currentNotificationText)
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure { e ->
            Log.e(TAG, "Unable to enter microphone foreground service", e)
            stopSelf()
        }.isSuccess

        if (!started) return START_NOT_STICKY

        WakeEventBus.setRunning(true)
        if (!activeLoop) {
            activeLoop = true
            startListenCycle()
        }
        return START_STICKY
    }

    private fun observeConfig() {
        serviceScope.launch {
            repository.wakeWords.collect { list ->
                enabledWakeWords = list.filter { it.isEnabled }
            }
        }
        serviceScope.launch {
            repository.preferences.collect { p ->
                sensitivity = p.wakeSensitivity
                preferOffline = p.preferOfflineSpeech
                runInBackground = p.runInBackground
                autoSendMessages = p.autoSendMessages
                onlineAiEnabled = p.onlineAiEnabled
                ttsEnabled = p.ttsEnabled
                speechRate = p.speechRate
            }
        }
        // Mirror active Accessibility UI automation step progress in the persistent notification
        serviceScope.launch {
            UiAutomationRunner.status.collect { st ->
                if (st.summary.isNotBlank()) {
                    updateNotification(st.summary)
                    if (!st.isActive) {
                        delay(4500L)
                        if (!UiAutomationRunner.hasActiveTask()) {
                            updateNotification(getString(R.string.wake_service_notification_text))
                        }
                    }
                }
            }
        }
    }

    private fun startListenCycle() {
        if (!activeLoop) return
        speechManager.start(
            preferOffline = preferOffline,
            callbacks = object : SpeechCallbacks {
                override fun onReady() = Unit
                override fun onRmsChanged(rmsDb: Float) = Unit

                override fun onPartialTranscript(text: String) {
                    checkForWake(text)
                }

                override fun onFinalTranscript(text: String) {
                    checkForWake(text)
                    scheduleRestart(delayMs = 450L)
                }

                override fun onError(code: Int, message: String, recoverable: Boolean) {
                    if (!recoverable) {
                        Log.w(TAG, "Stopping wake service on non-recoverable error: $message")
                        stopSelf()
                    } else {
                        scheduleRestart(delayMs = 950L)
                    }
                }
            }
        )
    }

    private fun checkForWake(text: String) {
        val now = System.currentTimeMillis()
        if (now - lastTriggerAt < 2500L) return

        val match = WakeWordDetector.detect(
            transcript = text,
            wakeWords = enabledWakeWords,
            sensitivity = sensitivity
        ) ?: return

        lastTriggerAt = now
        WakeEventBus.emitWake(match)
        speechManager.stop()

        if (runInBackground && match.trailingCommand.isNotBlank()) {
            // Execute directly in the background over whichever app is currently open!
            serviceScope.launch {
                repository.incrementWakeMatchCount(match.wakeWord.id)
                executeBackgroundCommand(match.trailingCommand)
            }
            scheduleRestart(delayMs = 3200L)
        } else {
            // Bring Vela into focus when no trailing command was given or background mode is off
            runCatching {
                val launchIntent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(EXTRA_WAKE_PHRASE, match.wakeWord.phrase)
                    if (match.trailingCommand.isNotBlank()) {
                        putExtra(EXTRA_WAKE_COMMAND, match.trailingCommand)
                    }
                }
                startActivity(launchIntent)
            }.onFailure {
                Log.w(TAG, "Could not launch MainActivity on wake phrase", it)
            }
            scheduleRestart(delayMs = 2600L)
        }
    }

    private suspend fun executeBackgroundCommand(command: String) {
        updateNotification("Running: \"$command\"")
        val routines = repository.getEnabledRoutines()
        val aliases = repository.getContactAliasesOnce()
        val aiReady = onlineAiEnabled && networkMonitor.isOnline.value

        when (val result = commandRouter.route(command, routines, aiReady, aliases)) {
            is RouteResult.AutoMessage -> {
                val outcome = actionExecutor.autoMessageApp(
                    rawApp = result.app,
                    contactName = result.contactName,
                    phoneNumber = result.phoneNumber,
                    message = result.message,
                    autoSend = autoSendMessages
                )
                updateNotification(outcome.title)
                if (ttsEnabled) ttsSpeaker.speak(outcome.spokenReply, speechRate)
                repository.recordCommand(command, CommandSource.LOCAL_COMMAND, outcome.title, outcome.status)
            }

            is RouteResult.ExecuteLocalBatch -> {
                val titles = result.actions.map { (_, out) -> out.title }
                val summary = titles.joinToString(" • ")
                updateNotification(summary)
                if (ttsEnabled) ttsSpeaker.speak(titles.joinToString(", then "), speechRate)
                repository.recordCommand(command, CommandSource.LOCAL_COMMAND, summary, CommandStatus.SUCCESS)
            }

            is RouteResult.RunRoutine -> {
                val actions = RoutineActionsCodec.decode(result.routine.actionsJson)
                val titles = mutableListOf<String>()
                for (a in actions) {
                    titles.add(actionExecutor.executeRoutineAction(a).title)
                    delay(180L)
                }
                repository.markRoutineRun(result.routine.id)
                val summary = titles.joinToString(" • ")
                updateNotification("Routine: ${result.routine.name}")
                if (ttsEnabled) ttsSpeaker.speak(result.routine.spokenConfirmation.ifBlank { summary }, speechRate)
                repository.recordCommand(command, CommandSource.ROUTINE, summary, CommandStatus.SUCCESS)
            }

            is RouteResult.SendToSmartAgent -> {
                runCatching {
                    val hint = aliases.joinToString("; ") { "${it.alias}->${it.contactName} (${it.preferredApp})" }
                    val plan = aiService.planCommand(result.prompt, contactAliasesHint = hint)
                    for (planned in plan.actions) {
                        if (planned.action == "AUTO_MESSAGE_APP") {
                            val parts = planned.param.split('|', limit = 3)
                            val app = parts.getOrNull(0)?.trim().orEmpty().ifBlank { "messenger" }
                            val rawContact = parts.getOrNull(1)?.trim().orEmpty()
                            val msg = parts.getOrNull(2)?.trim().orEmpty()
                            val alias = aliases.firstOrNull {
                                it.alias.equals(rawContact, ignoreCase = true) ||
                                    it.contactName.equals(rawContact, ignoreCase = true)
                            }
                            actionExecutor.autoMessageApp(
                                rawApp = app,
                                contactName = alias?.contactName ?: rawContact,
                                phoneNumber = alias?.phoneNumber.orEmpty(),
                                message = msg,
                                autoSend = autoSendMessages
                            )
                        } else if (!planned.action.startsWith("APP_")) {
                            actionExecutor.executePlannedAction(planned.action, planned.param)
                        }
                        delay(200L)
                    }
                    updateNotification(plan.reply)
                    if (ttsEnabled) ttsSpeaker.speak(plan.reply, speechRate)
                    repository.recordCommand(command, CommandSource.ONLINE_AI, plan.reply, CommandStatus.SUCCESS)
                }.onFailure { e ->
                    Log.e(TAG, "Background AI planning failed", e)
                    updateNotification("Couldn't run command: ${e.localizedMessage ?: "error"}")
                }
            }

            is RouteResult.ExecuteAppCommand -> {
                updateNotification(result.label)
                repository.recordCommand(command, CommandSource.LOCAL_COMMAND, result.label, CommandStatus.SUCCESS)
            }

            is RouteResult.OfflineFallback -> {
                val msg = "Offline mode: try a device command or messaging shortcut."
                updateNotification(msg)
                if (ttsEnabled) ttsSpeaker.speak(msg, speechRate)
            }
        }
    }

    private fun updateNotification(text: String) {
        currentNotificationText = text
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun scheduleRestart(delayMs: Long) {
        serviceScope.launch {
            delay(delayMs)
            if (activeLoop) {
                startListenCycle()
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.wake_service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.wake_service_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, WakeWordForegroundService::class.java).apply {
                action = ACTION_STOP_WAKE_SERVICE
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.wake_service_notification_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(
                0,
                getString(R.string.wake_service_action_stop),
                stopIntent
            )
            .build()
    }

    override fun onDestroy() {
        activeLoop = false
        WakeEventBus.setRunning(false)
        speechManager.destroy()
        actionExecutor.release()
        networkMonitor.release()
        ttsSpeaker.shutdown()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val EXTRA_WAKE_PHRASE = "extra_wake_phrase"
        const val EXTRA_WAKE_COMMAND = "extra_wake_command"

        fun start(context: Context) {
            val intent = Intent(context, WakeWordForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WakeWordForegroundService::class.java))
        }
    }
}
