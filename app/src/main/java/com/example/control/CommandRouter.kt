package com.example.control

import com.example.data.ContactAliasEntity
import com.example.data.RoutineEntity
import com.example.voice.WakeWordDetector
import java.util.regex.Pattern

sealed interface RouteResult {
    data class RunRoutine(val routine: RoutineEntity) : RouteResult
    data class ExecuteLocalBatch(val actions: List<Pair<String, ActionOutcome>>) : RouteResult
    data class ExecuteAppCommand(val commandCode: String, val label: String) : RouteResult
    data class AutoMessage(
        val app: String,
        val contactName: String,
        val phoneNumber: String,
        val message: String
    ) : RouteResult
    data class SendToSmartAgent(val prompt: String) : RouteResult
    data class OfflineFallback(val prompt: String) : RouteResult
}

/**
 * Local-first hybrid command router:
 * 1. Matches enabled user-created Voice Routines
 * 2. Matches Vela in-app navigation & mode commands
 * 3. Matches multi-step auto-messaging commands (e.g., "open messenger and message my sister hii didi")
 *    using saved Contact Aliases and typo-tolerant app recognition (works even offline!)
 * 4. Matches single OR chained offline device commands
 * 5. Routes complex / conversational commands to the Firebase AI Smart Command Agent
 */
class CommandRouter(private val executor: DeviceActionExecutor) {

    fun route(
        rawTranscript: String,
        routines: List<RoutineEntity>,
        onlineAiAvailable: Boolean,
        aliases: List<ContactAliasEntity> = emptyList()
    ): RouteResult {
        val text = rawTranscript.trim()
        if (text.isBlank()) {
            return RouteResult.OfflineFallback("")
        }
        val norm = WakeWordDetector.normalize(text)

        // 1. Check enabled user routines first
        for (routine in routines) {
            if (!routine.isEnabled) continue
            val trigger = WakeWordDetector.normalize(routine.triggerPhrase)
            if (trigger.isNotBlank() &&
                (norm == trigger || norm.contains(trigger) ||
                    WakeWordDetector.similarity(norm, trigger) >= 0.84f)
            ) {
                return RouteResult.RunRoutine(routine)
            }
        }

        // 2. Multi-step auto-messaging command (works online AND offline!)
        matchAutoMessageCommand(text, norm, aliases)?.let { auto ->
            return auto
        }

        // 3. Explicit AI question prefix bypasses local device matching
        val explicitAiPrefixes = listOf(
            "ask ai ", "ask vela ", "explain ", "summarize ",
            "tell me about ", "what is ", "who is ", "how do ", "why does ", "why is "
        )
        if (explicitAiPrefixes.any { norm.startsWith(it) }) {
            return if (onlineAiAvailable) RouteResult.SendToSmartAgent(text)
            else RouteResult.OfflineFallback(text)
        }

        // 4. Direct Vela in-app navigation/control commands
        matchAppCommand(norm)?.let { (code, label) ->
            return RouteResult.ExecuteAppCommand(code, label)
        }

        // 5. Multi-step offline compound command chaining ("X and Y then Z")
        val segments = splitCompoundSegments(text)
        if (segments.size > 1) {
            val matched = mutableListOf<Pair<String, ActionOutcome>>()
            var allMatched = true
            for (segment in segments) {
                val segNorm = WakeWordDetector.normalize(segment)
                val outcome = matchLocalCommand(segNorm, segment)
                if (outcome != null) {
                    matched.add(segment to outcome)
                } else {
                    allMatched = false
                    break
                }
            }
            if (allMatched && matched.isNotEmpty()) {
                return RouteResult.ExecuteLocalBatch(matched)
            }
            if (onlineAiAvailable) {
                return RouteResult.SendToSmartAgent(text)
            }
            if (matched.isNotEmpty()) {
                return RouteResult.ExecuteLocalBatch(matched)
            }
        }

        // 6. Single offline device command
        matchLocalCommand(norm, text)?.let { outcome ->
            return RouteResult.ExecuteLocalBatch(listOf(text to outcome))
        }

        // 7. Smart Command Agent when online, else honest offline fallback
        return if (onlineAiAvailable) {
            RouteResult.SendToSmartAgent(text)
        } else {
            RouteResult.OfflineFallback(text)
        }
    }

    /**
     * Recognizes natural one-time multi-step messaging commands including common typos:
     * - "open messenger and my sister write message hii didi"
     * - "open massanger and message sister hi didi"
     * - "open whatsapp and send hello to mom"
     * - "message my sister saying hii didi"
     */
    private fun matchAutoMessageCommand(
        original: String,
        norm: String,
        aliases: List<ContactAliasEntity>
    ): RouteResult.AutoMessage? {
        val hasAppHint = listOf(
            "messenger", "massanger", "messanger", "massang", "facebook",
            "whatsapp", "watsap", "whatsap", "telegram", "instagram"
        ).any { norm.contains(it) }

        val hasWriteHint = listOf(
            "write ", "message ", "massagr", "massag ", "msg ", "send ", "text ", "saying ", "say "
        ).any { norm.contains(it) }

        if (!hasWriteHint) return null
        if (!hasAppHint && aliases.none { norm.contains(WakeWordDetector.normalize(it.alias)) || norm.contains(WakeWordDetector.normalize(it.contactName)) }) {
            return null
        }

        // Determine target app
        val detectedApp = when {
            listOf("messenger", "massanger", "messanger", "massang", "facebook").any { norm.contains(it) } -> "messenger"
            listOf("whatsapp", "watsap", "whatsap").any { norm.contains(it) } -> "whatsapp"
            norm.contains("telegram") -> "telegram"
            norm.contains("instagram") -> "instagram"
            else -> ""
        }

        // Resolve saved contact alias if mentioned
        val matchedAlias = aliases.firstOrNull { alias ->
            val a = WakeWordDetector.normalize(alias.alias)
            val c = WakeWordDetector.normalize(alias.contactName)
            (a.isNotBlank() && norm.contains(a)) || (c.isNotBlank() && norm.contains(c))
        }

        // Extract message text after trigger words
        val messageRegex = Regex(
            "(?:write\\s+(?:a\\s+)?(?:message|massagr|massage|msg)?|saying|send\\s+(?:a\\s+)?(?:message|massagr|massage|msg)?|say|massagr|message|massage|msg)\\s+(.+)$",
            RegexOption.IGNORE_CASE
        )
        val rawAfterKeyword = messageRegex.find(original)?.groupValues?.get(1)?.trim().orEmpty()

        // Also handle "send <msg> to <contact>" pattern
        var contactName = matchedAlias?.contactName.orEmpty()
        var messageText = rawAfterKeyword

        val sendToSplit = Regex("^(.+?)\\s+to\\s+(?:my\\s+)?(.+)$", RegexOption.IGNORE_CASE).find(rawAfterKeyword)
        if (sendToSplit != null && norm.contains("send ")) {
            val possibleMsg = sendToSplit.groupValues[1].trim()
            val possibleContact = sendToSplit.groupValues[2].trim()
            if (possibleMsg.isNotBlank() && possibleContact.isNotBlank()) {
                messageText = possibleMsg
                if (contactName.isBlank()) contactName = possibleContact
            }
        } else if (contactName.isBlank()) {
            // Try grabbing contact between "to" / "and my" and "write" / "message"
            val beforeWrite = Regex(
                "(?:and\\s+(?:to\\s+)?(?:my\\s+)?|to\\s+(?:my\\s+)?|message\\s+(?:my\\s+)?)([a-zA-Z0-9]+)\\s+(?:write|say|saying|message|massagr|msg)",
                RegexOption.IGNORE_CASE
            ).find(original)
            if (beforeWrite != null) {
                contactName = beforeWrite.groupValues[1].trim()
            }
        }

        // Remove leading contact/alias word if accidentally caught at start of messageText
        if (matchedAlias != null) {
            val stripPatterns = listOf(
                "my ${matchedAlias.alias}",
                matchedAlias.alias,
                matchedAlias.contactName
            )
            for (p in stripPatterns) {
                if (messageText.lowercase().startsWith(p.lowercase())) {
                    messageText = messageText.substring(p.length)
                        .trim()
                        .removePrefix("saying")
                        .removePrefix("write")
                        .removePrefix("message")
                        .removePrefix("massagr")
                        .trim()
                }
            }
        }

        // Clean stray leading "my sister" etc. if followed by message
        messageText = messageText.trim().removePrefix("to ").trim()

        if (messageText.isBlank() || (contactName.isBlank() && matchedAlias == null)) {
            // Let AI Smart Agent disambiguate if online!
            return null
        }

        val finalApp = detectedApp.ifBlank { matchedAlias?.preferredApp.orEmpty().ifBlank { "messages" } }
        val finalContact = contactName.ifBlank { matchedAlias?.contactName.orEmpty() }
        val phone = matchedAlias?.phoneNumber.orEmpty()

        return RouteResult.AutoMessage(
            app = finalApp,
            contactName = finalContact,
            phoneNumber = phone,
            message = messageText
        )
    }

    private fun splitCompoundSegments(raw: String): List<String> =
        raw.split(Regex("\\s+(?:and then|then|and)\\s+|,\\s*", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotBlank() }

    private fun matchAppCommand(norm: String): Pair<String, String>? = when {
        norm in listOf("open controls", "go to controls", "show controls", "controls tab") ->
            "APP_TAB_CONTROLS" to "Opened Controls"
        norm in listOf("open wake", "go to wake", "open routines", "show routines", "wake word settings", "wake settings") ->
            "APP_TAB_WAKE" to "Opened Wake & Routines"
        norm in listOf("open history", "go to history", "show history", "command history") ->
            "APP_TAB_HISTORY" to "Opened History"
        norm in listOf("go to listen", "open listen", "listen tab", "voice screen") ->
            "APP_TAB_LISTEN" to "Opened Listen"
        norm in listOf("open app settings", "assistant settings", "vela settings", "show settings") ->
            "APP_OPEN_SETTINGS" to "Opened Assistant Settings"
        norm.contains("enable wake") || norm.contains("turn on wake") || norm.contains("start wake") ->
            "APP_TOGGLE_WAKE_ON" to "Enabled background wake word"
        norm.contains("disable wake") || norm.contains("turn off wake") || norm.contains("stop wake") || norm.contains("pause wake") ->
            "APP_TOGGLE_WAKE_OFF" to "Paused background wake word"
        else -> null
    }

    private fun matchLocalCommand(norm: String, original: String): ActionOutcome? {
        if (norm.contains("flashlight") || norm.contains("torch") || norm == "light on" || norm == "light off") {
            return when {
                norm.contains("off") || norm.contains("disable") || norm.contains("stop") ->
                    executor.setFlashlight(false)
                norm.contains("toggle") || norm == "flashlight" || norm == "torch" ->
                    executor.setFlashlight(!executor.isTorchOn.value)
                else -> executor.setFlashlight(true)
            }
        }

        if (norm.contains("volume") || (norm.contains("sound") && (norm.contains("up") || norm.contains("down") || norm.contains("mute")))) {
            val pctMatch = Regex("(\\d{1,3})").find(norm)
            if (pctMatch != null && (norm.contains("set") || norm.contains("to") || norm.contains("percent"))) {
                val pct = pctMatch.groupValues[1].toIntOrNull()
                if (pct != null) return executor.setVolumePercent(pct)
            }
            return when {
                norm.contains("mute") || norm.contains("silent") || norm.contains("zero") ->
                    executor.setVolumePercent(0)
                norm.contains("max") || norm.contains("full") ->
                    executor.setVolumePercent(100)
                norm.contains("down") || norm.contains("lower") || norm.contains("quieter") || norm.contains("decrease") ->
                    executor.adjustVolume(up = false)
                norm.contains("up") || norm.contains("louder") || norm.contains("raise") || norm.contains("increase") ->
                    executor.adjustVolume(up = true)
                norm.contains("panel") -> executor.openSettingsPanel("volume")
                else -> null
            }
        }
        if (norm == "mute" || norm == "mute media" || norm == "silence") return executor.setVolumePercent(0)
        if (norm == "louder") return executor.adjustVolume(up = true)
        if (norm == "quieter") return executor.adjustVolume(up = false)

        if (norm.contains("play pause") || norm == "pause" || norm == "pause music" ||
            norm == "resume" || norm == "resume music" || norm == "play music"
        ) {
            return executor.sendMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Play / Pause")
        }
        if (norm.contains("next song") || norm.contains("next track") || norm == "skip" || norm == "skip song") {
            return executor.sendMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_NEXT, "Next track")
        }
        if (norm.contains("previous song") || norm.contains("previous track") || norm == "go back track") {
            return executor.sendMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Previous track")
        }

        when {
            norm in listOf("go back", "back", "navigate back") ->
                return executor.performNav(NavAction.BACK, "Back")
            norm in listOf("go home", "home", "home screen") ->
                return executor.performNav(NavAction.HOME, "Home")
            norm in listOf("recents", "recent apps", "open recents", "app switcher") ->
                return executor.performNav(NavAction.RECENTS, "Recents")
            norm.contains("notification") && (norm.contains("open") || norm.contains("show") || norm.contains("pull")) ->
                return executor.performNav(NavAction.NOTIFICATIONS, "Notifications")
            norm.contains("quick settings") ->
                return executor.performNav(NavAction.QUICK_SETTINGS, "Quick Settings")
            norm in listOf("lock screen", "lock phone", "sleep screen") ->
                return executor.performNav(NavAction.LOCK_SCREEN, "Lock screen")
            norm.contains("scroll down") || norm == "page down" || norm == "swipe down" ->
                return executor.performNav(NavAction.SCROLL_DOWN, "Scroll down")
            norm.contains("scroll up") || norm == "page up" || norm == "swipe up" ->
                return executor.performNav(NavAction.SCROLL_UP, "Scroll up")
        }

        if (norm.contains("timer")) {
            val matcher = Pattern.compile("(\\d+)\\s*(second|seconds|sec|minute|minutes|min|hour|hours|hr)").matcher(norm)
            if (matcher.find()) {
                val value = matcher.group(1)?.toIntOrNull() ?: 1
                val unit = matcher.group(2).orEmpty()
                val seconds = when {
                    unit.startsWith("hour") || unit == "hr" -> value * 3600
                    unit.startsWith("min") -> value * 60
                    else -> value
                }
                return executor.setTimer(seconds = seconds)
            }
            val bareNumber = Regex("(\\d+)").find(norm)?.groupValues?.get(1)?.toIntOrNull()
            return executor.setTimer(seconds = (bareNumber ?: 5) * 60)
        }

        if (norm.contains("alarm")) {
            val timeMatcher = Pattern.compile("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").matcher(norm)
            if (timeMatcher.find()) {
                var hour = timeMatcher.group(1)?.toIntOrNull() ?: 7
                val min = timeMatcher.group(2)?.toIntOrNull() ?: 0
                val ampm = timeMatcher.group(3).orEmpty()
                if (ampm == "pm" && hour in 1..11) hour += 12
                if (ampm == "am" && hour == 12) hour = 0
                return executor.setAlarm(hour = hour, minute = min)
            }
            return executor.openApp("clock")
        }

        if (norm.startsWith("call ") || norm.startsWith("dial ") || norm == "open dialer" || norm == "open phone") {
            val digits = original.filter { it.isDigit() || it == '+' }
            return executor.openDialer(digits.takeIf { it.length >= 3 })
        }

        if (norm.startsWith("text ") || norm.startsWith("send message") || norm.startsWith("message ")) {
            val body = original
                .removePrefix("text ")
                .removePrefix("Text ")
                .removePrefix("message ")
                .removePrefix("Message ")
                .trim()
            val digits = body.filter { it.isDigit() || it == '+' }.takeIf { it.length >= 5 }
            return executor.openMessageDraft(digits, body.takeIf { it != digits })
        }

        if (norm.contains("wi fi") || norm.contains("wifi")) return executor.openSettingsPanel("wifi")
        if (norm.contains("internet panel") || norm.contains("mobile data")) return executor.openSettingsPanel("internet")
        if (norm.contains("bluetooth")) return executor.openSettingsPanel("bluetooth")
        if (norm.contains("nfc")) return executor.openSettingsPanel("nfc")
        if (norm.contains("display settings") || norm.contains("brightness")) return executor.openSettingsPanel("display")
        if (norm.contains("sound settings")) return executor.openSettingsPanel("sound")
        if (norm.contains("battery settings") || norm.contains("battery")) return executor.openSettingsPanel("battery")

        val openPrefixes = listOf("open ", "launch ", "start ", "take a ")
        for (prefix in openPrefixes) {
            if (norm.startsWith(prefix)) {
                val target = norm.removePrefix(prefix).trim()
                val knownApps = listOf(
                    "camera", "photo", "settings", "maps", "map", "browser", "chrome", "web",
                    "calendar", "calculator", "calc", "email", "mail", "gallery",
                    "music", "clock", "phone", "dialer", "messages", "sms"
                )
                if (knownApps.any { target.contains(it) }) {
                    return executor.openApp(target)
                }
            }
        }

        return null
    }
}
