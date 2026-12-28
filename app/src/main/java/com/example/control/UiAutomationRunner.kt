package com.example.control

import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "UiAutomationRunner"
private const val TASK_TIMEOUT_MS = 20_000L
private const val ACTION_COOLDOWN_MS = 650L

enum class AutomationPhase {
    IDLE,
    OPENING_APP,
    FINDING_CONTACT,
    TYPING_MESSAGE,
    CLICKING_SEND,
    COMPLETED,
    READY_TO_SEND,
    TIMED_OUT
}

data class AutomationStatus(
    val phase: AutomationPhase = AutomationPhase.IDLE,
    val summary: String = ""
) {
    val isActive: Boolean
        get() = phase == AutomationPhase.OPENING_APP ||
            phase == AutomationPhase.FINDING_CONTACT ||
            phase == AutomationPhase.TYPING_MESSAGE ||
            phase == AutomationPhase.CLICKING_SEND
}

data class AutoMessageTask(
    val targetPackage: String?,
    val appDisplayName: String,
    val contactName: String,
    val message: String,
    val autoSend: Boolean,
    val startedAtMs: Long = System.currentTimeMillis()
)

/**
 * Scoped, user-triggered Accessibility UI automation state machine.
 * Runs ONLY while an explicit AutoMessageTask is active (max 20s timeout),
 * skips password fields completely, and resets to IDLE immediately on completion.
 *
 * Step flow:
 * 1. OPENING_APP -> waits until target package window appears
 * 2. FINDING_CONTACT -> clicks matching contact row, or opens Search and types contactName
 * 3. TYPING_MESSAGE -> locates non-password message compose field and sets message text
 * 4. CLICKING_SEND -> clicks Send button if autoSend=true, else stops in READY_TO_SEND
 */
object UiAutomationRunner {

    @Volatile
    private var activeTask: AutoMessageTask? = null

    @Volatile
    private var searchTyped: Boolean = false

    @Volatile
    private var messageTyped: Boolean = false

    @Volatile
    private var lastActionAtMs: Long = 0L

    private val _status = MutableStateFlow(AutomationStatus())
    val status: StateFlow<AutomationStatus> = _status.asStateFlow()

    fun startTask(task: AutoMessageTask) {
        activeTask = task
        searchTyped = false
        messageTyped = false
        lastActionAtMs = 0L
        _status.value = AutomationStatus(
            phase = AutomationPhase.OPENING_APP,
            summary = "Opening ${task.appDisplayName} for ${task.contactName}…"
        )
        Log.d(TAG, "Started task: app=${task.appDisplayName} contact=${task.contactName} autoSend=${task.autoSend}")
    }

    fun cancelTask() {
        activeTask = null
        searchTyped = false
        messageTyped = false
        _status.value = AutomationStatus(AutomationPhase.IDLE, "")
    }

    fun hasActiveTask(): Boolean = activeTask != null

    fun onWindowEvent(root: AccessibilityNodeInfo?, eventPackage: String?) {
        val task = activeTask ?: return
        val now = System.currentTimeMillis()

        if (now - task.startedAtMs > TASK_TIMEOUT_MS) {
            val message = when {
                messageTyped -> "Message typed in ${task.appDisplayName}. Tap Send if needed."
                searchTyped -> "Opened ${task.appDisplayName} and searched ${task.contactName}. Tap the chat to continue."
                else -> "Opened ${task.appDisplayName}, couldn't locate ${task.contactName} automatically."
            }
            activeTask = null
            _status.value = AutomationStatus(AutomationPhase.TIMED_OUT, message)
            return
        }

        if (now - lastActionAtMs < ACTION_COOLDOWN_MS) return
        if (root == null) return

        // If a specific package was requested, wait for it to come to foreground (ignore SystemUI)
        val pkg = eventPackage ?: root.packageName?.toString()
        if (!task.targetPackage.isNullOrBlank() &&
            !pkg.isNullOrBlank() &&
            pkg != task.targetPackage &&
            !pkg.contains("android") &&
            pkg != "com.aistudio.velavoice.kqzrmp"
        ) {
            // Still transitioning
            return
        }
        if (pkg == "com.aistudio.velavoice.kqzrmp") return

        when (_status.value.phase) {
            AutomationPhase.OPENING_APP,
            AutomationPhase.FINDING_CONTACT -> {
                // Step 1a: If we already typed into a chat input on some deep link, advance immediately
                if (findComposeInput(root) != null && isContactVisibleInHeader(root, task.contactName)) {
                    _status.value = AutomationStatus(
                        phase = AutomationPhase.TYPING_MESSAGE,
                        summary = "Typing message to ${task.contactName}…"
                    )
                    handleTypingStep(root, task)
                    return
                }

                // Step 1b: If user didn't give a contact name, go straight to typing
                if (task.contactName.isBlank()) {
                    handleTypingStep(root, task)
                    return
                }

                // Step 1c: Try clicking matching contact conversation row
                val contactNode = findClickableMatch(root, task.contactName, skipEditText = true)
                if (contactNode != null) {
                    if (performClickWithParent(contactNode)) {
                        lastActionAtMs = now
                        _status.value = AutomationStatus(
                            phase = AutomationPhase.TYPING_MESSAGE,
                            summary = "Opened chat with ${task.contactName} — typing…"
                        )
                        return
                    }
                }

                // Step 1d: Otherwise click search/new chat or type contact name in search input
                if (!searchTyped) {
                    val searchInput = findSearchInput(root)
                    if (searchInput != null) {
                        if (setTextSafe(searchInput, task.contactName)) {
                            searchTyped = true
                            lastActionAtMs = now
                            _status.value = AutomationStatus(
                                phase = AutomationPhase.FINDING_CONTACT,
                                summary = "Searching for ${task.contactName}…"
                            )
                            return
                        }
                    } else {
                        val searchTrigger = findSearchTrigger(root)
                        if (searchTrigger != null && performClickWithParent(searchTrigger)) {
                            lastActionAtMs = now
                            _status.value = AutomationStatus(
                                phase = AutomationPhase.FINDING_CONTACT,
                                summary = "Opening search for ${task.contactName}…"
                            )
                            return
                        }
                    }
                }
            }

            AutomationPhase.TYPING_MESSAGE -> {
                handleTypingStep(root, task)
            }

            AutomationPhase.CLICKING_SEND -> {
                handleSendStep(root, task)
            }

            else -> Unit
        }
    }

    private fun handleTypingStep(root: AccessibilityNodeInfo, task: AutoMessageTask) {
        val input = findComposeInput(root) ?: return
        if (setTextSafe(input, task.message)) {
            messageTyped = true
            lastActionAtMs = System.currentTimeMillis()
            if (task.autoSend) {
                _status.value = AutomationStatus(
                    phase = AutomationPhase.CLICKING_SEND,
                    summary = "Sending \"${task.message}\" to ${task.contactName}…"
                )
            } else {
                activeTask = null
                _status.value = AutomationStatus(
                    phase = AutomationPhase.READY_TO_SEND,
                    summary = "Typed \"${task.message}\" in ${task.appDisplayName} — ready to send."
                )
            }
        }
    }

    private fun handleSendStep(root: AccessibilityNodeInfo, task: AutoMessageTask) {
        val sendButton = findSendButton(root) ?: return
        if (performClickWithParent(sendButton)) {
            activeTask = null
            lastActionAtMs = System.currentTimeMillis()
            _status.value = AutomationStatus(
                phase = AutomationPhase.COMPLETED,
                summary = "Sent \"${task.message}\" to ${task.contactName} on ${task.appDisplayName}."
            )
        }
    }

    private fun isContactVisibleInHeader(root: AccessibilityNodeInfo, name: String): Boolean {
        val needle = name.trim().lowercase()
        if (needle.isEmpty()) return false
        return traverse(root) { node ->
            !node.isPassword &&
                !node.isEditable &&
                matchesText(node, needle)
        } != null
    }

    private fun findClickableMatch(
        root: AccessibilityNodeInfo,
        query: String,
        skipEditText: Boolean
    ): AccessibilityNodeInfo? {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return null
        return traverse(root) { node ->
            if (node.isPassword) return@traverse false
            if (skipEditText && node.isEditable) return@traverse false
            matchesText(node, needle)
        }
    }

    private fun findSearchTrigger(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val keywords = listOf("search", "new message", "new chat", "compose", "to:")
        return traverse(root) { node ->
            if (node.isPassword) return@traverse false
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            val text = node.text?.toString()?.lowercase().orEmpty()
            (node.isClickable || node.parent?.isClickable == true) &&
                keywords.any { kw -> desc.contains(kw) || text == kw }
        }
    }

    private fun findSearchInput(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val keywords = listOf("search", "find", "type a name", "recipient", "to")
        return traverse(root) { node ->
            if (node.isPassword || !node.isEditable) return@traverse false
            val hint = node.hintText?.toString()?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            val text = node.text?.toString()?.lowercase().orEmpty()
            keywords.any { kw -> hint.contains(kw) || desc.contains(kw) || text.contains(kw) }
        }
    }

    private fun findComposeInput(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val avoid = listOf("search", "find", "recipient")
        val preferred = listOf("message", "type a message", "write", "chat", "text", "aa")

        var fallback: AccessibilityNodeInfo? = null
        val match = traverse(root) { node ->
            if (node.isPassword || !node.isEditable) return@traverse false
            val hint = node.hintText?.toString()?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            if (avoid.any { hint.contains(it) || desc.contains(it) }) return@traverse false
            if (fallback == null) fallback = node
            preferred.any { hint.contains(it) || desc.contains(it) }
        }
        return match ?: fallback
    }

    private fun findSendButton(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val sendWords = listOf("send", "send message")
        return traverse(root) { node ->
            if (node.isPassword || node.isEditable) return@traverse false
            val desc = node.contentDescription?.toString()?.lowercase()?.trim().orEmpty()
            val text = node.text?.toString()?.lowercase()?.trim().orEmpty()
            (node.isClickable || node.parent?.isClickable == true) &&
                sendWords.any { desc == it || text == it || desc.startsWith("$it ") }
        }
    }

    private fun matchesText(node: AccessibilityNodeInfo, needle: String): Boolean {
        val text = node.text?.toString()?.lowercase().orEmpty()
        val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
        return text.contains(needle) || desc.contains(needle)
    }

    private fun setTextSafe(node: AccessibilityNodeInfo, text: String): Boolean {
        if (node.isPassword) return false
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun performClickWithParent(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var hops = 0
        while (current != null && hops < 4) {
            if (current.isClickable) {
                return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            current = current.parent
            hops++
        }
        return false
    }

    private fun traverse(
        node: AccessibilityNodeInfo?,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo? {
        if (node == null) return null
        if (predicate(node)) return node
        for (i in 0 until node.childCount) {
            val found = traverse(node.getChild(i), predicate)
            if (found != null) return found
        }
        return null
    }
}
