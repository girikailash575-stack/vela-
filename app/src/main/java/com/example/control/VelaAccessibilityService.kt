package com.example.control

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class NavAction {
    BACK,
    HOME,
    RECENTS,
    NOTIFICATIONS,
    QUICK_SETTINGS,
    LOCK_SCREEN,
    SCROLL_DOWN,
    SCROLL_UP
}

/**
 * User-enabled AccessibilityService used strictly for:
 * 1. Global hands-free navigation & scroll gestures when commanded
 * 2. Scoped multi-step UI automation tasks (finding contact, typing message, optional Send)
 *    ONLY while UiAutomationRunner has an active user-initiated task.
 * Always ignores password fields and never reads screen content passively.
 */
class VelaAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val pollRunnable = object : Runnable {
        override fun run() {
            if (UiAutomationRunner.hasActiveTask()) {
                UiAutomationRunner.onWindowEvent(rootInActiveWindow, rootInActiveWindow?.packageName?.toString())
                handler.postDelayed(this, 650L)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!UiAutomationRunner.hasActiveTask()) return
        val root = rootInActiveWindow
        val pkg = event?.packageName?.toString()
        UiAutomationRunner.onWindowEvent(root, pkg)
    }

    override fun onInterrupt() {
        UiAutomationRunner.cancelTask()
    }

    override fun onDestroy() {
        handler.removeCallbacks(pollRunnable)
        UiAutomationRunner.cancelTask()
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        super.onDestroy()
    }

    fun startPollingAutomation() {
        handler.removeCallbacks(pollRunnable)
        handler.postDelayed(pollRunnable, 550L)
    }

    fun execute(action: NavAction): Boolean {
        return when (action) {
            NavAction.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            NavAction.HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
            NavAction.RECENTS -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            NavAction.NOTIFICATIONS -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            NavAction.QUICK_SETTINGS -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            NavAction.LOCK_SCREEN -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                } else {
                    false
                }
            }
            NavAction.SCROLL_DOWN -> performScroll(scrollDown = true)
            NavAction.SCROLL_UP -> performScroll(scrollDown = false)
        }
    }

    private fun performScroll(scrollDown: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        val metrics = resources.displayMetrics
        val centerX = metrics.widthPixels * 0.5f
        val topY = metrics.heightPixels * 0.28f
        val bottomY = metrics.heightPixels * 0.72f

        val startY = if (scrollDown) bottomY else topY
        val endY = if (scrollDown) topY else bottomY

        val path = Path().apply {
            moveTo(centerX, startY)
            lineTo(centerX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 280L)
        val gesture = GestureDescription.Builder()
            .addStroke(stroke)
            .build()
        return dispatchGesture(gesture, null, null)
    }

    companion object {
        @Volatile
        private var instance: VelaAccessibilityService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun perform(action: NavAction): Boolean {
            return instance?.execute(action) ?: false
        }

        fun startAutoMessageTask(task: AutoMessageTask): Boolean {
            val svc = instance ?: return false
            UiAutomationRunner.startTask(task)
            svc.startPollingAutomation()
            return true
        }
    }
}
