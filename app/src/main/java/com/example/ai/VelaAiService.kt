package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "VelaAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

val SUPPORTED_AGENT_ACTIONS = listOf(
    "FLASHLIGHT_ON",
    "FLASHLIGHT_OFF",
    "FLASHLIGHT_TOGGLE",
    "VOLUME_SET",
    "VOLUME_UP",
    "VOLUME_DOWN",
    "VOLUME_MUTE",
    "MEDIA_PLAY_PAUSE",
    "MEDIA_NEXT",
    "MEDIA_PREV",
    "OPEN_APP",
    "DIAL_NUMBER",
    "SEND_SMS_DRAFT",
    "SET_ALARM",
    "SET_TIMER",
    "NAV_BACK",
    "NAV_HOME",
    "NAV_RECENTS",
    "NAV_NOTIFICATIONS",
    "NAV_QUICK_SETTINGS",
    "NAV_SCROLL_DOWN",
    "NAV_SCROLL_UP",
    "NAV_LOCK_SCREEN",
    "PANEL_WIFI",
    "PANEL_INTERNET",
    "PANEL_BLUETOOTH",
    "PANEL_VOLUME",
    "PANEL_DISPLAY",
    "PANEL_SOUND",
    "PANEL_BATTERY",
    "PANEL_NFC",
    "PANEL_SETTINGS",
    "APP_TAB_LISTEN",
    "APP_TAB_CONTROLS",
    "APP_TAB_WAKE",
    "APP_TAB_HISTORY",
    "APP_OPEN_SETTINGS",
    "APP_TOGGLE_WAKE_ON",
    "APP_TOGGLE_WAKE_OFF",
    "AUTO_MESSAGE_APP"
)

data class PlannedPhoneAction(
    val action: String,
    val param: String = ""
)

data class SmartCommandPlan(
    val reply: String,
    val actions: List<PlannedPhoneAction>
)

/**
 * Firebase AI Logic client powering Vela's natural-language Smart Command Agent.
 * Understands arbitrary client voice & text commands, returning both a concise spoken
 * reply and a validated list of real phone/app actions to execute in sequence.
 * Primary: gemini-4-hydrogen (ThinkingLevel.LOW)
 * Failover: gemini-3.5-flash-lite (ThinkingLevel.MINIMAL)
 */
class VelaAiService {

    private val commandPlanSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(
                description = "Concise spoken reply in plain English (1-2 sentences, no markdown)."
            ),
            "actions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "action" to Schema.enumeration(
                            values = SUPPORTED_AGENT_ACTIONS,
                            description = "Exact phone or app control action code to execute."
                        ),
                        "param" to Schema.string(
                            description = "Optional parameter: percent (0-100) for VOLUME_SET, app key (camera, settings, maps, browser, calendar, calculator, email, gallery, music, clock, phone, messages) for OPEN_APP, digits for DIAL_NUMBER, 'digits|message' for SEND_SMS_DRAFT, 'HH:mm' 24-hour time for SET_ALARM, integer seconds for SET_TIMER.",
                            nullable = true
                        )
                    ),
                    optionalProperties = listOf("param")
                ),
                description = "Ordered list of phone/app actions to run for the user's request. Empty list if purely informational."
            )
        )
    )

    private val plannerInstruction: Content = content {
        text(
            "You are Vela, a smart hands-free Android voice & text control agent. " +
                "Your job is to interpret ANY natural-language user command and map it to executable Android phone actions plus a concise spoken reply (1-2 sentences, plain English, no markdown symbols). " +
                "If the user asks to perform one or more phone controls, open apps, navigate, adjust volume, set alarms/timers, draft texts, dial numbers, open connectivity panels, or switch tabs/settings inside Vela, include every required action in exact execution order inside 'actions'. " +
                "For OPEN_APP, pick only from: camera, settings, maps, browser, calendar, calculator, email, gallery, music, clock, phone, messages. " +
                "For SET_TIMER, convert duration to total integer seconds in param (e.g. '5 minutes' -> '300'). " +
                "For SET_ALARM, format 24h HH:mm in param (e.g. '7:30 am' -> '07:30', '8 pm' -> '20:00'). " +
                "For SEND_SMS_DRAFT, format param as 'number|message' (leave number empty like '|Running late' if no number given). " +
                "For multi-step messaging commands like 'open messenger and write hi didi to my sister' or 'send hello on whatsapp to mom', ALWAYS use AUTO_MESSAGE_APP with param formatted strictly as 'app|contactName|messageText' where app is one of: messenger, whatsapp, telegram, instagram, messages. Match saved contact aliases when provided. " +
                "For general questions that need no device action, return an empty 'actions' array and answer clearly in 'reply'. " +
                "Never pretend to do unsupported hardware actions outside the action enum."
        )
    }

    private fun createPlannerModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = plannerInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = commandPlanSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryPlannerModel: GenerativeModel by lazy {
        createPlannerModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackPlannerModel: GenerativeModel by lazy {
        createPlannerModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    /**
     * Streams a structured JSON action plan from Gemini and parses it directly without
     * regex or markdown code fence stripping.
     */
    suspend fun planCommand(
        userPrompt: String,
        contactAliasesHint: String = "",
        onProgress: (String) -> Unit = {}
    ): SmartCommandPlan {
        val fullPrompt = if (contactAliasesHint.isNotBlank()) {
            "Saved contact aliases: $contactAliasesHint\nUser command: $userPrompt"
        } else {
            userPrompt
        }
        val rawJson = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                collectStream(primaryPlannerModel, fullPrompt, onProgress)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary planner timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectStream(fallbackPlannerModel, fullPrompt, onProgress)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(TAG, "Non-transient planner failure", e)
                throw e
            }
            Log.w(TAG, "Primary planner transient failure; falling back to flash-lite", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectStream(fallbackPlannerModel, fullPrompt, onProgress)
            }
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty command plan.")
        }

        val json = JSONObject(rawJson)
        val reply = json.optString("reply").trim()
        val actionsArray = json.optJSONArray("actions")
        val actions = buildList {
            if (actionsArray != null) {
                for (i in 0 until actionsArray.length()) {
                    val obj = actionsArray.optJSONObject(i) ?: continue
                    val code = obj.optString("action").trim()
                    if (code in SUPPORTED_AGENT_ACTIONS) {
                        val param = if (obj.isNull("param")) "" else obj.optString("param", "").trim()
                        add(PlannedPhoneAction(action = code, param = param))
                    }
                }
            }
        }

        val safeReply = reply.ifBlank {
            if (actions.isNotEmpty()) "Executing your command." else "I didn't receive a reply."
        }
        return SmartCommandPlan(reply = safeReply, actions = actions)
    }

    private suspend fun collectStream(
        model: GenerativeModel,
        prompt: String,
        onProgress: (String) -> Unit
    ): String {
        val buffer = StringBuilder()
        var notified = false
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                if (!notified) {
                    notified = true
                    onProgress("Planning actions…")
                }
            }
        }
        return buffer.toString().trim()
    }
}
