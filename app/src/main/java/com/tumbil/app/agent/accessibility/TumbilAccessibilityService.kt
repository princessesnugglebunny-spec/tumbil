package com.tumbil.app.agent.accessibility

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * The agent's hands.
 *
 * Holds a process-wide reference so the overlay and Copilot can drive it, and
 * does nothing on its own: every action comes from an explicit user command.
 */
class TumbilAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    /**
     * Returns the root node of [packageName]'s window, even when another app
     * is in front. Requires flagRetrieveInteractiveWindows (set in the config).
     */
    fun windowFor(packageName: String): AccessibilityNodeInfo? =
        windows.firstOrNull { it.root?.packageName?.toString() == packageName }?.root

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instance: TumbilAccessibilityService? = null

        /** True when the user has enabled the service. */
        fun isRunning(): Boolean = instance != null

        /** Returns the live service, or null when disabled. */
        fun current(): TumbilAccessibilityService? = instance
    }
}
