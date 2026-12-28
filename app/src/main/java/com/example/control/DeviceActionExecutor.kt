package com.example.control

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import com.example.data.CommandStatus
import com.example.data.RoutineAction
import com.example.data.RoutineActionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class ActionOutcome(
    val title: String,
    val detail: String,
    val spokenReply: String,
    val status: CommandStatus = CommandStatus.SUCCESS,
    val needsAccessibility: Boolean = false
)

/**
 * Executes real Android offline device controls: torch, volume, media playback,
 * app launches, calls/SMS drafts, alarms/timers, settings panels, and Accessibility navigation.
 */
class DeviceActionExecutor(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val cameraManager = appContext.getSystemService(CameraManager::class.java)

    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    private val _mediaVolumePercent = MutableStateFlow(readVolumePercent())
    val mediaVolumePercent: StateFlow<Int> = _mediaVolumePercent.asStateFlow()

    private val torchCameraId: String? by lazy { findTorchCameraId() }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                _isTorchOn.value = enabled
            }
        }
    }

    init {
        runCatching {
            cameraManager?.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
        }
    }

    fun release() {
        runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
    }

    fun refreshVolume() {
        _mediaVolumePercent.value = readVolumePercent()
    }

    fun readVolumePercent(): Int {
        val am = audioManager ?: return 50
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curr = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((curr.toFloat() / max.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    }

    fun executeRoutineAction(action: RoutineAction): ActionOutcome {
        return when (action.type) {
            RoutineActionType.FLASHLIGHT_ON -> setFlashlight(true)
            RoutineActionType.FLASHLIGHT_OFF -> setFlashlight(false)
            RoutineActionType.FLASHLIGHT_TOGGLE -> setFlashlight(!_isTorchOn.value)
            RoutineActionType.VOLUME_SET -> setVolumePercent(action.param.toIntOrNull() ?: 50)
            RoutineActionType.VOLUME_MUTE -> setVolumePercent(0)
            RoutineActionType.VOLUME_UP -> adjustVolume(up = true)
            RoutineActionType.VOLUME_DOWN -> adjustVolume(up = false)
            RoutineActionType.MEDIA_PLAY_PAUSE -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Play / Pause")
            RoutineActionType.MEDIA_NEXT -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT, "Next track")
            RoutineActionType.MEDIA_PREV -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Previous track")
            RoutineActionType.OPEN_APP -> openApp(action.param.ifBlank { "settings" })
            RoutineActionType.NAV_HOME -> performNav(NavAction.HOME, "Home")
            RoutineActionType.NAV_BACK -> performNav(NavAction.BACK, "Back")
            RoutineActionType.NAV_RECENTS -> performNav(NavAction.RECENTS, "Recents")
            RoutineActionType.NAV_NOTIFICATIONS -> performNav(NavAction.NOTIFICATIONS, "Notifications")
            RoutineActionType.NAV_QUICK_SETTINGS -> performNav(NavAction.QUICK_SETTINGS, "Quick Settings")
            RoutineActionType.NAV_SCROLL_DOWN -> performNav(NavAction.SCROLL_DOWN, "Scroll down")
            RoutineActionType.NAV_SCROLL_UP -> performNav(NavAction.SCROLL_UP, "Scroll up")
            RoutineActionType.PANEL_WIFI -> openSettingsPanel("wifi")
            RoutineActionType.PANEL_INTERNET -> openSettingsPanel("internet")
            RoutineActionType.PANEL_BLUETOOTH -> openSettingsPanel("bluetooth")
            RoutineActionType.PANEL_SOUND -> openSettingsPanel("sound")
            RoutineActionType.PANEL_DISPLAY -> openSettingsPanel("display")
            RoutineActionType.SET_TIMER -> {
                val minutes = action.param.toIntOrNull() ?: 5
                setTimer(seconds = minutes * 60, label = "Vela Timer")
            }
        }
    }

    fun executePlannedAction(actionCode: String, param: String): ActionOutcome {
        return when (actionCode.uppercase()) {
            "FLASHLIGHT_ON" -> setFlashlight(true)
            "FLASHLIGHT_OFF" -> setFlashlight(false)
            "FLASHLIGHT_TOGGLE" -> setFlashlight(!_isTorchOn.value)
            "VOLUME_SET" -> setVolumePercent(param.filter { it.isDigit() }.toIntOrNull() ?: 50)
            "VOLUME_UP" -> adjustVolume(up = true)
            "VOLUME_DOWN" -> adjustVolume(up = false)
            "VOLUME_MUTE" -> setVolumePercent(0)
            "MEDIA_PLAY_PAUSE" -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Play / Pause")
            "MEDIA_NEXT" -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT, "Next track")
            "MEDIA_PREV" -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Previous track")
            "OPEN_APP" -> openApp(param.ifBlank { "settings" })
            "DIAL_NUMBER" -> openDialer(param.takeIf { it.isNotBlank() })
            "SEND_SMS_DRAFT" -> {
                val parts = param.split('|', limit = 2)
                val recipient = parts.getOrNull(0)?.trim().takeIf { !it.isNullOrBlank() }
                val body = parts.getOrNull(1)?.trim().takeIf { !it.isNullOrBlank() }
                openMessageDraft(recipient, body)
            }
            "SET_ALARM" -> {
                val parts = param.split(':')
                val hour = parts.getOrNull(0)?.filter { it.isDigit() }?.toIntOrNull() ?: 7
                val min = parts.getOrNull(1)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
                setAlarm(hour, min, "Vela Alarm")
            }
            "SET_TIMER" -> {
                val seconds = param.filter { it.isDigit() }.toIntOrNull() ?: 300
                setTimer(seconds, "Vela Timer")
            }
            "NAV_BACK" -> performNav(NavAction.BACK, "Back")
            "NAV_HOME" -> performNav(NavAction.HOME, "Home")
            "NAV_RECENTS" -> performNav(NavAction.RECENTS, "Recents")
            "NAV_NOTIFICATIONS" -> performNav(NavAction.NOTIFICATIONS, "Notifications")
            "NAV_QUICK_SETTINGS" -> performNav(NavAction.QUICK_SETTINGS, "Quick Settings")
            "NAV_SCROLL_DOWN" -> performNav(NavAction.SCROLL_DOWN, "Scroll down")
            "NAV_SCROLL_UP" -> performNav(NavAction.SCROLL_UP, "Scroll up")
            "NAV_LOCK_SCREEN" -> performNav(NavAction.LOCK_SCREEN, "Lock screen")
            "PANEL_WIFI" -> openSettingsPanel("wifi")
            "PANEL_INTERNET" -> openSettingsPanel("internet")
            "PANEL_BLUETOOTH" -> openSettingsPanel("bluetooth")
            "PANEL_VOLUME" -> openSettingsPanel("volume")
            "PANEL_DISPLAY" -> openSettingsPanel("display")
            "PANEL_SOUND" -> openSettingsPanel("sound")
            "PANEL_BATTERY" -> openSettingsPanel("battery")
            "PANEL_NFC" -> openSettingsPanel("nfc")
            "AUTO_MESSAGE_APP" -> {
                val parts = param.split('|', limit = 3)
                val app = parts.getOrNull(0)?.trim().orEmpty().ifBlank { "messenger" }
                val contact = parts.getOrNull(1)?.trim().orEmpty()
                val msg = parts.getOrNull(2)?.trim().orEmpty()
                autoMessageApp(app, contact, "", msg, autoSend = true)
            }
            "PANEL_SETTINGS" -> openSettingsPanel("settings")
            else -> ActionOutcome(
                title = "Unsupported action",
                detail = "Action '$actionCode' is not supported on this device.",
                spokenReply = "That action isn't supported.",
                status = CommandStatus.ERROR
            )
        }
    }

    /**
     * Multi-step automated messaging: opens Messenger / WhatsApp / Telegram / Instagram / SMS,
     * queues UiAutomationRunner (if Accessibility is enabled) to find the contact, type the message,
     * and optionally tap Send automatically in the background!
     */
    fun autoMessageApp(
        rawApp: String,
        contactName: String,
        phoneNumber: String,
        message: String,
        autoSend: Boolean
    ): ActionOutcome {
        val (pkg, prettyApp) = resolveMessagingApp(rawApp)
        val cleanPhone = phoneNumber.filter { it.isDigit() || it == '+' }

        // Special deep-link shortcut for SMS when phone or draft is supplied
        if (pkg == null && prettyApp == "Messages") {
            val uri = if (cleanPhone.isNotEmpty()) Uri.parse("smsto:$cleanPhone") else Uri.parse("smsto:")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                if (message.isNotBlank()) putExtra("sms_body", message)
            }
            val ok = launchSafe(intent)
            if (ok && VelaAccessibilityService.isConnected.value && message.isNotBlank()) {
                VelaAccessibilityService.startAutoMessageTask(
                    AutoMessageTask(
                        targetPackage = null,
                        appDisplayName = "Messages",
                        contactName = contactName,
                        message = message,
                        autoSend = autoSend
                    )
                )
            }
            return if (ok) {
                ActionOutcome(
                    title = "Messages: ${contactName.ifBlank { cleanPhone.ifBlank { "New SMS" } }}",
                    detail = if (autoSend && VelaAccessibilityService.isConnected.value)
                        "Opened Messages and sending \"$message\" automatically."
                    else "Opened Messages with \"$message\" drafted.",
                    spokenReply = "Opening Messages for ${contactName.ifBlank { "your text" }}."
                )
            } else {
                ActionOutcome(
                    title = "Messages unavailable",
                    detail = "No SMS app available on this device.",
                    spokenReply = "I couldn't open Messages.",
                    status = CommandStatus.ERROR
                )
            }
        }

        // Special deep-link for WhatsApp when a phone number is saved in Contact Aliases
        if ((pkg == "com.whatsapp" || pkg == "com.whatsapp.w4b") && cleanPhone.isNotEmpty()) {
            val digitsOnly = cleanPhone.filter { it.isDigit() }
            val encodedMsg = Uri.encode(message)
            val waIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://api.whatsapp.com/send?phone=$digitsOnly&text=$encodedMsg")
            ).apply { setPackage(pkg) }
            if (launchSafe(waIntent)) {
                if (VelaAccessibilityService.isConnected.value && message.isNotBlank()) {
                    VelaAccessibilityService.startAutoMessageTask(
                        AutoMessageTask(
                            targetPackage = pkg,
                            appDisplayName = prettyApp,
                            contactName = contactName,
                            message = message,
                            autoSend = autoSend
                        )
                    )
                }
                return ActionOutcome(
                    title = "$prettyApp → ${contactName.ifBlank { cleanPhone }}",
                    detail = if (autoSend && VelaAccessibilityService.isConnected.value)
                        "Opening chat and auto-sending \"$message\"."
                    else "Opened chat with \"$message\" ready to send.",
                    spokenReply = "Opening $prettyApp for ${contactName.ifBlank { "your contact" }}."
                )
            }
        }

        // Standard launch for Messenger, WhatsApp, Telegram, Instagram
        val launchIntent = pkg?.let { appContext.packageManager.getLaunchIntentForPackage(it) }
        val launched = launchIntent != null && launchSafe(launchIntent)
        if (!launched) {
            return ActionOutcome(
                title = "$prettyApp not installed",
                detail = "Couldn't open $prettyApp. Install it or pick another app in Quick Contacts.",
                spokenReply = "$prettyApp isn't installed on this phone.",
                status = CommandStatus.ERROR
            )
        }

        val accessibilityReady = VelaAccessibilityService.isConnected.value
        if (accessibilityReady && (contactName.isNotBlank() || message.isNotBlank())) {
            VelaAccessibilityService.startAutoMessageTask(
                AutoMessageTask(
                    targetPackage = pkg,
                    appDisplayName = prettyApp,
                    contactName = contactName,
                    message = message,
                    autoSend = autoSend
                )
            )
            return ActionOutcome(
                title = "$prettyApp auto-task started",
                detail = "Finding ${contactName.ifBlank { "chat" }} → typing \"$message\"" +
                    if (autoSend) " → tapping Send." else ".",
                spokenReply = "Opening $prettyApp to message ${contactName.ifBlank { "your contact" }}."
            )
        }

        return ActionOutcome(
            title = "Opened $prettyApp",
            detail = "Enable Vela Accessibility to auto-find $contactName, type \"$message\", and send hands-free.",
            spokenReply = "Opened $prettyApp. Enable Vela Accessibility for automatic typing and sending.",
            status = CommandStatus.NEEDS_SETUP,
            needsAccessibility = true
        )
    }

    private fun resolveMessagingApp(raw: String): Pair<String?, String> {
        val k = raw.lowercase()
        return when {
            "messeng" in k || "massang" in k || "masseng" in k || "facebook" in k || k == "fb" ->
                "com.facebook.orca" to "Messenger"
            "whatsapp business" in k -> "com.whatsapp.w4b" to "WhatsApp Business"
            "what" in k || "watsap" in k || k == "wa" -> "com.whatsapp" to "WhatsApp"
            "tele" in k || k == "tg" -> "org.telegram.messenger" to "Telegram"
            "insta" in k || k == "ig" -> "com.instagram.android" to "Instagram"
            else -> null to "Messages"
        }
    }

    fun setFlashlight(enabled: Boolean): ActionOutcome {
        val cm = cameraManager
        val camId = torchCameraId
        if (cm == null || camId == null) {
            return ActionOutcome(
                title = "Flashlight unavailable",
                detail = "This device does not expose a camera flash.",
                spokenReply = "Sorry, flashlight isn't available on this device.",
                status = CommandStatus.ERROR
            )
        }
        return runCatching {
            cm.setTorchMode(camId, enabled)
            _isTorchOn.value = enabled
            val state = if (enabled) "on" else "off"
            ActionOutcome(
                title = "Flashlight $state",
                detail = "Camera torch switched $state.",
                spokenReply = "Flashlight turned $state."
            )
        }.getOrElse {
            ActionOutcome(
                title = "Couldn't toggle flashlight",
                detail = it.localizedMessage ?: "Camera torch may be busy.",
                spokenReply = "I couldn't change the flashlight right now.",
                status = CommandStatus.ERROR
            )
        }
    }

    fun adjustVolume(up: Boolean): ActionOutcome {
        val am = audioManager ?: return ActionOutcome(
            title = "Volume unavailable",
            detail = "Audio service unavailable.",
            spokenReply = "Volume control isn't available.",
            status = CommandStatus.ERROR
        )
        val direction = if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        val pct = readVolumePercent()
        _mediaVolumePercent.value = pct
        val word = if (up) "up" else "down"
        return ActionOutcome(
            title = "Volume $pct%",
            detail = "Media volume turned $word.",
            spokenReply = "Volume $word to $pct percent."
        )
    }

    fun setVolumePercent(percent: Int): ActionOutcome {
        val am = audioManager ?: return ActionOutcome(
            title = "Volume unavailable",
            detail = "Audio service unavailable.",
            spokenReply = "Volume control isn't available.",
            status = CommandStatus.ERROR
        )
        val clamped = percent.coerceIn(0, 100)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = ((clamped / 100f) * max).roundToInt().coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        val actual = readVolumePercent()
        _mediaVolumePercent.value = actual
        val label = if (clamped == 0) "Media muted" else "Volume set to $actual%"
        return ActionOutcome(
            title = label,
            detail = "Adjusted media audio stream.",
            spokenReply = if (clamped == 0) "Media muted." else "Volume set to $actual percent."
        )
    }

    fun sendMediaKey(keyCode: Int, label: String): ActionOutcome {
        val am = audioManager ?: return ActionOutcome(
            title = "Media unavailable",
            detail = "Audio service unavailable.",
            spokenReply = "Media control isn't available.",
            status = CommandStatus.ERROR
        )
        val now = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        return ActionOutcome(
            title = label,
            detail = "Dispatched media command.",
            spokenReply = "$label."
        )
    }

    fun performNav(action: NavAction, label: String): ActionOutcome {
        if (!VelaAccessibilityService.isConnected.value) {
            return ActionOutcome(
                title = "Enable Hands-Free Navigation",
                detail = "Turn on Vela in Android Accessibility Settings to use $label.",
                spokenReply = "Please enable Vela in Accessibility Settings for hands-free navigation.",
                status = CommandStatus.NEEDS_SETUP,
                needsAccessibility = true
            )
        }
        val ok = VelaAccessibilityService.perform(action)
        return if (ok) {
            ActionOutcome(
                title = label,
                detail = "Executed via Vela Accessibility.",
                spokenReply = "$label."
            )
        } else {
            ActionOutcome(
                title = "$label unavailable",
                detail = "This Android version or screen doesn't support that action.",
                spokenReply = "Couldn't perform $label right now.",
                status = CommandStatus.ERROR
            )
        }
    }

    fun openAccessibilitySettings() {
        launchSafe(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    fun openApp(rawName: String): ActionOutcome {
        val name = rawName.trim().lowercase()
        val intent: Intent? = when {
            "camera" in name || "photo" in name -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            "setting" in name -> Intent(Settings.ACTION_SETTINGS)
            "phone" in name || "dial" in name -> Intent(Intent.ACTION_DIAL)
            "message" in name || "sms" in name || "text" in name ->
                Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))
            "map" in name || "navigation" in name ->
                Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="))
            "browser" in name || "chrome" in name || "web" in name || "internet" in name ->
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
            "calendar" in name -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
            "calculator" in name || "calc" in name ->
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)
            "mail" in name || "email" in name ->
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_EMAIL)
            "gallery" in name || "album" in name ->
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_GALLERY)
            "music" in name || "spotify" in name || "player" in name ->
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
            "clock" in name || "alarm" in name -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            "timer" in name -> Intent(AlarmClock.ACTION_SHOW_TIMERS)
            else -> null
        }

        val prettyName = rawName.trim().replaceFirstChar { it.uppercase() }.ifBlank { "App" }
        if (intent != null && launchSafe(intent)) {
            return ActionOutcome(
                title = "Opened $prettyName",
                detail = "Launched system app shortcut.",
                spokenReply = "Opening $prettyName."
            )
        }
        return ActionOutcome(
            title = "Couldn't open $prettyName",
            detail = "No matching default app found for '$rawName'.",
            spokenReply = "I couldn't find an app for $prettyName.",
            status = CommandStatus.ERROR
        )
    }

    fun openDialer(number: String?): ActionOutcome {
        val cleaned = number?.filter { it.isDigit() || it == '+' }.orEmpty()
        val intent = if (cleaned.isNotEmpty()) {
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned"))
        } else {
            Intent(Intent.ACTION_DIAL)
        }
        val launched = launchSafe(intent)
        return if (launched) {
            val label = if (cleaned.isNotEmpty()) "Dialing $cleaned" else "Opened Phone dialer"
            ActionOutcome(
                title = label,
                detail = "Ready to place your call.",
                spokenReply = if (cleaned.isNotEmpty()) "Opening dialer for $cleaned." else "Opening phone dialer."
            )
        } else {
            ActionOutcome(
                title = "Dialer unavailable",
                detail = "No phone app found on this device.",
                spokenReply = "No phone app is available.",
                status = CommandStatus.ERROR
            )
        }
    }

    fun openMessageDraft(recipient: String?, body: String?): ActionOutcome {
        val cleanRecipient = recipient?.filter { it.isDigit() || it == '+' }.orEmpty()
        val uri = if (cleanRecipient.isNotEmpty()) Uri.parse("smsto:$cleanRecipient") else Uri.parse("smsto:")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            if (!body.isNullOrBlank()) {
                putExtra("sms_body", body.trim())
            }
        }
        return if (launchSafe(intent)) {
            ActionOutcome(
                title = "Message draft ready",
                detail = body?.takeIf { it.isNotBlank() } ?: "Opened messaging app.",
                spokenReply = "Opening your message draft."
            )
        } else {
            ActionOutcome(
                title = "Messaging unavailable",
                detail = "No SMS app found on this device.",
                spokenReply = "No messaging app is available.",
                status = CommandStatus.ERROR
            )
        }
    }

    fun setAlarm(hour: Int, minute: Int, label: String = "Vela Alarm"): ActionOutcome {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        val formatted = String.format("%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        return if (launchSafe(intent)) {
            ActionOutcome(
                title = "Alarm set for $formatted",
                detail = label,
                spokenReply = "Setting an alarm for $formatted."
            )
        } else {
            ActionOutcome(
                title = "Clock app unavailable",
                detail = "Unable to set alarm automatically.",
                spokenReply = "I couldn't open the clock app.",
                status = CommandStatus.ERROR
            )
        }
    }

    fun setTimer(seconds: Int, label: String = "Vela Timer"): ActionOutcome {
        val safeSec = seconds.coerceAtLeast(1)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, safeSec)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        val pretty = when {
            safeSec % 3600 == 0 -> "${safeSec / 3600}h"
            safeSec % 60 == 0 -> "${safeSec / 60} min"
            else -> "${safeSec} sec"
        }
        return if (launchSafe(intent)) {
            ActionOutcome(
                title = "Timer set for $pretty",
                detail = label,
                spokenReply = "Setting a $pretty timer."
            )
        } else {
            ActionOutcome(
                title = "Timer unavailable",
                detail = "No clock app handled the timer intent.",
                spokenReply = "I couldn't start a timer on this device.",
                status = CommandStatus.ERROR
            )
        }
    }

    fun openSettingsPanel(kind: String): ActionOutcome {
        val (title, intent) = when (kind.lowercase()) {
            "wifi", "wi-fi" -> {
                val i = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_WIFI)
                } else {
                    Intent(Settings.ACTION_WIFI_SETTINGS)
                }
                "Wi-Fi panel" to i
            }
            "internet", "mobile data", "data" -> {
                val i = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                } else {
                    Intent(Settings.ACTION_WIRELESS_SETTINGS)
                }
                "Internet panel" to i
            }
            "bluetooth" -> "Bluetooth settings" to Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            "volume" -> {
                val i = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_VOLUME)
                } else {
                    Intent(Settings.ACTION_SOUND_SETTINGS)
                }
                "Volume panel" to i
            }
            "nfc" -> {
                val i = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_NFC)
                } else {
                    Intent(Settings.ACTION_NFC_SETTINGS)
                }
                "NFC settings" to i
            }
            "display", "brightness" -> "Display settings" to Intent(Settings.ACTION_DISPLAY_SETTINGS)
            "sound" -> "Sound settings" to Intent(Settings.ACTION_SOUND_SETTINGS)
            "battery" -> "Battery settings" to Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            else -> "System settings" to Intent(Settings.ACTION_SETTINGS)
        }
        return if (launchSafe(intent)) {
            ActionOutcome(
                title = "Opened $title",
                detail = "Presented Android system sheet.",
                spokenReply = "Opening $title."
            )
        } else {
            // Fallback to general settings
            val fallbackOk = launchSafe(Intent(Settings.ACTION_SETTINGS))
            ActionOutcome(
                title = if (fallbackOk) "Opened Settings" else "Settings unavailable",
                detail = if (fallbackOk) "Direct panel unavailable on this device." else "Unable to launch settings.",
                spokenReply = if (fallbackOk) "Opening settings." else "Couldn't open settings.",
                status = if (fallbackOk) CommandStatus.SUCCESS else CommandStatus.ERROR
            )
        }
    }

    private fun launchSafe(intent: Intent): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun findTorchCameraId(): String? {
        val cm = cameraManager ?: return null
        return runCatching {
            cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }
}
